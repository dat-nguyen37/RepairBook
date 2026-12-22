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
import dayjs from 'dayjs';
import { ApiError } from '../../../api/errors';
import { payRateSchema, type PayRateFormValues } from '../schemas';

interface PayRateDialogProps {
  open: boolean;
  onClose: () => void;
  onSubmitValues: (values: PayRateFormValues) => Promise<void>;
}

export function PayRateDialog({ open, onClose, onSubmitValues }: PayRateDialogProps) {
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<PayRateFormValues>({
    resolver: zodResolver(payRateSchema),
    defaultValues: {
      payType: 'MONTHLY',
      amount: 10_000_000,
      effectiveFrom: dayjs().format('YYYY-MM-DD'),
      effectiveTo: '',
    },
  });

  useEffect(() => {
    if (open) {
      setServerError(null);
      reset({
        payType: 'MONTHLY',
        amount: 10_000_000,
        effectiveFrom: dayjs().format('YYYY-MM-DD'),
        effectiveTo: '',
      });
    }
  }, [open, reset]);

  const onSubmit = async (values: PayRateFormValues) => {
    setServerError(null);
    try {
      await onSubmitValues(values);
      onClose();
    } catch (err) {
      setServerError(err instanceof ApiError ? err.detail : 'Không thể thêm mức lương.');
    }
  };

  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="xs">
      <DialogTitle>Thêm mức lương mới</DialogTitle>
      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {serverError && <Alert severity="error">{serverError}</Alert>}
            <Alert severity="info">
              Mức lương đang áp dụng hiện tại sẽ tự động đóng vào ngày liền trước ngày hiệu lực mới.
            </Alert>
            <TextField
              select
              label="Kiểu trả lương"
              fullWidth
              defaultValue="MONTHLY"
              {...register('payType')}
            >
              <MenuItem value="MONTHLY">Theo tháng (MONTHLY)</MenuItem>
              <MenuItem value="DAILY">Theo ngày (DAILY)</MenuItem>
              <MenuItem value="HOURLY">Theo giờ (HOURLY)</MenuItem>
            </TextField>
            <TextField
              label="Mức lương (đồng)"
              type="number"
              fullWidth
              error={Boolean(errors.amount)}
              helperText={errors.amount?.message}
              {...register('amount', { valueAsNumber: true })}
            />
            <TextField
              label="Hiệu lực từ ngày"
              type="date"
              fullWidth
              slotProps={{ inputLabel: { shrink: true } }}
              error={Boolean(errors.effectiveFrom)}
              helperText={errors.effectiveFrom?.message}
              {...register('effectiveFrom')}
            />
            <TextField
              label="Đến ngày (để trống nếu chưa kết thúc)"
              type="date"
              fullWidth
              slotProps={{ inputLabel: { shrink: true } }}
              {...register('effectiveTo')}
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose} disabled={isSubmitting}>
            Hủy
          </Button>
          <Button type="submit" variant="contained" disabled={isSubmitting}>
            {isSubmitting ? 'Đang lưu...' : 'Thêm mức lương'}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  );
}

