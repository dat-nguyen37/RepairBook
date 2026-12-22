import { zodResolver } from '@hookform/resolvers/zod';
import {
  Alert,
  Box,
  Button,
  Checkbox,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControlLabel,
  IconButton,
  MenuItem,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import dayjs from 'dayjs';
import { useEffect, useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { normalizeApiError } from '../../../api/errors';
import { type EmployeeSummary } from '../../employee/api';
import { useCreateExpense } from '../hooks';
import {
  expenseFormSchema,
  validateExpenseFiles,
  type ExpenseFormValues,
} from '../schemas';

interface Props {
  open: boolean;
  mode: 'self' | 'manager';
  employees?: EmployeeSummary[];
  onClose: () => void;
  onSuccess: () => void;
}

export function ExpenseFormDialog({ open, mode, employees = [], onClose, onSuccess }: Props) {
  const mutation = useCreateExpense();
  const [files, setFiles] = useState<File[]>([]);
  const [previews, setPreviews] = useState<string[]>([]);
  const [fileError, setFileError] = useState<string | null>(null);

  const {
    control,
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors },
  } = useForm<ExpenseFormValues>({
    resolver: zodResolver(expenseFormSchema),
    defaultValues: {
      description: '',
      amount: 0,
      spentOn: dayjs().format('YYYY-MM-DD'),
      ticketId: '',
      employeeId: '',
      autoApprove: mode === 'manager',
    },
  });

  useEffect(() => {
    if (open) {
      mutation.reset();
      setFiles([]);
      setFileError(null);
      reset({
        description: '',
        amount: 0,
        spentOn: dayjs().format('YYYY-MM-DD'),
        ticketId: '',
        employeeId: '',
        autoApprove: mode === 'manager',
      });
    }
  }, [open, mode, reset]);

  useEffect(() => {
    const urls = files.map((f) => URL.createObjectURL(f));
    setPreviews(urls);
    return () => {
      urls.forEach((u) => URL.revokeObjectURL(u));
    };
  }, [files]);

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const selected = Array.from(e.target.files ?? []);
    if (selected.length === 0) return;
    const merged = [...files, ...selected];
    const err = validateExpenseFiles(merged, false);
    if (err) {
      setFileError(err);
      return;
    }
    setFileError(null);
    setFiles(merged);
    e.target.value = '';
  };

  const removeFile = (index: number) => {
    setFiles((prev) => prev.filter((_, i) => i !== index));
  };

  const onSubmit = async (values: ExpenseFormValues) => {
    if (mode === 'manager' && !values.employeeId) {
      setError('employeeId', { message: 'Vui lòng chọn nhân viên cần tạo hộ hoàn ứng' });
      return;
    }
    const err = validateExpenseFiles(files, mode === 'self');
    if (err) {
      setFileError(err);
      return;
    }
    setFileError(null);

    await mutation.mutateAsync({
      description: values.description.trim(),
      amount: values.amount,
      spentOn: values.spentOn,
      ticketId: values.ticketId.trim() ? Number(values.ticketId.trim()) : null,
      employeeId: mode === 'manager' ? Number(values.employeeId) : null,
      autoApprove: mode === 'manager' ? values.autoApprove : false,
      files,
    });
    onSuccess();
    onClose();
  };

  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="sm">
      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <DialogTitle>
          {mode === 'manager' ? 'Tạo hộ hoàn ứng cho nhân viên' : 'Gửi đề nghị hoàn ứng'}
        </DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            {mutation.isError && (
              <Alert severity="error">{normalizeApiError(mutation.error).detail}</Alert>
            )}
            {fileError && <Alert severity="warning">{fileError}</Alert>}

            {mode === 'manager' && (
              <Controller
                name="employeeId"
                control={control}
                render={({ field }) => (
                  <TextField
                    {...field}
                    select
                    label="Nhân viên *"
                    error={!!errors.employeeId}
                    helperText={errors.employeeId?.message}
                    fullWidth
                  >
                    {employees.map((emp) => (
                      <MenuItem key={emp.id} value={String(emp.id)}>
                        {emp.code} — {emp.fullName}
                      </MenuItem>
                    ))}
                  </TextField>
                )}
              />
            )}

            <TextField
              label="Nội dung chi tiêu *"
              multiline
              minRows={2}
              placeholder="Ví dụ: Mua ống đồng 3m, băng cuốn, tụ điện..."
              {...register('description')}
              error={!!errors.description}
              helperText={errors.description?.message}
              fullWidth
            />

            <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
              <TextField
                label="Số tiền (đồng) *"
                type="number"
                {...register('amount', { valueAsNumber: true })}
                error={!!errors.amount}
                helperText={errors.amount?.message}
                fullWidth
              />
              <TextField
                label="Ngày chi *"
                type="date"
                slotProps={{ inputLabel: { shrink: true } }}
                {...register('spentOn')}
                error={!!errors.spentOn}
                helperText={errors.spentOn?.message}
                fullWidth
              />
            </Stack>

            <TextField
              label="ID phiếu sửa chữa (tùy chọn)"
              type="number"
              placeholder="Để trống nếu chi chung"
              {...register('ticketId')}
              fullWidth
            />

            {mode === 'manager' && (
              <Controller
                name="autoApprove"
                control={control}
                render={({ field }) => (
                  <FormControlLabel
                    control={<Checkbox checked={field.value} onChange={(e) => field.onChange(e.target.checked)} />}
                    label="Duyệt ngay trong một bước (cộng vào kỳ lương đang mở)"
                  />
                )}
              />
            )}

            <Box>
              <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center', mb: 1 }}>
                <Button variant="outlined" component="label" size="small">
                  Chọn / Chụp ảnh hóa đơn {mode === 'self' ? '*' : '(tùy chọn)'}
                  <input
                    hidden
                    type="file"
                    accept="image/jpeg,image/png,image/webp"
                    multiple
                    onChange={handleFileChange}
                  />
                </Button>
                <Typography variant="caption" color="text.secondary">
                  JPG, PNG, WebP · Tối đa 10 MB/ảnh ({files.length} ảnh đã chọn)
                </Typography>
              </Stack>

              {previews.length > 0 && (
                <Box
                  sx={{
                    display: 'grid',
                    gridTemplateColumns: 'repeat(auto-fill, minmax(96px, 1fr))',
                    gap: 1,
                  }}
                >
                  {previews.map((url, idx) => (
                    <Box
                      key={url}
                      sx={{
                        position: 'relative',
                        borderRadius: 1,
                        overflow: 'hidden',
                        border: '1px solid',
                        borderColor: 'divider',
                        height: 96,
                      }}
                    >
                      <Box
                        component="img"
                        src={url}
                        alt={files[idx]?.name}
                        sx={{ width: '100%', height: '100%', objectFit: 'cover' }}
                      />
                      <IconButton
                        size="small"
                        onClick={() => removeFile(idx)}
                        sx={{
                          position: 'absolute',
                          top: 2,
                          right: 2,
                          bgcolor: 'rgba(0,0,0,0.6)',
                          color: '#fff',
                          width: 22,
                          height: 22,
                          fontSize: '0.75rem',
                          '&:hover': { bgcolor: 'rgba(0,0,0,0.8)' },
                        }}
                      >
                        ×
                      </IconButton>
                    </Box>
                  ))}
                </Box>
              )}
            </Box>
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose} disabled={mutation.isPending}>
            Hủy
          </Button>
          <Button type="submit" variant="contained" disabled={mutation.isPending}>
            {mutation.isPending
              ? 'Đang gửi...'
              : mode === 'manager'
                ? 'Lưu hoàn ứng'
                : 'Gửi hoàn ứng'}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  );
}
