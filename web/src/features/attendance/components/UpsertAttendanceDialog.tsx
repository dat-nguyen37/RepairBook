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
  Typography,
} from '@mui/material';
import dayjs from 'dayjs';
import { useEffect } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { normalizeApiError } from '../../../api/errors';
import { formatDate } from '../../../lib/format';
import {
  DAY_TYPE_LABEL,
  type AttendanceRecord,
  type DayType,
} from '../api';
import { useUpsertAttendance } from '../hooks';
import {
  buildVnIsoInstant,
  upsertAttendanceSchema,
  type UpsertAttendanceFormValues,
} from '../schemas';

interface Props {
  open: boolean;
  employeeId: number;
  employeeName: string;
  workDate: string;
  existing?: AttendanceRecord | null;
  onClose: () => void;
  onSuccess: () => void;
}

function toLocalHm(iso: string | null | undefined, fallback: string): string {
  if (!iso) return fallback;
  const parsed = dayjs(iso);
  return parsed.isValid() ? parsed.format('HH:mm') : fallback;
}

export function UpsertAttendanceDialog({
  open,
  employeeId,
  employeeName,
  workDate,
  existing,
  onClose,
  onSuccess,
}: Props) {
  const isEdit = Boolean(existing);
  const mutation = useUpsertAttendance();

  const {
    control,
    register,
    watch,
    handleSubmit,
    reset,
    setError,
    formState: { errors },
  } = useForm<UpsertAttendanceFormValues>({
    resolver: zodResolver(upsertAttendanceSchema),
    defaultValues: {
      dayType: 'WORK',
      checkInTime: '08:00',
      checkOutTime: '17:00',
      breakMinutes: 60,
      reason: '',
      note: '',
    },
  });

  const dayType = watch('dayType');

  useEffect(() => {
    if (open) {
      mutation.reset();
      reset({
        dayType: existing?.dayType ?? 'WORK',
        checkInTime: toLocalHm(existing?.checkInAt, '08:00'),
        checkOutTime: toLocalHm(existing?.checkOutAt, '17:00'),
        breakMinutes: existing?.breakMinutes ?? 60,
        reason: '',
        note: existing?.note ?? '',
      });
    }
  }, [open, existing, reset]);

  const onSubmit = async (values: UpsertAttendanceFormValues) => {
    if (isEdit && !values.reason?.trim()) {
      setError('reason', { message: 'Sửa bản ghi công bắt buộc phải nhập lý do' });
      return;
    }

    const isWork = values.dayType === 'WORK';
    await mutation.mutateAsync({
      employeeId,
      workDate,
      payload: {
        dayType: values.dayType,
        checkInAt:
          isWork && values.checkInTime ? buildVnIsoInstant(workDate, values.checkInTime) : null,
        checkOutAt:
          isWork && values.checkOutTime ? buildVnIsoInstant(workDate, values.checkOutTime) : null,
        breakMinutes: isWork ? values.breakMinutes : 0,
        reason: values.reason?.trim() || null,
        note: values.note?.trim() || null,
        version: existing?.version ?? null,
      },
    });
    onSuccess();
    onClose();
  };

  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="xs">
      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <DialogTitle>{isEdit ? 'Sửa bản ghi công' : 'Ghi công cho nhân viên'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <Typography variant="body2" color="text.secondary">
              Nhân viên: <strong>{employeeName}</strong> — Ngày{' '}
              <strong>{formatDate(workDate)}</strong>
            </Typography>
            {mutation.isError && (
              <Alert severity="error">{normalizeApiError(mutation.error).detail}</Alert>
            )}
            <Controller
              name="dayType"
              control={control}
              render={({ field }) => (
                <TextField {...field} select label="Loại ngày" fullWidth>
                  {(Object.keys(DAY_TYPE_LABEL) as DayType[]).map((key) => (
                    <MenuItem key={key} value={key}>
                      {DAY_TYPE_LABEL[key]}
                    </MenuItem>
                  ))}
                </TextField>
              )}
            />
            {dayType === 'WORK' && (
              <>
                <Stack direction="row" spacing={2}>
                  <TextField
                    label="Giờ vào"
                    type="time"
                    slotProps={{ inputLabel: { shrink: true } }}
                    {...register('checkInTime')}
                    error={!!errors.checkInTime}
                    helperText={errors.checkInTime?.message}
                    fullWidth
                  />
                  <TextField
                    label="Giờ ra"
                    type="time"
                    slotProps={{ inputLabel: { shrink: true } }}
                    {...register('checkOutTime')}
                    error={!!errors.checkOutTime}
                    helperText={errors.checkOutTime?.message}
                    fullWidth
                  />
                </Stack>
                <TextField
                  label="Phút nghỉ"
                  type="number"
                  {...register('breakMinutes', { valueAsNumber: true })}
                  error={!!errors.breakMinutes}
                  helperText={errors.breakMinutes?.message}
                  fullWidth
                />
              </>
            )}
            {isEdit && (
              <TextField
                label="Lý do sửa công *"
                multiline
                minRows={2}
                placeholder="Bắt buộc nhập lý do để lưu nhật ký"
                {...register('reason')}
                error={!!errors.reason}
                helperText={errors.reason?.message}
                fullWidth
              />
            )}
            <TextField
              label="Ghi chú"
              {...register('note')}
              error={!!errors.note}
              helperText={errors.note?.message}
              fullWidth
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose} disabled={mutation.isPending}>
            Hủy
          </Button>
          <Button type="submit" variant="contained" disabled={mutation.isPending}>
            {mutation.isPending ? 'Đang lưu...' : 'Lưu công'}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  );
}
