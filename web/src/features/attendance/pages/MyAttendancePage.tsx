import {
  Alert,
  Box,
  Button,
  ButtonGroup,
  Card,
  CardContent,
  Chip,
  Paper,
  Snackbar,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  TextField,
  Typography,
} from '@mui/material';
import dayjs from 'dayjs';
import { useMemo, useState } from 'react';
import { normalizeApiError } from '../../../api/errors';
import { formatDate } from '../../../lib/format';
import { StateView } from '../../../shared/components/StateView';
import {
  ATTENDANCE_SOURCE_LABEL,
  ATTENDANCE_STATUS_LABEL,
  DAY_TYPE_LABEL,
  OVERTIME_DECISION_LABEL,
  type AttendanceStatus,
  type OvertimeDecision,
} from '../api';
import { AttendanceCalendar } from '../components/AttendanceCalendar';
import { AttendanceRequestDialog } from '../components/AttendanceRequestDialog';
import { AttendanceSummaryDashboard } from '../components/AttendanceSummaryDashboard';
import {
  useCheckIn,
  useCheckOut,
  useMyMonthlyAttendance,
  useOvertimeList,
} from '../hooks';
import { formatWorkDays, formatWorkHours } from '../schemas';

const STATUS_COLOR: Record<AttendanceStatus, 'success' | 'warning' | 'error'> = {
  CONFIRMED: 'success',
  PENDING: 'warning',
  REJECTED: 'error',
};

const OT_COLOR: Record<OvertimeDecision, 'warning' | 'success' | 'default'> = {
  PENDING: 'warning',
  PAID: 'success',
  UNPAID: 'default',
};

