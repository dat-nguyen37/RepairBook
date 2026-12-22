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
import { type Customer } from '../api';
import { customerFormSchema, type CustomerFormValues } from '../schemas';

interface CustomerFormDialogProps {
  open: boolean;
  onClose: () => void;
  initialData?: Customer | null;
  onSubmitValues: (values: CustomerFormValues) => Promise<void>;
}

export function CustomerFormDialog({
  open,
  onClose,
  initialData,
  onSubmitValues,
}: CustomerFormDialogProps) {
  const isEdit = Boolean(initialData);
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<CustomerFormValues>({
    resolver: zodResolver(customerFormSchema),
    defaultValues: { name: '', phone: '', address: '', note: '', status: 'ACTIVE' },
  });

  useEffect(() => {
    if (open) {
      setServerError(null);
      reset({
        name: initialData?.name ?? '',
        phone: initialData?.phone ?? '',
        address: initialData?.address ?? '',
        note: initialData?.note ?? '',
        status: initialData?.status ?? 'ACTIVE',
      });
    }
  }, [open, initialData, reset]);

  const onSubmit = async (values: CustomerFormValues) => {
    setServerError(null);
    try {
      await onSubmitValues(values);
      onClose();
    } catch (err) {
      setServerError(err instanceof ApiError ? err.detail : 'Không thể lưu thông tin khách hàng.');
    }
  };

  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="sm">
      <DialogTitle>{isEdit ? 'Cập nhật khách hàng' : 'Thêm khách hàng mới'}</DialogTitle>
      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {serverError && <Alert severity="error">{serverError}</Alert>}
            <TextField
              label="Tên khách hàng"
              fullWidth
              error={Boolean(errors.name)}
              helperText={errors.name?.message}
              {...register('name')}
            />
            <TextField
              label="Số điện thoại"
              fullWidth
              error={Boolean(errors.phone)}
              helperText={errors.phone?.message}
              {...register('phone')}
            />
            <TextField
              label="Địa chỉ"
              fullWidth
              error={Boolean(errors.address)}
              helperText={errors.address?.message}
              {...register('address')}
            />
            {isEdit && (
              <TextField
                select
                label="Trạng thái"
                fullWidth
                defaultValue={initialData?.status ?? 'ACTIVE'}
                {...register('status')}
              >
                <MenuItem value="ACTIVE">Đang hoạt động</MenuItem>
                <MenuItem value="INACTIVE">Ngưng hoạt động</MenuItem>
              </TextField>
            )}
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
