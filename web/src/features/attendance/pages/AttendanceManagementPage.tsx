import {
  Alert,
  Box,
  Button,
  ButtonGroup,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  MenuItem,
  Paper,
  Snackbar,
  Stack,
  Tab,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TablePagination,
  TableRow,
  Tabs,
  TextField,
  Tooltip,
  Typography,
} from '@mui/material';
import dayjs from 'dayjs';
import { useMemo, useState } from 'react';
import { normalizeApiError } from '../../../api/errors';
import { formatDate } from '../../../lib/format';
import { StateView } from '../../../shared/components/StateView';
import { useEmployees } from '../../employee/hooks';
import {
  ATTENDANCE_SOURCE_LABEL,
  ATTENDANCE_STATUS_LABEL,
  DAY_TYPE_LABEL,
  DAY_TYPE_SHORT,
  OVERTIME_DECISION_LABEL,
  type AttendanceRecord,
  type AttendanceStatus,
  type OvertimeDecision,
  type OvertimeRecord,
} from '../api';
import { AttendanceCalendar } from '../components/AttendanceCalendar';
import { AttendanceSummaryDashboard } from '../components/AttendanceSummaryDashboard';
import { BulkAttendanceDialog } from '../components/BulkAttendanceDialog';
import { OvertimeDecisionDialog } from '../components/OvertimeDecisionDialog';
import { UpsertAttendanceDialog } from '../components/UpsertAttendanceDialog';
import {
  useApproveAttendance,
  useAttendanceList,
  useMonthAttendanceMatrix,
  useOvertimeList,
  useRejectAttendance,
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

export function AttendanceManagementPage() {
  const [tab, setTab] = useState(0);
  const [month, setMonth] = useState(dayjs().format('YYYY-MM'));
  const [overviewView, setOverviewView] = useState<'calendar' | 'matrix'>('calendar');
  const [calendarEmployeeId, setCalendarEmployeeId] = useState<number | ''>('');
  const [toast, setToast] = useState<string | null>(null);

  const [bulkOpen, setBulkOpen] = useState(false);
  const [editTarget, setEditTarget] = useState<{
    employeeId: number;
    employeeName: string;
    workDate: string;
    existing: AttendanceRecord | null;
  } | null>(null);
  const [rejectTarget, setRejectTarget] = useState<AttendanceRecord | null>(null);
  const [rejectReason, setRejectReason] = useState('');
  const [otTarget, setOtTarget] = useState<OvertimeRecord | null>(null);

  const [listFrom, setListFrom] = useState(dayjs().startOf('month').format('YYYY-MM-DD'));
  const [listTo, setListTo] = useState(dayjs().endOf('month').format('YYYY-MM-DD'));
  const [listEmployeeId, setListEmployeeId] = useState<number | ''>('');
  const [listStatus, setListStatus] = useState<AttendanceStatus | ''>('');
  const [listPage, setListPage] = useState(0);
  const [listSize, setListSize] = useState(20);

  const [pendingPage, setPendingPage] = useState(0);

  const [otDecision, setOtDecision] = useState<OvertimeDecision | ''>('PENDING');
  const [otFrom, setOtFrom] = useState(dayjs().startOf('month').format('YYYY-MM-DD'));
  const [otTo, setOtTo] = useState(dayjs().endOf('month').format('YYYY-MM-DD'));
  const [otPage, setOtPage] = useState(0);

  const employeesQuery = useEmployees({ page: 0, size: 100, status: 'ACTIVE' });
  const employees = employeesQuery.data?.items ?? [];

  const matrixFrom = dayjs(`${month}-01`).startOf('month').format('YYYY-MM-DD');
  const matrixTo = dayjs(`${month}-01`).endOf('month').format('YYYY-MM-DD');
  const daysInMonth = dayjs(`${month}-01`).daysInMonth();
  const dayNumbers = useMemo(
    () => Array.from({ length: daysInMonth }, (_, i) => i + 1),
    [daysInMonth],
  );

  const matrixQuery = useMonthAttendanceMatrix(matrixFrom, matrixTo, tab === 0);
  const listQuery = useAttendanceList(
    {
      from: listFrom || undefined,
      to: listTo || undefined,
      employeeId: listEmployeeId,
      status: listStatus,
      page: listPage,
      size: listSize,
    },
    tab === 1,
  );
  const pendingQuery = useAttendanceList(
    { status: 'PENDING', page: pendingPage, size: 20 },
    tab === 2,
  );
  const overtimeQuery = useOvertimeList(
    {
      decision: otDecision,
      from: otFrom || undefined,
      to: otTo || undefined,
      page: otPage,
      size: 20,
    },
    tab === 3,
  );

  const approveMutation = useApproveAttendance();
  const rejectMutation = useRejectAttendance();

  const monthRecords = matrixQuery.data ?? [];

  const calendarRecords = useMemo(
    () =>
      calendarEmployeeId === ''
        ? monthRecords
        : monthRecords.filter((r) => r.employeeId === calendarEmployeeId),
    [monthRecords, calendarEmployeeId],
  );

  const selectedEmployee = useMemo(
    () =>
      calendarEmployeeId === ''
        ? null
        : employees.find((e) => e.id === calendarEmployeeId) ?? null,
    [employees, calendarEmployeeId],
  );

  const matrixMap = useMemo(() => {
    const map = new Map<string, AttendanceRecord>();
    for (const rec of monthRecords) {
      map.set(`${rec.employeeId}_${rec.workDate}`, rec);
    }
    return map;
  }, [monthRecords]);

  const employeeBreakdown = useMemo(
    () =>
      calendarEmployeeId === ''
        ? employees.map((e) => ({ id: e.id, name: e.fullName, code: e.code }))
        : undefined,
    [employees, calendarEmployeeId],
  );

  const handleApprove = async (record: AttendanceRecord) => {
    await approveMutation.mutateAsync({ id: record.id });
    setToast(`Đã duyệt công ngày ${formatDate(record.workDate)}.`);
  };

  const handleConfirmReject = async () => {
    if (!rejectTarget || !rejectReason.trim()) return;
    await rejectMutation.mutateAsync({ id: rejectTarget.id, reason: rejectReason.trim() });
    setRejectTarget(null);
    setRejectReason('');
    setToast('Đã từ chối yêu cầu bổ sung công.');
  };

  const listItems = listQuery.data?.items ?? [];
  const pendingItems = pendingQuery.data?.items ?? [];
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
            Quản lý chấm công &amp; làm thêm
          </Typography>
          <Typography variant="body2" color="text.secondary">
            Theo dõi trực quan theo tờ lịch, thẻ thống kê công/phép/vắng, duyệt bổ sung và quyết định làm thêm.
          </Typography>
        </Box>
        <Button variant="contained" onClick={() => setBulkOpen(true)}>
          Ghi công hàng loạt
        </Button>
      </Stack>

      <Paper variant="outlined">
        <Tabs
          value={tab}
          onChange={(_, v: number) => setTab(v)}
          variant="scrollable"
          scrollButtons="auto"
          sx={{ borderBottom: 1, borderColor: 'divider', px: 1 }}
        >
          <Tab label="Lịch & Thống kê tháng" />
          <Tab label="Danh sách chi tiết" />
          <Tab label="Hàng đợi duyệt" />
          <Tab label="Giờ làm thêm" />
        </Tabs>

        {tab === 0 && (
          <Stack spacing={2.5} sx={{ p: 2 }}>
            {/* Thanh điều khiển tháng + lọc nhân viên + chọn chế độ Tờ lịch / Bảng ma trận */}
            <Stack
              direction={{ xs: 'column', md: 'row' }}
              spacing={2}
              sx={{ justifyContent: 'space-between', alignItems: { md: 'center' } }}
            >
              <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
                <TextField
                  size="small"
                  type="month"
                  label="Tháng"
                  value={month}
                  onChange={(e) => setMonth(e.target.value)}
                  slotProps={{ inputLabel: { shrink: true } }}
                />
                <TextField
                  size="small"
                  select
                  label="Nhân viên"
                  value={calendarEmployeeId}
                  onChange={(e) =>
                    setCalendarEmployeeId(e.target.value === '' ? '' : Number(e.target.value))
                  }
                  sx={{ minWidth: 220 }}
                >
                  <MenuItem value="">Tất cả nhân viên ({employees.length})</MenuItem>
                  {employees.map((e) => (
                    <MenuItem key={e.id} value={e.id}>
                      {e.code} — {e.fullName}
                    </MenuItem>
                  ))}
                </TextField>
              </Stack>

              <ButtonGroup size="small">
                <Button
                  variant={overviewView === 'calendar' ? 'contained' : 'outlined'}
                  onClick={() => setOverviewView('calendar')}
                >
                  Tờ lịch
                </Button>
                <Button
                  variant={overviewView === 'matrix' ? 'contained' : 'outlined'}
                  onClick={() => setOverviewView('matrix')}
                >
                  Bảng công (NV × Ngày)
                </Button>
              </ButtonGroup>
            </Stack>

            {/* Thẻ KPI + Biểu đồ Donut + Biểu đồ cột */}
            <AttendanceSummaryDashboard
              records={calendarRecords}
              employeeBreakdown={employeeBreakdown}
            />

            {/* Tờ lịch hoặc Bảng ma trận */}
            {employeesQuery.isLoading ||
            matrixQuery.isLoading ||
            employeesQuery.isError ||
            matrixQuery.isError ||
            employees.length === 0 ? (
              <StateView
                loading={employeesQuery.isLoading || matrixQuery.isLoading}
                error={
                  employeesQuery.isError
                    ? normalizeApiError(employeesQuery.error).detail
                    : matrixQuery.isError
                      ? normalizeApiError(matrixQuery.error).detail
                      : null
                }
                onRetry={() => {
                  employeesQuery.refetch();
                  matrixQuery.refetch();
                }}
                empty={
                  !employeesQuery.isLoading &&
                  !matrixQuery.isLoading &&
                  !employeesQuery.isError &&
                  !matrixQuery.isError &&
                  employees.length === 0
                }
                emptyMessage="Chưa có nhân viên đang hoạt động."
              />
            ) : overviewView === 'calendar' ? (
              <Box>
                <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mb: 1 }}>
                  {selectedEmployee
                    ? `Đang xem tờ lịch của ${selectedEmployee.fullName} — bấm vào từng ngày để ghi hoặc sửa công.`
                    : 'Đang xem tổng hợp toàn đội — bấm vào một ngày để lọc danh sách chi tiết ngày đó, hoặc chọn 1 nhân viên để chấm công trực tiếp trên lịch.'}
                </Typography>
                <AttendanceCalendar
                  month={month}
                  onMonthChange={setMonth}
                  records={calendarRecords}
                  mode={selectedEmployee ? 'single' : 'group'}
                  onDayClick={(workDate, rec) => {
                    if (selectedEmployee) {
                      setEditTarget({
                        employeeId: selectedEmployee.id,
                        employeeName: selectedEmployee.fullName,
                        workDate,
                        existing: rec,
                      });
                    } else {
                      setListFrom(workDate);
                      setListTo(workDate);
                      setListEmployeeId('');
                      setListStatus('');
                      setListPage(0);
                      setTab(1);
                    }
                  }}
                />
              </Box>
            ) : (
              <TableContainer sx={{ maxHeight: 560, border: '1px solid', borderColor: 'divider', borderRadius: 1 }}>
                <Table size="small" stickyHeader>
                  <TableHead>
                    <TableRow>
                      <TableCell
                        sx={{
                          minWidth: 170,
                          position: 'sticky',
                          left: 0,
                          zIndex: 3,
                          bgcolor: 'background.paper',
                        }}
                      >
                        Nhân viên
                      </TableCell>
                      <TableCell align="right" sx={{ minWidth: 72 }}>
                        Tổng công
                      </TableCell>
                      {dayNumbers.map((d) => (
                        <TableCell key={d} align="center" sx={{ minWidth: 46, px: 0.5 }}>
                          {d}
                        </TableCell>
                      ))}
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {(selectedEmployee ? [selectedEmployee] : employees).map((emp) => {
                      let totalRegular = 0;
                      for (const d of dayNumbers) {
                        const wd = `${month}-${String(d).padStart(2, '0')}`;
                        const rec = matrixMap.get(`${emp.id}_${wd}`);
                        if (rec && rec.status === 'CONFIRMED') {
                          totalRegular += rec.regularMinutes;
                        }
                      }
                      return (
                        <TableRow key={emp.id} hover>
                          <TableCell
                            sx={{
                              position: 'sticky',
                              left: 0,
                              zIndex: 1,
                              bgcolor: 'background.paper',
                              fontWeight: 500,
                            }}
                          >
                            {emp.fullName}
                            <Typography variant="caption" color="text.secondary" sx={{ display: 'block' }}>
                              {emp.code}
                            </Typography>
                          </TableCell>
                          <TableCell align="right" sx={{ fontWeight: 700 }}>
                            {formatWorkDays(totalRegular)}
                          </TableCell>
                          {dayNumbers.map((d) => {
                            const wd = `${month}-${String(d).padStart(2, '0')}`;
                            const rec = matrixMap.get(`${emp.id}_${wd}`) ?? null;
                            const label = !rec
                              ? '·'
                              : rec.dayType === 'WORK'
                                ? formatWorkDays(rec.regularMinutes)
                                : DAY_TYPE_SHORT[rec.dayType];
                            const bgColor = !rec
                              ? 'transparent'
                              : rec.status === 'PENDING'
                                ? 'warning.light'
                                : rec.status === 'REJECTED'
                                  ? 'error.light'
                                  : rec.overtimeMinutes > 0
                                    ? 'info.light'
                                    : 'success.light';
                            return (
                              <TableCell
                                key={d}
                                align="center"
                                onClick={() =>
                                  setEditTarget({
                                    employeeId: emp.id,
                                    employeeName: emp.fullName,
                                    workDate: wd,
                                    existing: rec,
                                  })
                                }
                                sx={{
                                  px: 0.5,
                                  cursor: 'pointer',
                                  '&:hover': { bgcolor: 'action.hover' },
                                }}
                              >
                                <Tooltip
                                  title={
                                    rec
                                      ? `${DAY_TYPE_LABEL[rec.dayType]} • ${ATTENDANCE_STATUS_LABEL[rec.status]}${
                                          rec.overtimeMinutes > 0
                                            ? ` • OT ${formatWorkHours(rec.overtimeMinutes)}`
                                            : ''
                                        }`
                                      : 'Bấm để ghi công'
                                  }
                                >
                                  <Box
                                    sx={{
                                      borderRadius: 1,
                                      py: 0.25,
                                      fontSize: '0.75rem',
                                      bgcolor: rec ? bgColor : 'transparent',
                                      color: rec ? 'common.white' : 'text.disabled',
                                      fontWeight: rec ? 600 : 400,
                                    }}
                                  >
                                    {label}
                                  </Box>
                                </Tooltip>
                              </TableCell>
                            );
                          })}
                        </TableRow>
                      );
                    })}
                  </TableBody>
                </Table>
              </TableContainer>
            )}
          </Stack>
        )}

        {tab === 1 && (
          <Box sx={{ p: 2 }}>
            <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ mb: 2 }}>
              <TextField
                size="small"
                type="date"
                label="Từ ngày"
                value={listFrom}
                onChange={(e) => {
                  setListFrom(e.target.value);
                  setListPage(0);
                }}
                slotProps={{ inputLabel: { shrink: true } }}
              />
              <TextField
                size="small"
                type="date"
                label="Đến ngày"
                value={listTo}
                onChange={(e) => {
                  setListTo(e.target.value);
                  setListPage(0);
                }}
                slotProps={{ inputLabel: { shrink: true } }}
              />
              <TextField
                size="small"
                select
                label="Nhân viên"
                value={listEmployeeId}
                onChange={(e) => {
                  setListEmployeeId(e.target.value === '' ? '' : Number(e.target.value));
                  setListPage(0);
                }}
                sx={{ minWidth: 180 }}
              >
                <MenuItem value="">Tất cả</MenuItem>
                {employees.map((e) => (
                  <MenuItem key={e.id} value={e.id}>
                    {e.code} — {e.fullName}
                  </MenuItem>
                ))}
              </TextField>
              <TextField
                size="small"
                select
                label="Trạng thái"
                value={listStatus}
                onChange={(e) => {
                  setListStatus(e.target.value as AttendanceStatus | '');
                  setListPage(0);
                }}
                sx={{ minWidth: 150 }}
              >
                <MenuItem value="">Tất cả</MenuItem>
                <MenuItem value="CONFIRMED">Đã xác nhận</MenuItem>
                <MenuItem value="PENDING">Chờ duyệt</MenuItem>
                <MenuItem value="REJECTED">Từ chối</MenuItem>
              </TextField>
            </Stack>

            {listQuery.isLoading || listQuery.isError || listItems.length === 0 ? (
              <StateView
                loading={listQuery.isLoading}
                error={listQuery.isError ? normalizeApiError(listQuery.error).detail : null}
                onRetry={() => listQuery.refetch()}
                empty={!listQuery.isLoading && !listQuery.isError && listItems.length === 0}
                emptyMessage="Không có bản ghi chấm công nào khớp bộ lọc."
              />
            ) : (
              <>
                <TableContainer>
                  <Table size="small">
                    <TableHead>
                      <TableRow>
                        <TableCell>Ngày</TableCell>
                        <TableCell>Nhân viên</TableCell>
                        <TableCell>Loại ngày</TableCell>
                        <TableCell>Giờ làm</TableCell>
                        <TableCell align="right">Công</TableCell>
                        <TableCell align="right">Làm thêm</TableCell>
                        <TableCell>Nguồn</TableCell>
                        <TableCell>Trạng thái</TableCell>
                        <TableCell align="right">Thao tác</TableCell>
                      </TableRow>
                    </TableHead>
                    <TableBody>
                      {listItems.map((row) => (
                        <TableRow key={row.id} hover>
                          <TableCell>{formatDate(row.workDate)}</TableCell>
                          <TableCell>{row.employeeName ?? `#${row.employeeId}`}</TableCell>
                          <TableCell>{DAY_TYPE_LABEL[row.dayType]}</TableCell>
                          <TableCell>
                            {row.checkInAt ? dayjs(row.checkInAt).format('HH:mm') : '—'} –{' '}
                            {row.checkOutAt ? dayjs(row.checkOutAt).format('HH:mm') : '—'}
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
                          <TableCell align="right">
                            <Button
                              size="small"
                              onClick={() =>
                                setEditTarget({
                                  employeeId: row.employeeId,
                                  employeeName: row.employeeName ?? `#${row.employeeId}`,
                                  workDate: row.workDate,
                                  existing: row,
                                })
                              }
                            >
                              Sửa
                            </Button>
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </TableContainer>
                <TablePagination
                  component="div"
                  count={listQuery.data?.totalItems ?? 0}
                  page={listPage}
                  onPageChange={(_, p) => setListPage(p)}
                  rowsPerPage={listSize}
                  onRowsPerPageChange={(e) => {
                    setListSize(Number(e.target.value));
                    setListPage(0);
                  }}
                  rowsPerPageOptions={[10, 20, 50]}
                  labelRowsPerPage="Số dòng:"
                />
              </>
            )}
          </Box>
        )}

        {tab === 2 && (
          <Box sx={{ p: 2 }}>
            {(approveMutation.isError || rejectMutation.isError) && (
              <Alert severity="error" sx={{ mb: 2 }}>
                {normalizeApiError(approveMutation.error ?? rejectMutation.error).detail}
              </Alert>
            )}
            {pendingQuery.isLoading || pendingQuery.isError || pendingItems.length === 0 ? (
              <StateView
                loading={pendingQuery.isLoading}
                error={pendingQuery.isError ? normalizeApiError(pendingQuery.error).detail : null}
                onRetry={() => pendingQuery.refetch()}
                empty={!pendingQuery.isLoading && !pendingQuery.isError && pendingItems.length === 0}
                emptyMessage="Không có yêu cầu bổ sung công nào đang chờ duyệt."
              />
            ) : (
              <>
                <TableContainer>
                  <Table size="small">
                    <TableHead>
                      <TableRow>
                        <TableCell>Ngày</TableCell>
                        <TableCell>Nhân viên</TableCell>
                        <TableCell>Giờ vào / ra</TableCell>
                        <TableCell align="right">Công dự kiến</TableCell>
                        <TableCell>Lý do bổ sung</TableCell>
                        <TableCell align="right">Quyết định</TableCell>
                      </TableRow>
                    </TableHead>
                    <TableBody>
                      {pendingItems.map((row) => (
                        <TableRow key={row.id} hover>
                          <TableCell>{formatDate(row.workDate)}</TableCell>
                          <TableCell>{row.employeeName ?? `#${row.employeeId}`}</TableCell>
                          <TableCell>
                            {row.checkInAt ? dayjs(row.checkInAt).format('HH:mm') : '—'} –{' '}
                            {row.checkOutAt ? dayjs(row.checkOutAt).format('HH:mm') : '—'}
                            {row.breakMinutes > 0 ? ` (nghỉ ${row.breakMinutes}p)` : ''}
                          </TableCell>
                          <TableCell align="right">
                            {formatWorkDays(row.regularMinutes)}
                            {row.overtimeMinutes > 0
                              ? ` (+${formatWorkHours(row.overtimeMinutes)} OT)`
                              : ''}
                          </TableCell>
                          <TableCell>{row.requestReason || '—'}</TableCell>
                          <TableCell align="right">
                            <Stack direction="row" spacing={1} sx={{ justifyContent: 'flex-end' }}>
                              <Button
                                size="small"
                                variant="contained"
                                color="success"
                                disabled={approveMutation.isPending}
                                onClick={() => handleApprove(row)}
                              >
                                Duyệt
                              </Button>
                              <Button
                                size="small"
                                variant="outlined"
                                color="error"
                                onClick={() => {
                                  setRejectTarget(row);
                                  setRejectReason('');
                                }}
                              >
                                Từ chối
                              </Button>
                            </Stack>
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </TableContainer>
                <TablePagination
                  component="div"
                  count={pendingQuery.data?.totalItems ?? 0}
                  page={pendingPage}
                  onPageChange={(_, p) => setPendingPage(p)}
                  rowsPerPage={20}
                  rowsPerPageOptions={[20]}
                />
              </>
            )}
          </Box>
        )}

        {tab === 3 && (
          <Box sx={{ p: 2 }}>
            <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ mb: 2 }}>
              <TextField
                size="small"
                select
                label="Trạng thái"
                value={otDecision}
                onChange={(e) => {
                  setOtDecision(e.target.value as OvertimeDecision | '');
                  setOtPage(0);
                }}
                sx={{ minWidth: 180 }}
              >
                <MenuItem value="">Tất cả</MenuItem>
                <MenuItem value="PENDING">Chờ quyết định</MenuItem>
                <MenuItem value="PAID">Tính lương (PAID)</MenuItem>
                <MenuItem value="UNPAID">Không tính lương (UNPAID)</MenuItem>
              </TextField>
              <TextField
                size="small"
                type="date"
                label="Từ ngày"
                value={otFrom}
                onChange={(e) => {
                  setOtFrom(e.target.value);
                  setOtPage(0);
                }}
                slotProps={{ inputLabel: { shrink: true } }}
              />
              <TextField
                size="small"
                type="date"
                label="Đến ngày"
                value={otTo}
                onChange={(e) => {
                  setOtTo(e.target.value);
                  setOtPage(0);
                }}
                slotProps={{ inputLabel: { shrink: true } }}
              />
            </Stack>

            {overtimeQuery.isLoading || overtimeQuery.isError || overtimeItems.length === 0 ? (
              <StateView
                loading={overtimeQuery.isLoading}
                error={overtimeQuery.isError ? normalizeApiError(overtimeQuery.error).detail : null}
                onRetry={() => overtimeQuery.refetch()}
                empty={!overtimeQuery.isLoading && !overtimeQuery.isError && overtimeItems.length === 0}
                emptyMessage="Không có dòng giờ làm thêm nào."
              />
            ) : (
              <>
                <TableContainer>
                  <Table size="small">
                    <TableHead>
                      <TableRow>
                        <TableCell>Ngày</TableCell>
                        <TableCell>Nhân viên</TableCell>
                        <TableCell align="right">Thời lượng</TableCell>
                        <TableCell>Quyết định</TableCell>
                        <TableCell align="right">Hệ số</TableCell>
                        <TableCell>Ghi chú</TableCell>
                        <TableCell align="right">Thao tác</TableCell>
                      </TableRow>
                    </TableHead>
                    <TableBody>
                      {overtimeItems.map((ot) => (
                        <TableRow key={ot.id} hover>
                          <TableCell>{formatDate(ot.workDate)}</TableCell>
                          <TableCell>{ot.employeeName ?? `#${ot.employeeId}`}</TableCell>
                          <TableCell align="right">
                            {formatWorkHours(ot.minutes)} ({ot.minutes}p)
                          </TableCell>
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
                          <TableCell align="right">
                            <Button size="small" variant="outlined" onClick={() => setOtTarget(ot)}>
                              Quyết định
                            </Button>
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </TableContainer>
                <TablePagination
                  component="div"
                  count={overtimeQuery.data?.totalItems ?? 0}
                  page={otPage}
                  onPageChange={(_, p) => setOtPage(p)}
                  rowsPerPage={20}
                  rowsPerPageOptions={[20]}
                />
              </>
            )}
          </Box>
        )}
      </Paper>

      {editTarget && (
        <UpsertAttendanceDialog
          open
          employeeId={editTarget.employeeId}
          employeeName={editTarget.employeeName}
          workDate={editTarget.workDate}
          existing={editTarget.existing}
          onClose={() => setEditTarget(null)}
          onSuccess={() => setToast('Đã lưu bản ghi chấm công.')}
        />
      )}

      <BulkAttendanceDialog
        open={bulkOpen}
        employees={employees}
        onClose={() => setBulkOpen(false)}
        onSuccess={() => setToast('Đã ghi công hàng loạt thành công.')}
      />

      <OvertimeDecisionDialog
        open={!!otTarget}
        entry={otTarget}
        onClose={() => setOtTarget(null)}
        onSuccess={() => setToast('Đã lưu quyết định giờ làm thêm.')}
      />

      <Dialog open={!!rejectTarget} onClose={() => setRejectTarget(null)} fullWidth maxWidth="xs">
        <DialogTitle>Từ chối yêu cầu bổ sung công</DialogTitle>
        <DialogContent>
          <TextField
            autoFocus
            margin="dense"
            label="Lý do từ chối *"
            fullWidth
            multiline
            minRows={2}
            value={rejectReason}
            onChange={(e) => setRejectReason(e.target.value)}
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setRejectTarget(null)}>Hủy</Button>
          <Button
            color="error"
            variant="contained"
            disabled={!rejectReason.trim() || rejectMutation.isPending}
            onClick={handleConfirmReject}
          >
            Xác nhận từ chối
          </Button>
        </DialogActions>
      </Dialog>

      <Snackbar open={!!toast} autoHideDuration={4000} onClose={() => setToast(null)}>
        <Alert severity="success" onClose={() => setToast(null)}>
          {toast}
        </Alert>
      </Snackbar>
    </Stack>
  );
}