export function MyAttendancePage() {
  const [month, setMonth] = useState(dayjs().format('YYYY-MM'));
  const [viewMode, setViewMode] = useState<'calendar' | 'table'>('calendar');
  const [note, setNote] = useState('');
  const [breakMinutes, setBreakMinutes] = useState(60);
  const [requestOpen, setRequestOpen] = useState(false);
  const [requestDate, setRequestDate] = useState<string | null>(null);
  const [toast, setToast] = useState<string | null>(null);

  const monthQuery = useMyMonthlyAttendance(month);
  const todayMonth = dayjs().format('YYYY-MM');
  const todayQuery = useMyMonthlyAttendance(todayMonth, month !== todayMonth);

  const monthStart = dayjs(`${month}-01`).startOf('month').format('YYYY-MM-DD');
  const monthEnd = dayjs(`${month}-01`).endOf('month').format('YYYY-MM-DD');
  const overtimeQuery = useOvertimeList({ from: monthStart, to: monthEnd, size: 50 });

  const checkInMutation = useCheckIn();
  const checkOutMutation = useCheckOut();

  const todayStr = dayjs().format('YYYY-MM-DD');
  const todayRecords = month === todayMonth ? monthQuery.data : todayQuery.data;
  const todayRecord = useMemo(
    () => todayRecords?.find((r) => r.workDate === todayStr) ?? null,
    [todayRecords, todayStr],
  );

  const handleCheckIn = async () => {
    await checkInMutation.mutateAsync(note.trim() || null);
    setNote('');
    setToast('Đã bấm vào ca thành công.');
  };

  const handleCheckOut = async () => {
    await checkOutMutation.mutateAsync(Math.max(0, breakMinutes));
    setToast('Đã bấm ra ca thành công.');
  };

  const monthRecords = monthQuery.data ?? [];
  const overtimeItems = overtimeQuery.data?.items ?? [];

  return (
    <Stack spacing={3}>
      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={2}
        sx={{ justifyContent: 'space-between', alignItems: { sm: 'center' } }}
      >
        <Box>
          <Typography variant="h5" sx={{ fontWeight: 700 }}>
            Chấm công của tôi
          </Typography>
          <Typography variant="body2" color="text.secondary">
            Giờ vào ca / ra ca được ghi nhận tự động theo giờ máy chủ.
          </Typography>
        </Box>
        <Button
          variant="outlined"
          onClick={() => {
            setRequestDate(null);
            setRequestOpen(true);
          }}
        >
          Gửi yêu cầu bổ sung công
        </Button>
      </Stack>

      <Card variant="outlined">
        <CardContent>
          <Stack spacing={2}>
            <Stack
              direction={{ xs: 'column', sm: 'row' }}
              spacing={1}
              sx={{ justifyContent: 'space-between', alignItems: { sm: 'center' } }}
            >
              <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
                Hôm nay ({formatDate(todayStr)})
              </Typography>
              {todayRecord ? (
                <Chip
                  size="small"
                  color={STATUS_COLOR[todayRecord.status]}
                  label={
                    todayRecord.checkOutAt
                      ? `Đã hoàn tất (${formatWorkHours(todayRecord.workedMinutes)})`
                      : 'Đang trong ca làm việc'
                  }
                />
              ) : (
                <Chip size="small" variant="outlined" label="Chưa vào ca" />
              )}
            </Stack>

            {(checkInMutation.isError || checkOutMutation.isError) && (
              <Alert severity="error">
                {normalizeApiError(checkInMutation.error ?? checkOutMutation.error).detail}
              </Alert>
            )}

            {!todayRecord ? (
              <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ alignItems: 'stretch' }}>
                <TextField
                  size="small"
                  label="Ghi chú vào ca (tùy chọn)"
                  value={note}
                  onChange={(e) => setNote(e.target.value)}
                  fullWidth
                />
                <Button
                  variant="contained"
                  color="primary"
                  size="large"
                  onClick={handleCheckIn}
                  disabled={checkInMutation.isPending}
                  sx={{ minWidth: 160 }}
                >
                  {checkInMutation.isPending ? 'Đang ghi...' : 'Vào ca'}
                </Button>
              </Stack>
            ) : !todayRecord.checkOutAt ? (
              <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ alignItems: { sm: 'center' } }}>
                <Typography variant="body2">
                  Giờ vào ca:{' '}
                  <strong>
                    {todayRecord.checkInAt ? dayjs(todayRecord.checkInAt).format('HH:mm:ss') : '—'}
                  </strong>
                </Typography>
                <TextField
                  size="small"
                  type="number"
                  label="Phút nghỉ trưa"
                  value={breakMinutes}
                  onChange={(e) => setBreakMinutes(Math.max(0, Number(e.target.value) || 0))}
                  sx={{ width: 160 }}
                />
                <Button
                  variant="contained"
                  color="success"
                  size="large"
                  onClick={handleCheckOut}
                  disabled={checkOutMutation.isPending}
                  sx={{ minWidth: 160 }}
                >
                  {checkOutMutation.isPending ? 'Đang ghi...' : 'Ra ca'}
                </Button>
              </Stack>
            ) : (
              <Stack direction={{ xs: 'column', sm: 'row' }} spacing={3}>
                <Typography variant="body2">
                  Vào: <strong>{dayjs(todayRecord.checkInAt).format('HH:mm')}</strong>
                </Typography>
                <Typography variant="body2">
                  Ra: <strong>{dayjs(todayRecord.checkOutAt).format('HH:mm')}</strong>
                </Typography>
                <Typography variant="body2">
                  Nghỉ: <strong>{todayRecord.breakMinutes} phút</strong>
                </Typography>
                <Typography variant="body2">
                  Công: <strong>{formatWorkDays(todayRecord.regularMinutes)} công</strong>
                  {todayRecord.overtimeMinutes > 0
                    ? ` (+${formatWorkHours(todayRecord.overtimeMinutes)} tăng ca)`
                    : ''}
                </Typography>
              </Stack>
            )}
          </Stack>
        </CardContent>
      </Card>

      {/* Thẻ KPI + Biểu đồ công/phép/vắng */}
      <AttendanceSummaryDashboard records={monthRecords} />

      {/* Nút chuyển đổi Tờ lịch / Bảng chi tiết */}
      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={1.5}
        sx={{ justifyContent: 'space-between', alignItems: { sm: 'center' } }}
      >
        <Typography variant="subtitle1" sx={{ fontWeight: 700 }}>
          Lịch chấm công tháng {dayjs(`${month}-01`).format('MM/YYYY')}
        </Typography>
        <ButtonGroup size="small">
          <Button
            variant={viewMode === 'calendar' ? 'contained' : 'outlined'}
            onClick={() => setViewMode('calendar')}
          >
            Tờ lịch
          </Button>
          <Button
            variant={viewMode === 'table' ? 'contained' : 'outlined'}
            onClick={() => setViewMode('table')}
          >
            Bảng chi tiết
          </Button>
        </ButtonGroup>
      </Stack>

      {monthQuery.isLoading || monthQuery.isError ? (
        <Paper variant="outlined" sx={{ p: 2 }}>
          <StateView
            loading={monthQuery.isLoading}
            error={monthQuery.isError ? normalizeApiError(monthQuery.error).detail : null}
            onRetry={() => monthQuery.refetch()}
          />
        </Paper>
      ) : viewMode === 'calendar' ? (
        <AttendanceCalendar
          month={month}
          onMonthChange={setMonth}
          records={monthRecords}
          mode="single"
          onDayClick={(workDate, rec) => {
            if (!rec) {
              setRequestDate(workDate);
              setRequestOpen(true);
            }
          }}
        />
      ) : (
        <Paper variant="outlined" sx={{ p: 2 }}>
          {monthRecords.length === 0 ? (
            <StateView empty emptyMessage="Chưa có bản ghi chấm công nào trong tháng này." />
          ) : (
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Ngày</TableCell>
                    <TableCell>Loại ngày</TableCell>
                    <TableCell>Giờ vào / ra</TableCell>
                    <TableCell align="right">Công</TableCell>
                    <TableCell align="right">Làm thêm</TableCell>
                    <TableCell>Nguồn</TableCell>
                    <TableCell>Trạng thái</TableCell>
                    <TableCell>Ghi chú / Lý do</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {monthRecords.map((row) => (
                    <TableRow key={row.id} hover>
                      <TableCell>{formatDate(row.workDate)}</TableCell>
                      <TableCell>{DAY_TYPE_LABEL[row.dayType]}</TableCell>
                      <TableCell>
                        {row.checkInAt ? dayjs(row.checkInAt).format('HH:mm') : '—'} –{' '}
                        {row.checkOutAt ? dayjs(row.checkOutAt).format('HH:mm') : '—'}
                        {row.breakMinutes > 0 ? ` (nghỉ ${row.breakMinutes}p)` : ''}
                      </TableCell>
                      <TableCell align="right">{formatWorkDays(row.regularMinutes)}</TableCell>
                      <TableCell align="right">
                        {row.overtimeMinutes > 0 ? formatWorkHours(row.overtimeMinutes) : '—'}
                      </TableCell>
                      <TableCell>{ATTENDANCE_SOURCE_LABEL[row.source]}</TableCell>
                      <TableCell>
                        <Chip
                          size="small"
                          color={STATUS_COLOR[row.status]}
                          label={ATTENDANCE_STATUS_LABEL[row.status]}
                        />
                      </TableCell>
                      <TableCell>{row.note || row.requestReason || '—'}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          )}
        </Paper>
      )}

      <Paper variant="outlined" sx={{ p: 2 }}>
        <Typography variant="subtitle1" sx={{ fontWeight: 600, mb: 1.5 }}>
          Giờ làm thêm của tôi trong tháng
        </Typography>
        {overtimeQuery.isLoading || overtimeQuery.isError || overtimeItems.length === 0 ? (
          <StateView
            loading={overtimeQuery.isLoading}
            error={overtimeQuery.isError ? normalizeApiError(overtimeQuery.error).detail : null}
            onRetry={() => overtimeQuery.refetch()}
            empty={!overtimeQuery.isLoading && !overtimeQuery.isError && overtimeItems.length === 0}
            emptyMessage="Không có giờ làm thêm nào trong tháng này."
          />
        ) : (
          <TableContainer>
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Ngày</TableCell>
                  <TableCell align="right">Thời lượng</TableCell>
                  <TableCell>Quyết định</TableCell>
                  <TableCell align="right">Hệ số</TableCell>
                  <TableCell>Ghi chú</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {overtimeItems.map((ot) => (
                  <TableRow key={ot.id} hover>
                    <TableCell>{formatDate(ot.workDate)}</TableCell>
                    <TableCell align="right">{formatWorkHours(ot.minutes)}</TableCell>
                    <TableCell>
                      <Chip
                        size="small"
                        color={OT_COLOR[ot.decision]}
                        label={OVERTIME_DECISION_LABEL[ot.decision]}
                      />
                    </TableCell>
                    <TableCell align="right">
                      {ot.multiplier != null ? `×${ot.multiplier}` : '—'}
                    </TableCell>
                    <TableCell>{ot.note || '—'}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        )}
      </Paper>

      <AttendanceRequestDialog
        open={requestOpen}
        initialWorkDate={requestDate}
        onClose={() => setRequestOpen(false)}
        onSuccess={() => setToast('Đã gửi yêu cầu bổ sung công, chờ quản lý duyệt.')}
      />

      <Snackbar open={!!toast} autoHideDuration={4000} onClose={() => setToast(null)}>
        <Alert severity="success" onClose={() => setToast(null)}>
          {toast}
        </Alert>
      </Snackbar>
    </Stack>
  );
}
