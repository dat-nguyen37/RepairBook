import { zodResolver } from '@hookform/resolvers/zod';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  Collapse,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  MenuItem,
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
import { Fragment, useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { useNavigate, useParams } from 'react-router-dom';
import { normalizeApiError } from '../../../api/errors';
import { useAuth } from '../../../app/auth/AuthContext';
import { formatMoney } from '../../../lib/format';
import { StateView } from '../../../shared/components/StateView';
import { formatWorkDays, formatWorkHours } from '../../attendance/schemas';
import {
  ADJUSTMENT_TYPE_LABEL,
  downloadPayslipPdfApi,
  exportPayrollCsvApi,
  LINE_TYPE_LABEL,
  PAY_TYPE_LABEL,
  PAYROLL_STATUS_LABEL,
  type AdjustmentType,
  type Payslip,
} from '../api';
import {
  useAddAdjustment,
  useDeleteAdjustment,
  useLockPayrollPeriod,
  useOverrideEmployeeWorkdays,
  usePayPayrollPeriod,
  usePayrollPreview,
  useUnlockPayrollPeriod,
  useUpdateStandardWorkdays,
} from '../hooks';
import { createAdjustmentSchema, type CreateAdjustmentFormValues } from '../schemas';

export function PayrollPeriodDetailPage() {
  const { id } = useParams<{ id: string }>();
  const periodId = Number(id ?? 0);
  const navigate = useNavigate();
  const { user } = useAuth();
  const isOwner = user?.role === 'OWNER';

  const previewQuery = usePayrollPreview(periodId);
  const updateWorkdaysMutation = useUpdateStandardWorkdays();
  const overrideWorkdaysMutation = useOverrideEmployeeWorkdays();
  const addAdjMutation = useAddAdjustment();
  const deleteAdjMutation = useDeleteAdjustment();
  const lockMutation = useLockPayrollPeriod();
  const unlockMutation = useUnlockPayrollPeriod();
  const payMutation = usePayPayrollPeriod();

  const [expandedEmpId, setExpandedEmpId] = useState<number | null>(null);
  const [toast, setToast] = useState<string | null>(null);

  // Dialogs
  const [adjTarget, setAdjTarget] = useState<Payslip | null>(null);
  const [workdaysEditOpen, setWorkdaysEditOpen] = useState(false);
  const [workdaysInput, setWorkdaysInput] = useState('26');
  const [overrideTarget, setOverrideTarget] = useState<Payslip | null>(null);
  const [overrideInput, setOverrideInput] = useState('');
  const [unlockOpen, setUnlockOpen] = useState(false);
  const [unlockReason, setUnlockReason] = useState('');

  const {
    control,
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<CreateAdjustmentFormValues>({
    resolver: zodResolver(createAdjustmentSchema),
    defaultValues: { type: 'BONUS', amount: 0, reason: '' },
  });

  const data = previewQuery.data;
  const period = data?.period;
  const isOpen = period?.status === 'OPEN';

  const handleLock = async () => {
    await lockMutation.mutateAsync(periodId);
    setToast('Đã chốt bảng lương và lưu snapshot thành công.');
  };

  const handleUnlock = async () => {
    if (!unlockReason.trim()) return;
    await unlockMutation.mutateAsync({ periodId, reason: unlockReason.trim() });
    setUnlockOpen(false);
    setUnlockReason('');
    setToast('Đã mở khóa kỳ lương.');
  };

  const handlePay = async () => {
    await payMutation.mutateAsync(periodId);
    setToast('Đã đánh dấu kỳ lương đã thanh toán.');
  };

  const handleSaveWorkdays = async () => {
    const val = Number(workdaysInput);
    if (!val || val <= 0) return;
    await updateWorkdaysMutation.mutateAsync({ periodId, standardWorkdays: val });
    setWorkdaysEditOpen(false);
    setToast('Đã cập nhật công chuẩn của kỳ.');
  };

  const handleSaveOverride = async () => {
    if (!overrideTarget) return;
    const val = overrideInput.trim() === '' ? null : Number(overrideInput);
    await overrideWorkdaysMutation.mutateAsync({
      periodId,
      employeeId: overrideTarget.employeeId,
      standardWorkdaysOverride: val,
    });
    setOverrideTarget(null);
    setToast('Đã cập nhật công chuẩn riêng cho nhân viên.');
  };

  const onSubmitAdj = async (values: CreateAdjustmentFormValues) => {
    if (!adjTarget) return;
    await addAdjMutation.mutateAsync({
      periodId,
      payload: {
        employeeId: adjTarget.employeeId,
        type: values.type,
        amount: values.amount,
        reason: values.reason.trim(),
      },
    });
    setAdjTarget(null);
    setToast('Đã thêm khoản điều chỉnh lương.');
  };

  const handleDeleteAdj = async (adjId: number) => {
    await deleteAdjMutation.mutateAsync(adjId);
    setToast('Đã xóa khoản điều chỉnh.');
  };

  const handleExportCsv = async () => {
    const blob = await exportPayrollCsvApi(periodId);
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `bang-luong-${period?.year}-${period?.month}.csv`;
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleDownloadPdf = async (empId: number, empCode: string) => {
    const blob = await downloadPayslipPdfApi(periodId, empId);
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `phieu-luong-${empCode}-${period?.month}-${period?.year}.pdf`;
    a.click();
    URL.revokeObjectURL(url);
  };

  const actionError =
    lockMutation.error ??
    unlockMutation.error ??
    payMutation.error ??
    updateWorkdaysMutation.error ??
    overrideWorkdaysMutation.error ??
    addAdjMutation.error ??
    deleteAdjMutation.error;

  if (previewQuery.isLoading || previewQuery.isError || !data || !period) {
    return (
      <StateView
        loading={previewQuery.isLoading}
        error={previewQuery.isError ? normalizeApiError(previewQuery.error).detail : null}
        onRetry={() => previewQuery.refetch()}
      />
    );
  }

  return (
    <Stack spacing={3}>
      <Stack
        direction={{ xs: 'column', md: 'row' }}
        spacing={2}
        sx={{ justifyContent: 'space-between', alignItems: { md: 'center' } }}
      >
        <Box>
          <Button size="small" onClick={() => navigate('/payroll')} sx={{ mb: 0.5 }}>
            ← Danh sách kỳ lương
          </Button>
          <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center' }}>
            <Typography variant="h5" sx={{ fontWeight: 700 }}>
              Bảng lương tháng {String(period.month).padStart(2, '0')}/{period.year}
            </Typography>
            <Chip
              size="small"
              color={period.status === 'PAID' ? 'success' : period.status === 'LOCKED' ? 'warning' : 'info'}
              label={PAYROLL_STATUS_LABEL[period.status]}
            />
          </Stack>
          <Typography variant="body2" color="text.secondary">
            Công chuẩn kỳ: <strong>{period.standardWorkdays} ngày</strong> ({period.standardHours}h/ngày)
          </Typography>
        </Box>

        <Stack direction="row" spacing={1} sx={{ flexWrap: 'wrap', gap: 1 }}>
          {isOpen && (
            <Button
              variant="outlined"
              onClick={() => {
                setWorkdaysInput(String(period.standardWorkdays));
                setWorkdaysEditOpen(true);
              }}
            >
              Sửa công chuẩn
            </Button>
          )}
          <Button variant="outlined" onClick={handleExportCsv}>
            Xuất Excel (CSV)
          </Button>
          {isOwner && period.status === 'OPEN' && (
            <Button
              variant="contained"
              color="warning"
              disabled={lockMutation.isPending || data.pendingOvertimeCount > 0}
              onClick={handleLock}
            >
              {lockMutation.isPending ? 'Đang chốt...' : 'Chốt lương'}
            </Button>
          )}
          {isOwner && period.status === 'LOCKED' && (
            <>
              <Button variant="outlined" color="error" onClick={() => setUnlockOpen(true)}>
                Mở khóa
              </Button>
              <Button
                variant="contained"
                color="success"
                disabled={payMutation.isPending}
                onClick={handlePay}
              >
                {payMutation.isPending ? 'Đang xử lý...' : 'Đánh dấu đã trả'}
              </Button>
            </>
          )}
        </Stack>
      </Stack>

      {actionError && <Alert severity="error">{normalizeApiError(actionError).detail}</Alert>}

      {data.pendingOvertimeCount > 0 && isOpen && (
        <Alert
          severity="warning"
          action={
            <Button size="small" color="inherit" onClick={() => navigate('/attendance')}>
              Đi duyệt OT
            </Button>
          }
        >
          Còn <strong>{data.pendingOvertimeCount}</strong> dòng giờ làm thêm chờ quyết định trong
          tháng này. Bạn phải quyết định hết trước khi chốt lương.
        </Alert>
      )}

      {/* Thẻ tổng hợp */}
      <Box
        sx={{
          display: 'grid',
          gridTemplateColumns: { xs: '1fr', sm: 'repeat(3, 1fr)' },
          gap: 2,
        }}
      >
        <Card variant="outlined">
          <CardContent>
            <Typography variant="caption" color="text.secondary">
              Tổng thu nhập (Gross)
            </Typography>
            <Typography variant="h6" sx={{ fontWeight: 700, color: 'success.main' }}>
              {formatMoney(data.totalGross)}
            </Typography>
          </CardContent>
        </Card>
        <Card variant="outlined">
          <CardContent>
            <Typography variant="caption" color="text.secondary">
              Tổng khấu trừ (Phạt &amp; Ứng)
            </Typography>
            <Typography variant="h6" sx={{ fontWeight: 700, color: 'error.main' }}>
              {formatMoney(data.totalDeduction)}
            </Typography>
          </CardContent>
        </Card>
        <Card variant="outlined">
          <CardContent>
            <Typography variant="caption" color="text.secondary">
              Tổng thực nhận (Net)
            </Typography>
            <Typography variant="h5" sx={{ fontWeight: 700, color: 'primary.main' }}>
              {formatMoney(data.totalNet)}
            </Typography>
          </CardContent>
        </Card>
      </Box>

      {/* Bảng lương từng nhân viên */}
      <Paper variant="outlined" sx={{ p: 2 }}>
        {data.payslips.length === 0 ? (
          <StateView
            empty
            emptyMessage="Chưa có nhân viên nào có mức lương hiệu lực trong kỳ này."
          />
        ) : (
          <TableContainer>
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Nhân viên</TableCell>
                  <TableCell>Kiểu lương</TableCell>
                  <TableCell align="right">Công / OT</TableCell>
                  <TableCell align="right">Thu nhập</TableCell>
                  <TableCell align="right">Khấu trừ</TableCell>
                  <TableCell align="right">Thực nhận</TableCell>
                  <TableCell align="right">Thao tác</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {data.payslips.map((slip) => {
                  const expanded = expandedEmpId === slip.employeeId;
                  return (
                    <Fragment key={slip.employeeId}>
                      <TableRow
                        hover
                        sx={{ cursor: 'pointer' }}
                        onClick={() =>
                          setExpandedEmpId(expanded ? null : slip.employeeId)
                        }
                      >
                        <TableCell>
                          <Typography variant="body2" sx={{ fontWeight: 600 }}>
                            {slip.employeeName}
                          </Typography>
                          <Typography variant="caption" color="text.secondary">
                            {slip.employeeCode}
                            {slip.standardWorkdaysOverride
                              ? ` · Công chuẩn riêng: ${slip.standardWorkdaysOverride}`
                              : ''}
                          </Typography>
                        </TableCell>
                        <TableCell>
                          {PAY_TYPE_LABEL[slip.payType]} ({formatMoney(slip.rateAmount)})
                        </TableCell>
                        <TableCell align="right">
                          {formatWorkDays(slip.regularMinutes)} công
                          {slip.paidOvertimeMinutes > 0
                            ? ` + ${formatWorkHours(slip.paidOvertimeMinutes)} OT`
                            : ''}
                        </TableCell>
                        <TableCell align="right">{formatMoney(slip.grossAmount)}</TableCell>
                        <TableCell align="right" sx={{ color: 'error.main' }}>
                          {slip.deductionAmount > 0 ? `-${formatMoney(slip.deductionAmount)}` : '—'}
                        </TableCell>
                        <TableCell align="right" sx={{ fontWeight: 700, color: 'primary.main' }}>
                          {formatMoney(slip.netAmount)}
                        </TableCell>
                        <TableCell align="right">
                          <Stack direction="row" spacing={0.5} sx={{ justifyContent: 'flex-end' }}>
                            {isOpen && (
                              <>
                                <Button
                                  size="small"
                                  onClick={(e) => {
                                    e.stopPropagation();
                                    reset({ type: 'BONUS', amount: 0, reason: '' });
                                    setAdjTarget(slip);
                                  }}
                                >
                                  + Điều chỉnh
                                </Button>
                                {slip.payType === 'MONTHLY' && (
                                  <Button
                                    size="small"
                                    onClick={(e) => {
                                      e.stopPropagation();
                                      setOverrideInput(
                                        slip.standardWorkdaysOverride != null
                                          ? String(slip.standardWorkdaysOverride)
                                          : '',
                                      );
                                      setOverrideTarget(slip);
                                    }}
                                  >
                                    Công chuẩn
                                  </Button>
                                )}
                              </>
                            )}
                            <Button
                              size="small"
                              variant="outlined"
                              onClick={(e) => {
                                e.stopPropagation();
                                handleDownloadPdf(slip.employeeId, slip.employeeCode);
                              }}
                            >
                              PDF
                            </Button>
                          </Stack>
                        </TableCell>
                      </TableRow>
                      <TableRow>
                        <TableCell colSpan={7} sx={{ py: 0, borderBottom: expanded ? undefined : 0 }}>
                          <Collapse in={expanded} timeout="auto" unmountOnExit>
                            <Box sx={{ py: 1.5, px: 2, bgcolor: 'action.hover', borderRadius: 1, my: 1 }}>
                              <Typography variant="subtitle2" sx={{ fontWeight: 700, mb: 1 }}>
                                Chi tiết các dòng lương — {slip.employeeName}
                              </Typography>
                              <Table size="small">
                                <TableHead>
                                  <TableRow>
                                    <TableCell>Loại dòng</TableCell>
                                    <TableCell>Diễn giải</TableCell>
                                    <TableCell align="right">SL</TableCell>
                                    <TableCell align="right">Đơn giá</TableCell>
                                    <TableCell align="right">Thành tiền</TableCell>
                                    {isOpen && <TableCell align="right" />}
                                  </TableRow>
                                </TableHead>
                                <TableBody>
                                  {slip.lines.map((line, idx) => (
                                    <TableRow key={`${line.lineType}-${idx}`}>
                                      <TableCell>{LINE_TYPE_LABEL[line.lineType]}</TableCell>
                                      <TableCell>{line.description}</TableCell>
                                      <TableCell align="right">{line.quantity ?? '—'}</TableCell>
                                      <TableCell align="right">
                                        {line.unitAmount != null ? formatMoney(line.unitAmount) : '—'}
                                      </TableCell>
                                      <TableCell
                                        align="right"
                                        sx={{
                                          fontWeight: 600,
                                          color: line.amount < 0 ? 'error.main' : 'text.primary',
                                        }}
                                      >
                                        {formatMoney(line.amount)}
                                      </TableCell>
                                      {isOpen && (
                                        <TableCell align="right">
                                          {line.refType === 'PAYROLL_ADJUSTMENT' && line.refId && (
                                            <Button
                                              size="small"
                                              color="error"
                                              onClick={() => handleDeleteAdj(line.refId as number)}
                                            >
                                              Xóa
                                            </Button>
                                          )}
                                        </TableCell>
                                      )}
                                    </TableRow>
                                  ))}
                                </TableBody>
                              </Table>
                            </Box>
                          </Collapse>
                        </TableCell>
                      </TableRow>
                    </Fragment>
                  );
                })}
              </TableBody>
            </Table>
          </TableContainer>
        )}
      </Paper>

      {/* Dialog thêm thưởng/phạt/ứng */}
      <Dialog open={!!adjTarget} onClose={() => setAdjTarget(null)} fullWidth maxWidth="xs">
        <form onSubmit={handleSubmit(onSubmitAdj)} noValidate>
          <DialogTitle>Thêm điều chỉnh — {adjTarget?.employeeName}</DialogTitle>
          <DialogContent>
            <Stack spacing={2} sx={{ mt: 1 }}>
              <Controller
                name="type"
                control={control}
                render={({ field }) => (
                  <TextField {...field} select label="Loại điều chỉnh" fullWidth>
                    {(Object.keys(ADJUSTMENT_TYPE_LABEL) as AdjustmentType[]).map((k) => (
                      <MenuItem key={k} value={k}>
                        {ADJUSTMENT_TYPE_LABEL[k]}
                      </MenuItem>
                    ))}
                  </TextField>
                )}
              />
              <TextField
                label="Số tiền (đồng)"
                type="number"
                {...register('amount', { valueAsNumber: true })}
                error={!!errors.amount}
                helperText={errors.amount?.message}
                fullWidth
              />
              <TextField
                label="Lý do *"
                multiline
                minRows={2}
                {...register('reason')}
                error={!!errors.reason}
                helperText={errors.reason?.message}
                fullWidth
              />
            </Stack>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setAdjTarget(null)}>Hủy</Button>
            <Button type="submit" variant="contained" disabled={addAdjMutation.isPending}>
              Lưu
            </Button>
          </DialogActions>
        </form>
      </Dialog>

      {/* Dialog sửa công chuẩn kỳ */}
      <Dialog open={workdaysEditOpen} onClose={() => setWorkdaysEditOpen(false)} fullWidth maxWidth="xs">
        <DialogTitle>Sửa công chuẩn kỳ lương</DialogTitle>
        <DialogContent>
          <TextField
            autoFocus
            margin="dense"
            label="Số công chuẩn (ngày)"
            type="number"
            slotProps={{ htmlInput: { step: '0.5' } }}
            value={workdaysInput}
            onChange={(e) => setWorkdaysInput(e.target.value)}
            fullWidth
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setWorkdaysEditOpen(false)}>Hủy</Button>
          <Button variant="contained" onClick={handleSaveWorkdays}>
            Cập nhật
          </Button>
        </DialogActions>
      </Dialog>

      {/* Dialog ghi đè công chuẩn riêng từng nhân viên */}
      <Dialog open={!!overrideTarget} onClose={() => setOverrideTarget(null)} fullWidth maxWidth="xs">
        <DialogTitle>Công chuẩn riêng — {overrideTarget?.employeeName}</DialogTitle>
        <DialogContent>
          <TextField
            autoFocus
            margin="dense"
            label="Số công chuẩn riêng (để trống = dùng chung của kỳ)"
            type="number"
            slotProps={{ htmlInput: { step: '0.5' } }}
            value={overrideInput}
            onChange={(e) => setOverrideInput(e.target.value)}
            fullWidth
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setOverrideTarget(null)}>Hủy</Button>
          <Button variant="contained" onClick={handleSaveOverride}>
            Lưu
          </Button>
        </DialogActions>
      </Dialog>

      {/* Dialog mở khóa kỳ lương */}
      <Dialog open={unlockOpen} onClose={() => setUnlockOpen(false)} fullWidth maxWidth="xs">
        <DialogTitle>Mở khóa kỳ lương</DialogTitle>
        <DialogContent>
          <TextField
            autoFocus
            margin="dense"
            label="Lý do mở khóa *"
            multiline
            minRows={2}
            value={unlockReason}
            onChange={(e) => setUnlockReason(e.target.value)}
            fullWidth
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setUnlockOpen(false)}>Hủy</Button>
          <Button
            color="error"
            variant="contained"
            disabled={!unlockReason.trim() || unlockMutation.isPending}
            onClick={handleUnlock}
          >
            Xác nhận mở khóa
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
