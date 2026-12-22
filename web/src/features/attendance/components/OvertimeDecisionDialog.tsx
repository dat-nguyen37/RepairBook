import { zodResolver } from '@hookform/resolvers/zod';
import {
  Alert,
  Button,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  MenuItem,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import { useEffect } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { normalizeApiError } from '../../../api/errors';
import { formatDate } from '../../../lib/format';
import { type OvertimeRecord } from '../api';
import { useDecideOvertime } from '../hooks';
import {
  formatWorkHours,
  overtimeDecisionSchema,
  type OvertimeDecisionFormValues,
} from '../schemas';

interface Props {
  open: boolean;
  entry: OvertimeRecord | null;
  onClose: () => void;
  onSuccess: () => void;
}

const PRESET_MULTIPLIERS = [1.0, 1.5, 2.0];

export function OvertimeDecisionDialog({ open, entry, onClose, onSuccess }: Props) {
  const mutation = useDecideOvertime();
  const {
    control,
    register,
    watch,
    setValue,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<OvertimeDecisionFormValues>({
    resolver: zodResolver(overtimeDecisionSchema),
    defaultValues: {
      decision: 'PAID',
      multiplier: 1.5,
      note: '',
    },
  });

  const decision = watch('decision');

  useEffect(() => {
    if (open && entry) {
      mutation.reset();
      reset({
        decision: entry.decision === 'UNPAID' ? 'UNPAID' : 'PAID',
        multiplier: entry.multiplier ?? 1.5,
        note: entry.note ?? '',
      });
    }
  }, [open, entry, reset]);

  const onSubmit = async (values: OvertimeDecisionFormValues) => {
    if (!entry) return;
    await mutation.mutateAsync({
      id: entry.id,
      payload: {
        decision: values.decision,
        multiplier: values.decision === 'PAID' ? values.multiplier : null,
        note: values.note?.trim() || null,
      },
    });
    onSuccess();
    onClose();
  };

  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="xs">
      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <DialogTitle>Quyết định giờ làm thêm</DialogTitle>
        <DialogContent>
          {entry && (
            <Stack spacing={2} sx={{ mt: 1 }}>
              <Typography variant="body2" color="text.secondary">
                Nhân viên: <strong>{entry.employeeName ?? `#${entry.employeeId}`}</strong> — Ngày{' '}
                <strong>{formatDate(entry.workDate)}</strong> — Thời lượng:{' '}
                <strong>{formatWorkHours(entry.minutes)}</strong> ({entry.minutes} phút)
              </Typography>
              {mutation.isError && (
                <Alert severity="error">{normalizeApiError(mutation.error).detail}</Alert>
              )}
              <Controller
                name="decision"
                control={control}
                render={({ field }) => (
                  <TextField {...field} select label="Quyết định" fullWidth>
                    <MenuItem value="PAID">Tính lương (PAID)</MenuItem>
                    <MenuItem value="UNPAID">Không tính lương (UNPAID)</MenuItem>
                  </TextField>
                )}
              />
              {decision === 'PAID' && (
                <>
                  <TextField
                    label="Hệ số tính lương"
                    type="number"
                    slotProps={{ htmlInput: { step: '0.1', min: '0.1' } }}
                    {...register('multiplier', { valueAsNumber: true })}
                    error={!!errors.multiplier}
                    helperText={errors.multiplier?.message}
                    fullWidth
                  />
                  <Stack direction="row" spacing={1}>
                    {PRESET_MULTIPLIERS.map((m) => (
                      <Chip
                        key={m}
                        label={`×${m.toFixed(1)}`}
                        size="small"
                        variant="outlined"
                        onClick={() => setValue('multiplier', m, { shouldValidate: true })}
                      />
                    ))}
                  </Stack>
                </>
              )}
              <TextField
                label="Ghi chú"
                multiline
                minRows={2}
                {...register('note')}
                error={!!errors.note}
                helperText={errors.note?.message}
                fullWidth
              />
            </Stack>
          )}
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose} disabled={mutation.isPending}>
            Hủy
          </Button>
          <Button type="submit" variant="contained" disabled={mutation.isPending}>
            {mutation.isPending ? 'Đang lưu...' : 'Xác nhận'}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  );
}
