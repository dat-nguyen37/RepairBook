import {
  Alert,
  Button,
  Checkbox,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControlLabel,
  FormGroup,
  MenuItem,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import dayjs from 'dayjs';
import { useEffect, useState } from 'react';
import { normalizeApiError } from '../../../api/errors';
import { type EmployeeSummary } from '../../employee/api';
import { DAY_TYPE_LABEL, type DayType } from '../api';
import { useBulkAttendance } from '../hooks';
import { buildVnIsoInstant } from '../schemas';

interface Props {
  open: boolean;
  employees: EmployeeSummary[];
  onClose: () => void;
  onSuccess: () => void;
}

export function BulkAttendanceDialog({ open, employees, onClose, onSuccess }: Props) {
  const mutation = useBulkAttendance();
  const [workDate, setWorkDate] = useState(dayjs().format('YYYY-MM-DD'));
  const [dayType, setDayType] = useState<DayType>('WORK');
  const [checkInTime, setCheckInTime] = useState('08:00');
  const [checkOutTime, setCheckOutTime] = useState('17:00');
  const [breakMinutes, setBreakMinutes] = useState(60);
  const [note, setNote] = useState('');
  const [selectedIds, setSelectedIds] = useState<number[]>([]);
  const [validationError, setValidationError] = useState<string | null>(null);

  useEffect(() => {
    if (open) {
      mutation.reset();
      setValidationError(null);
      setWorkDate(dayjs().format('YYYY-MM-DD'));
      setDayType('WORK');
      setCheckInTime('08:00');
      setCheckOutTime('17:00');
      setBreakMinutes(60);
      setNote('');
      setSelectedIds(employees.filter((e) => e.status === 'ACTIVE').map((e) => e.id));
    }
  }, [open, employees]);

  const toggleEmployee = (id: number) => {
    setSelectedIds((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));
  };

  const handleSubmit = async () => {
    setValidationError(null);
    if (selectedIds.length === 0) {
      setValidationError('Vui lòng chọn ít nhất một nhân viên.');
      return;
    }
    if (dayType === 'WORK' && checkOutTime <= checkInTime) {
      setValidationError('Giờ ra ca phải sau giờ vào ca.');
      return;
    }

    await mutation.mutateAsync({
      workDate,
      employeeIds: selectedIds,
      dayType,
      checkInAt: dayType === 'WORK' ? buildVnIsoInstant(workDate, checkInTime) : null,
      checkOutAt: dayType === 'WORK' ? buildVnIsoInstant(workDate, checkOutTime) : null,
      breakMinutes: dayType === 'WORK' ? breakMinutes : 0,
      note: note.trim() || null,
    });
    onSuccess();
    onClose();
  };

  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="sm">
      <DialogTitle>Ghi công hàng loạt</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ mt: 1 }}>
          {validationError && <Alert severity="warning">{validationError}</Alert>}
          {mutation.isError && (
            <Alert severity="error">{normalizeApiError(mutation.error).detail}</Alert>
          )}
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
            <TextField
              label="Ngày công"
              type="date"
              value={workDate}
              onChange={(e) => setWorkDate(e.target.value)}
              slotProps={{ inputLabel: { shrink: true } }}
              fullWidth
            />
            <TextField
              select
              label="Loại ngày"
              value={dayType}
              onChange={(e) => setDayType(e.target.value as DayType)}
              fullWidth
            >
              {(Object.keys(DAY_TYPE_LABEL) as DayType[]).map((key) => (
                <MenuItem key={key} value={key}>
                  {DAY_TYPE_LABEL[key]}
                </MenuItem>
              ))}
            </TextField>
          </Stack>
          {dayType === 'WORK' && (
            <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
              <TextField
                label="Giờ vào"
                type="time"
                value={checkInTime}
                onChange={(e) => setCheckInTime(e.target.value)}
                slotProps={{ inputLabel: { shrink: true } }}
                fullWidth
              />
              <TextField
                label="Giờ ra"
                type="time"
                value={checkOutTime}
                onChange={(e) => setCheckOutTime(e.target.value)}
                slotProps={{ inputLabel: { shrink: true } }}
                fullWidth
              />
              <TextField
                label="Phút nghỉ"
                type="number"
                value={breakMinutes}
                onChange={(e) => setBreakMinutes(Math.max(0, Number(e.target.value) || 0))}
                fullWidth
              />
            </Stack>
          )}
          <TextField
            label="Ghi chú"
            value={note}
            onChange={(e) => setNote(e.target.value)}
            fullWidth
          />
          <div>
            <Typography variant="subtitle2" sx={{ mb: 0.5 }}>
              Chọn nhân viên ({selectedIds.length}/{employees.length})
            </Typography>
            <FormGroup
              sx={{
                maxHeight: 200,
                overflowY: 'auto',
                border: '1px solid',
                borderColor: 'divider',
                borderRadius: 1,
                px: 1.5,
                py: 0.5,
              }}
            >
              {employees.map((emp) => (
                <FormControlLabel
                  key={emp.id}
                  control={
                    <Checkbox
                      size="small"
                      checked={selectedIds.includes(emp.id)}
                      onChange={() => toggleEmployee(emp.id)}
                    />
                  }
                  label={`${emp.code} — ${emp.fullName}`}
                />
              ))}
            </FormGroup>
          </div>
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose} disabled={mutation.isPending}>
          Hủy
        </Button>
        <Button variant="contained" onClick={handleSubmit} disabled={mutation.isPending}>
          {mutation.isPending ? 'Đang ghi...' : `Ghi công (${selectedIds.length})`}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
