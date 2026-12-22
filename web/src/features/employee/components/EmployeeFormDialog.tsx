import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  MenuItem,
  Stack,
  TextField,
} from '@mui/material';
import { ApiError } from '../../../api/errors';
import { type EmployeeDetail } from '../api';
import { employeeFormSchema, type EmployeeFormValues } from '../schemas';

interface EmployeeFormDialogProps {
  open: boolean;
  onClose: () => void;
  initialData?: EmployeeDetail | null;
  onSubmitValues: (values: EmployeeFormValues) => Promise<void>;
}

export function EmployeeFormDialog({
  open,
  onClose,
  initialData,
  onSubmitValues,
}: EmployeeFormDialogProps) {
  const isEdit = Boolean(initialData);
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<EmployeeFormValues>({
    resolver: zodResolver(employeeFormSchema),
    defaultValues: {
      code: '',
      fullName: '',
      phone: '',
      position: '',
      employmentType: 'OFFICIAL',
      status: 'ACTIVE',
      hiredOn: '',
      leftOn: '',
      note: '',
    },
  });

  useEffect(() => {
    if (open) {
      setServerError(null);
      reset({
        code: initialData?.code ?? '',
        fullName: initialData?.fullName ?? '',
        phone: initialData?.phone ?? '',
        position: initialData?.position ?? '',
        employmentType: initialData?.employmentType ?? 'OFFICIAL',
        status: initialData?.status ?? 'ACTIVE',
        hiredOn: initialData?.hiredOn ?? '',
        leftOn: initialData?.leftOn ?? '',
        note: initialData?.note ?? '',
      });
    }
  }, [open, initialData, reset]);

  const onSubmit = async (values: EmployeeFormValues) => {
    setServerError(null);
    try {
      await onSubmitValues(values);
      onClose();
    } catch (err) {
      setServerError(err instanceof ApiError ? err.detail : 'Không thể lưu thông tin nhân viên.');
    }
  };

  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="sm">
      <DialogTitle>{isEdit ? 'Cập nhật nhân viên' : 'Thêm nhân viên mới'}</DialogTitle>
      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {serverError && <Alert severity="error">{serverError}</Alert>}
            <TextField
              label="Mã nhân viên"
              fullWidth
              disabled={isEdit}
              error={Boolean(errors.code)}
              helperText={errors.code?.message}
              {...register('code')}
            />
            <TextField
              label="Họ và tên"
              fullWidth
              error={Boolean(errors.fullName)}
              helperText={errors.fullName?.message}
              {...register('fullName')}
            />
            <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
              <TextField
                label="Số điện thoại"
                fullWidth
                error={Boolean(errors.phone)}
                helperText={errors.phone?.message}
                {...register('phone')}
              />
              <TextField
                label="Chức danh"
                fullWidth
                error={Boolean(errors.position)}
                helperText={errors.position?.message}
                {...register('position')}
              />
            </Stack>
            <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
              <TextField
                select
                label="Loại hợp đồng"
                fullWidth
                defaultValue={initialData?.employmentType ?? 'OFFICIAL'}
                {...register('employmentType')}
              >
                <MenuItem value="OFFICIAL">Chính thức</MenuItem>
                <MenuItem value="SEASONAL">Thời vụ</MenuItem>
              </TextField>
              {isEdit && (
                <TextField
                  select
                  label="Trạng thái"
                  fullWidth
                  defaultValue={initialData?.status ?? 'ACTIVE'}
                  {...register('status')}
                >
                  <MenuItem value="ACTIVE">Đang làm việc</MenuItem>
                  <MenuItem value="INACTIVE">Đã nghỉ việc</MenuItem>
                </TextField>
              )}
            </Stack>
            <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
              <TextField
                label="Ngày vào làm"
                type="date"
                fullWidth
                slotProps={{ inputLabel: { shrink: true } }}
                {...register('hiredOn')}
              />
              {isEdit && (
                <TextField
                  label="Ngày nghỉ việc"
                  type="date"
                  fullWidth
                  slotProps={{ inputLabel: { shrink: true } }}
                  {...register('leftOn')}
                />
              )}
            </Stack>
            <TextField
              label="Ghi chú"
              fullWidth
              multiline
              minRows={2}
              error={Boolean(errors.note)}
              helperText={errors.note?.message}
              {...register('note')}
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose} disabled={isSubmitting}>
            Hủy
          </Button>
          <Button type="submit" variant="contained" disabled={isSubmitting}>
            {isSubmitting ? 'Đang lưu...' : 'Lưu'}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  );
}

