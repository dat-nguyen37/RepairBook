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
import { useCustomers } from '../../customer/hooks';
import { createTicketSchema, type CreateTicketFormValues } from '../schemas';

interface CreateTicketDialogProps {
  open: boolean;
  onClose: () => void;
  onSubmitValues: (values: CreateTicketFormValues) => Promise<void>;
}

const DEVICE_TYPES = ['Điều hòa', 'Tủ lạnh', 'Máy giặt', 'Bình nóng lạnh', 'Khác'];

export function CreateTicketDialog({ open, onClose, onSubmitValues }: CreateTicketDialogProps) {
  const [serverError, setServerError] = useState<string | null>(null);
  const customersQuery = useCustomers({ page: 0, size: 100 });

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<CreateTicketFormValues>({
    resolver: zodResolver(createTicketSchema),
    defaultValues: {
      customerId: 0,
      deviceType: 'Điều hòa',
      deviceBrand: '',
      deviceModel: '',
      problemDescription: '',
      serviceAddress: '',
      warrantyUntil: '',
    },
  });

  useEffect(() => {
    if (open) {
      setServerError(null);
      reset({
        customerId: customersQuery.data?.items[0]?.id ?? 0,
        deviceType: 'Điều hòa',
        deviceBrand: '',
        deviceModel: '',
        problemDescription: '',
        serviceAddress: '',
        warrantyUntil: '',
      });
    }
  }, [open, customersQuery.data, reset]);

  const onSubmit = async (values: CreateTicketFormValues) => {
    setServerError(null);
    try {
      await onSubmitValues(values);
      onClose();
    } catch (err) {
      setServerError(err instanceof ApiError ? err.detail : 'Không thể tạo phiếu sửa chữa.');
    }
  };

  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="sm">
      <DialogTitle>Tạo phiếu sửa chữa mới</DialogTitle>
      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {serverError && <Alert severity="error">{serverError}</Alert>}
            <TextField
              select
              label="Khách hàng"
              fullWidth
              defaultValue={customersQuery.data?.items[0]?.id ?? 0}
              error={Boolean(errors.customerId)}
              helperText={errors.customerId?.message}
              {...register('customerId', { valueAsNumber: true })}
            >
              <MenuItem value={0} disabled>
                -- Chọn khách hàng --
              </MenuItem>
              {(customersQuery.data?.items ?? []).map((c) => (
                <MenuItem key={c.id} value={c.id}>
                  {c.name} {c.phone ? `(${c.phone})` : ''}
                </MenuItem>
              ))}
            </TextField>

            <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
              <TextField
                select
                label="Loại thiết bị"
                fullWidth
                defaultValue="Điều hòa"
                error={Boolean(errors.deviceType)}
                helperText={errors.deviceType?.message}
                {...register('deviceType')}
              >
                {DEVICE_TYPES.map((dt) => (
                  <MenuItem key={dt} value={dt}>
                    {dt}
                  </MenuItem>
                ))}
              </TextField>
              <TextField label="Hãng" fullWidth {...register('deviceBrand')} />
              <TextField label="Model" fullWidth {...register('deviceModel')} />
            </Stack>

            <TextField
              label="Mô tả lỗi"
              fullWidth
              multiline
              minRows={2}
              error={Boolean(errors.problemDescription)}
              helperText={errors.problemDescription?.message}
              {...register('problemDescription')}
            />
            <TextField
              label="Địa chỉ làm việc (để trống sẽ lấy địa chỉ khách)"
              fullWidth
              {...register('serviceAddress')}
            />
            <TextField
              label="Bảo hành đến ngày"
              type="date"
              fullWidth
              slotProps={{ inputLabel: { shrink: true } }}
              {...register('warrantyUntil')}
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose} disabled={isSubmitting}>
            Hủy
          </Button>
          <Button type="submit" variant="contained" disabled={isSubmitting}>
            {isSubmitting ? 'Đang tạo...' : 'Tạo phiếu'}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  );
}
