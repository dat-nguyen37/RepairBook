import { zodResolver } from '@hookform/resolvers/zod';
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Stack,
  TextField,
} from '@mui/material';
import dayjs from 'dayjs';
import { useEffect } from 'react';
import { useForm } from 'react-hook-form';
import { normalizeApiError } from '../../../api/errors';
import { useSubmitAttendanceRequest } from '../hooks';
import {
  attendanceRequestSchema,
  buildVnIsoInstant,
  type AttendanceRequestFormValues,
} from '../schemas';

interface Props {
  open: boolean;
  initialWorkDate?: string | null;
  onClose: () => void;
  onSuccess: () => void;
}

export function AttendanceRequestDialog({ open, initialWorkDate, onClose, onSuccess }: Props) {
  const mutation = useSubmitAttendanceRequest();
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<AttendanceRequestFormValues>({
    resolver: zodResolver(attendanceRequestSchema),
    defaultValues: {
      workDate: dayjs().subtract(1, 'day').format('YYYY-MM-DD'),
      checkInTime: '08:00',
      checkOutTime: '17:00',
      breakMinutes: 60,
      reason: '',
    },
  });

  useEffect(() => {
    if (open) {
      mutation.reset();
      reset({
        workDate: initialWorkDate || dayjs().subtract(1, 'day').format('YYYY-MM-DD'),
        checkInTime: '08:00',
        checkOutTime: '17:00',
        breakMinutes: 60,
        reason: '',
      });
    }
  }, [open, initialWorkDate, reset]);

  const onSubmit = async (values: AttendanceRequestFormValues) => {
    await mutation.mutateAsync({
      workDate: values.workDate,
      checkInAt: buildVnIsoInstant(values.workDate, values.checkInTime),
      checkOutAt: buildVnIsoInstant(values.workDate, values.checkOutTime),
      breakMinutes: values.breakMinutes,
      reason: values.reason.trim(),
    });
    onSuccess();
    onClose();
  };

  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="xs">
      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <DialogTitle>Gửi yêu cầu bổ sung công</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            {mutation.isError && (
              <Alert severity="error">{normalizeApiError(mutation.error).detail}</Alert>
            )}
            <TextField
              label="Ngày công"
              type="date"
              slotProps={{ inputLabel: { shrink: true } }}
              {...register('workDate')}
              error={!!errors.workDate}
              helperText={errors.workDate?.message}
              fullWidth
            />
            <Stack direction="row" spacing={2}>
              <TextField
                label="Giờ vào ca"
                type="time"
                slotProps={{ inputLabel: { shrink: true } }}
                {...register('checkInTime')}
                error={!!errors.checkInTime}
                helperText={errors.checkInTime?.message}
                fullWidth
              />
              <TextField
                label="Giờ ra ca"
                type="time"
                slotProps={{ inputLabel: { shrink: true } }}
                {...register('checkOutTime')}
                error={!!errors.checkOutTime}
                helperText={errors.checkOutTime?.message}
                fullWidth
              />
            </Stack>
            <TextField
              label="Phút nghỉ (trưa)"
              type="number"
              {...register('breakMinutes', { valueAsNumber: true })}
              error={!!errors.breakMinutes}
              helperText={errors.breakMinutes?.message}
              fullWidth
            />
            <TextField
              label="Lý do bổ sung công"
              multiline
              minRows={2}
              placeholder="Ví dụ: Đi lắp máy ngoài hiện trường quên bấm vào ca"
              {...register('reason')}
              error={!!errors.reason}
              helperText={errors.reason?.message}
              fullWidth
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose} disabled={mutation.isPending}>
            Hủy
          </Button>
          <Button type="submit" variant="contained" disabled={mutation.isPending}>
            {mutation.isPending ? 'Đang gửi...' : 'Gửi yêu cầu'}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  );
}
