import { useState } from 'react';
import { Link as RouterLink, useParams } from 'react-router-dom';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Divider,
  MenuItem,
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
import { useAuth } from '../../../app/auth/AuthContext';
import { ApiError } from '../../../api/errors';
import { formatDate, formatMoney } from '../../../lib/format';
import { StateView } from '../../../shared/components/StateView';
import { useEmployees } from '../../employee/hooks';
import {
  downloadTicketReceiptPdfApi,
  TICKET_STATUS_LABEL,
  type PaymentMethod,
  type TicketItemType,
  type TicketStatus,
} from '../api';
import {
  useAddTicketPayment,
  useAssignTicket,
  useCancelTicketPayment,
  useReplaceTicketItems,
  useTicket,
  useTransitionTicket,
} from '../hooks';

interface EditableItemRow {
  rowKey: string;
  itemType: TicketItemType;
  name: string;
  quantity: number;
  unitPrice: number;
}

let nextRowSeq = 1;
function createRow(itemType: TicketItemType, name = '', quantity = 1, unitPrice = 0): EditableItemRow {
  return { rowKey: `row-${nextRowSeq++}`, itemType, name, quantity, unitPrice };
}

export function TicketDetailPage() {
  const { id } = useParams();
  const ticketId = Number(id);
  const { user } = useAuth();
  const isManagerOrOwner = user?.role === 'OWNER' || user?.role === 'MANAGER';

  const ticketQuery = useTicket(ticketId);
  const employeesQuery = useEmployees({ page: 0, size: 100, status: 'ACTIVE' });

  const assignMutation = useAssignTicket(ticketId);
  const transitionMutation = useTransitionTicket(ticketId);
  const itemsMutation = useReplaceTicketItems(ticketId);
  const paymentMutation = useAddTicketPayment(ticketId);
  const cancelPaymentMutation = useCancelTicketPayment(ticketId);

  const [feedback, setFeedback] = useState<{ type: 'success' | 'error'; text: string } | null>(null);

  // Dialog gán thợ
  const [assignOpen, setAssignOpen] = useState(false);
  const [leadTechId, setLeadTechId] = useState<number>(0);

  // Dialog chuyển trạng thái
  const [transitionTarget, setTransitionTarget] = useState<TicketStatus | null>(null);
  const [transitionNote, setTransitionNote] = useState('');

  // Dialog sửa dòng chi tiết
  const [itemsOpen, setItemsOpen] = useState(false);
  const [draftItems, setDraftItems] = useState<EditableItemRow[]>([]);
  const [draftDiscount, setDraftDiscount] = useState<number>(0);
  const [draftVatRate, setDraftVatRate] = useState<number>(0);

  // Dialog thu tiền
  const [payOpen, setPayOpen] = useState(false);
  const [payAmount, setPayAmount] = useState<number>(0);
  const [payMethod, setPayMethod] = useState<PaymentMethod>('CASH');
  const [payNote, setPayNote] = useState('');

  // Dialog hủy khoản thu
  const [cancelPayId, setCancelPayId] = useState<number | null>(null);
  const [cancelReason, setCancelReason] = useState('');

  if (ticketQuery.isLoading) return <StateView loading />;
  if (ticketQuery.isError) {
    return <StateView error={ticketQuery.error.message} onRetry={() => ticketQuery.refetch()} />;
  }
  const ticket = ticketQuery.data;
  if (!ticket) return <StateView empty emptyMessage="Không tìm thấy phiếu sửa chữa." />;

  const isFinancialEditable = ticket.status !== 'CLOSED' && ticket.status !== 'CANCELLED';

  const showError = (err: unknown, fallback: string) => {
    setFeedback({ type: 'error', text: err instanceof ApiError ? err.detail : fallback });
  };

  const openItemsModal = () => {
    const initialRows: EditableItemRow[] = ticket.items
      .filter((i) => isManagerOrOwner || i.itemType === 'PART')
      .map((i) => createRow(i.itemType, i.name, Number(i.quantity), i.unitPrice));
    if (initialRows.length === 0) {
      initialRows.push(createRow(isManagerOrOwner ? 'LABOR' : 'PART'));
    }
    setDraftItems(initialRows);
    setDraftDiscount(ticket.discount);
    setDraftVatRate(Number(ticket.vatRate ?? 0));
    setItemsOpen(true);
  };

  const handleAssignSubmit = async () => {
    if (!leadTechId) return;
    setFeedback(null);
    try {
      await assignMutation.mutateAsync([
        { employeeId: leadTechId, role: 'LEAD', commissionShare: 100 },
      ]);
      setAssignOpen(false);
      setFeedback({ type: 'success', text: 'Đã gán thợ thành công.' });
    } catch (err) {
      showError(err, 'Không thể gán thợ.');
    }
  };

  const handleTransitionSubmit = async () => {
    if (!transitionTarget) return;
    setFeedback(null);
    try {
      await transitionMutation.mutateAsync({ to: transitionTarget, note: transitionNote });
      setTransitionTarget(null);
      setTransitionNote('');
      setFeedback({ type: 'success', text: 'Đã cập nhật trạng thái phiếu.' });
    } catch (err) {
      showError(err, 'Không thể chuyển trạng thái phiếu.');
    }
  };

  const handleItemsSubmit = async () => {
    setFeedback(null);
    const cleaned = draftItems.filter((r) => r.name.trim().length > 0);
    try {
      await itemsMutation.mutateAsync({
        items: cleaned.map((r) => ({
          itemType: isManagerOrOwner ? r.itemType : 'PART',
          name: r.name.trim(),
          quantity: Number(r.quantity) || 1,
          unitPrice: Math.max(0, Math.round(Number(r.unitPrice) || 0)),
        })),
        discount: isManagerOrOwner ? Math.max(0, Math.round(draftDiscount)) : undefined,
        vatRate: isManagerOrOwner ? Math.min(100, Math.max(0, Number(draftVatRate) || 0)) : undefined,
      });
      setItemsOpen(false);
      setFeedback({ type: 'success', text: 'Đã lưu dòng chi tiết.' });
    } catch (err) {
      showError(err, 'Không thể lưu dòng chi tiết.');
    }
  };

  const handlePaymentSubmit = async () => {
    setFeedback(null);
    try {
      await paymentMutation.mutateAsync({
        amount: Math.round(payAmount),
        method: payMethod,
        note: payNote || null,
      });
      setPayOpen(false);
      setPayNote('');
      setFeedback({ type: 'success', text: 'Đã ghi nhận thu tiền.' });
    } catch (err) {
      showError(err, 'Không thể thu tiền.');
    }
  };

  const handleCancelPaymentSubmit = async () => {
    if (!cancelPayId) return;
    setFeedback(null);
    try {
      await cancelPaymentMutation.mutateAsync({ paymentId: cancelPayId, reason: cancelReason });
      setCancelPayId(null);
      setCancelReason('');
      setFeedback({ type: 'success', text: 'Đã hủy khoản thu.' });
    } catch (err) {
      showError(err, 'Không thể hủy khoản thu.');
    }
  };

  const handleDownloadPdf = async () => {
    setFeedback(null);
    try {
      const blob = await downloadTicketReceiptPdfApi(ticket.id);
      const url = URL.createObjectURL(blob);
      const opened = window.open(url, '_blank', 'noopener,noreferrer');
      if (!opened) {
        const link = document.createElement('a');
        link.href = url;
        link.download = `bien-nhan-${ticket.code}.pdf`;
        document.body.appendChild(link);
        link.click();
        link.remove();
      }
      setTimeout(() => URL.revokeObjectURL(url), 60_000);
    } catch (err) {
      showError(err, 'Không thể tải biên nhận PDF.');
    }
  };

  return (
    <Stack spacing={3} sx={{ maxWidth: 1040 }}>
      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={2}
        sx={{ justifyContent: 'space-between', alignItems: { xs: 'stretch', sm: 'center' } }}
      >
        <Box>
          <Button component={RouterLink} to="/tickets" size="small" sx={{ mb: 0.5 }}>
            ← Danh sách phiếu
          </Button>
          <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center' }}>
            <Typography variant="h5">{ticket.code}</Typography>
            <Chip label={TICKET_STATUS_LABEL[ticket.status]} color="primary" size="small" />
          </Stack>
        </Box>
        <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap' }}>
          {ticket.allowedNextStatuses.map((nextSt) => (
            <Button
              key={nextSt}
              size="small"
              variant={nextSt === 'CANCELLED' ? 'outlined' : 'contained'}
              color={nextSt === 'CANCELLED' ? 'error' : 'primary'}
              onClick={() => {
                setTransitionTarget(nextSt);
                setTransitionNote('');
              }}
            >
              Chuyển: {TICKET_STATUS_LABEL[nextSt]}
            </Button>
          ))}
          {isManagerOrOwner && (
            <Button size="small" variant="outlined" onClick={handleDownloadPdf}>
              In biên nhận PDF
            </Button>
          )}
        </Stack>
      </Stack>

      {feedback && (
        <Alert severity={feedback.type} onClose={() => setFeedback(null)}>
          {feedback.text}
        </Alert>
      )}

      <Card variant="outlined">
        <CardContent>
          <Typography variant="subtitle1" sx={{ fontWeight: 600 }} gutterBottom>
            Thông tin phiếu & khách hàng
          </Typography>
          <Stack spacing={1} divider={<Divider flexItem />}>
            <Typography variant="body2">
              Khách hàng: <strong>{ticket.customerName}</strong>
              {ticket.customerPhone ? ` · SĐT: ${ticket.customerPhone}` : ''}
            </Typography>
            <Typography variant="body2">
              Địa chỉ làm việc: {ticket.serviceAddress ?? '—'}
            </Typography>
            <Typography variant="body2">
              Thiết bị: <strong>{ticket.deviceType}</strong>
              {ticket.deviceBrand ? ` · ${ticket.deviceBrand}` : ''}
              {ticket.deviceModel ? ` (${ticket.deviceModel})` : ''}
            </Typography>
            <Typography variant="body2">Mô tả lỗi: {ticket.problemDescription}</Typography>
            <Typography variant="body2">
              Ngày tạo: {formatDate(ticket.createdAt)} · Bảo hành đến:{' '}
              {formatDate(ticket.warrantyUntil)}
            </Typography>
          </Stack>
        </CardContent>
      </Card>

      <Card variant="outlined">
        <CardContent>
          <Stack
            direction="row"
            sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 1.5 }}
          >
            <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
              Thợ phụ trách
            </Typography>
            {isManagerOrOwner && isFinancialEditable && (
              <Button
                size="small"
                variant="outlined"
                onClick={() => {
                  const firstEmp =
                    ticket.assignments[0]?.employeeId ?? employeesQuery.data?.items[0]?.id ?? 0;
                  setLeadTechId(firstEmp);
                  setAssignOpen(true);
                }}
              >
                Gán / Đổi thợ
              </Button>
            )}
          </Stack>
          {ticket.assignments.length === 0 ? (
            <Typography variant="body2" color="text.secondary">
              Chưa gán thợ cho phiếu này.
            </Typography>
          ) : (
            <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap' }}>
              {ticket.assignments.map((a) => (
                <Chip
                  key={a.id}
                  label={`${a.employeeName} (${a.role === 'LEAD' ? 'Thợ chính' : 'Thợ phụ'} · ${a.commissionShare}%)`}
                  variant="outlined"
                />
              ))}
            </Stack>
          )}
        </CardContent>
      </Card>

      <Card variant="outlined">
        <CardContent>
          <Stack
            direction="row"
            sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 1.5 }}
          >
            <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
              Chi tiết sửa chữa
            </Typography>
            {isFinancialEditable && (
              <Button size="small" variant="outlined" onClick={openItemsModal}>
                Cập nhật nội dung
              </Button>
            )}
          </Stack>
          {ticket.items.length === 0 ? (
            <Typography variant="body2" color="text.secondary">
              Chưa có nội dung sửa chữa nào.
            </Typography>
          ) : (
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>STT</TableCell>
                    <TableCell>Nội dung</TableCell>
                    <TableCell align="right">SL</TableCell>
                    <TableCell align="right">Đơn giá</TableCell>
                    <TableCell align="right">Thành tiền</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {ticket.items.map((item, idx) => (
                    <TableRow key={item.id}>
                      <TableCell>{idx + 1}</TableCell>
                      <TableCell>{item.name}</TableCell>
                      <TableCell align="right">{item.quantity}</TableCell>
                      <TableCell align="right">{formatMoney(item.unitPrice)}</TableCell>
                      <TableCell align="right" sx={{ fontWeight: 500 }}>
                        {formatMoney(item.amount)}
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          )}
          <Divider sx={{ my: 2 }} />
          <Stack spacing={0.5} sx={{ alignItems: 'flex-end' }}>
            <Typography variant="body2">
              Tạm tính: {formatMoney(ticket.laborTotal + ticket.partsTotal)}
            </Typography>
            <Typography variant="body2">Giảm giá: {formatMoney(ticket.discount)}</Typography>
            <Typography variant="body2">
              VAT ({ticket.vatRate ?? 0}%): {formatMoney(ticket.vatAmount ?? 0)}
            </Typography>
            <Typography variant="subtitle1" sx={{ fontWeight: 700 }}>
              Tổng cộng: {formatMoney(ticket.totalAmount)}
            </Typography>
            <Typography variant="body2">
              Đã thu: {formatMoney(ticket.paidAmount)} · Còn nợ:{' '}
              <strong>{formatMoney(ticket.debtAmount)}</strong>
            </Typography>
          </Stack>
        </CardContent>
      </Card>

      {isManagerOrOwner && (
        <Card variant="outlined">
          <CardContent>
            <Stack
              direction="row"
              sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 1.5 }}
            >
              <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
                Lịch sử thu tiền
              </Typography>
              {isFinancialEditable && ticket.debtAmount > 0 && (
                <Button
                  size="small"
                  variant="contained"
                  onClick={() => {
                    setPayAmount(ticket.debtAmount);
                    setPayMethod('CASH');
                    setPayNote('');
                    setPayOpen(true);
                  }}
                >
                  Thu tiền
                </Button>
              )}
            </Stack>
            {ticket.payments.length === 0 ? (
              <Typography variant="body2" color="text.secondary">
                Chưa có khoản thu nào.
              </Typography>
            ) : (
              <TableContainer>
                <Table size="small">
                  <TableHead>
                    <TableRow>
                      <TableCell>Ngày thu</TableCell>
                      <TableCell>Hình thức</TableCell>
                      <TableCell align="right">Số tiền</TableCell>
                      <TableCell>Ghi chú</TableCell>
                      <TableCell>Trạng thái</TableCell>
                      <TableCell align="right">Thao tác</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {ticket.payments.map((p) => (
                      <TableRow key={p.id}>
                        <TableCell>{formatDate(p.paidAt)}</TableCell>
                        <TableCell>
                          {p.method === 'CASH' ? 'Tiền mặt' : 'Chuyển khoản'}
                        </TableCell>
                        <TableCell align="right">{formatMoney(p.amount)}</TableCell>
                        <TableCell>{p.note ?? '—'}</TableCell>
                        <TableCell>
                          {p.cancelledAt ? (
                            <Chip
                              size="small"
                              color="error"
                              variant="outlined"
                              label={`Đã hủy: ${p.cancelReason ?? ''}`}
                            />
                          ) : (
                            <Chip size="small" color="success" variant="outlined" label="Hợp lệ" />
                          )}
                        </TableCell>
                        <TableCell align="right">
                          {!p.cancelledAt && isFinancialEditable && (
                            <Button
                              size="small"
                              color="error"
                              onClick={() => {
                                setCancelPayId(p.id);
                                setCancelReason('');
                              }}
                            >
                              Hủy
                            </Button>
                          )}
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </TableContainer>
            )}
          </CardContent>
        </Card>
      )}

      <Card variant="outlined">
        <CardContent>
          <Typography variant="subtitle1" sx={{ fontWeight: 600 }} gutterBottom>
            Lịch sử trạng thái
          </Typography>
          <Stack spacing={1}>
            {ticket.history.map((h) => (
              <Typography key={h.id} variant="body2">
                <strong>{formatDate(h.changedAt)}</strong>:{' '}
                {h.fromStatus ? `${TICKET_STATUS_LABEL[h.fromStatus]} → ` : ''}
                <strong>{TICKET_STATUS_LABEL[h.toStatus]}</strong>
                {h.note ? ` — ${h.note}` : ''}
              </Typography>
            ))}
          </Stack>
        </CardContent>
      </Card>

      {/* Dialog gán thợ */}
      <Dialog open={assignOpen} onClose={() => setAssignOpen(false)} fullWidth maxWidth="xs">
        <DialogTitle>Gán thợ chính cho phiếu</DialogTitle>
        <DialogContent>
          <TextField
            select
            label="Chọn thợ chính"
            fullWidth
            value={leadTechId}
            onChange={(e) => setLeadTechId(Number(e.target.value))}
            sx={{ mt: 1 }}
          >
            <MenuItem value={0} disabled>
              -- Chọn nhân viên --
            </MenuItem>
            {(employeesQuery.data?.items ?? []).map((e) => (
              <MenuItem key={e.id} value={e.id}>
                {e.fullName} ({e.code})
              </MenuItem>
            ))}
          </TextField>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setAssignOpen(false)}>Hủy</Button>
          <Button variant="contained" onClick={handleAssignSubmit}>
            Lưu phân công
          </Button>
        </DialogActions>
      </Dialog>

      {/* Dialog chuyển trạng thái */}
      <Dialog
        open={Boolean(transitionTarget)}
        onClose={() => setTransitionTarget(null)}
        fullWidth
        maxWidth="xs"
      >
        <DialogTitle>
          Chuyển trạng thái sang{' '}
          {transitionTarget ? TICKET_STATUS_LABEL[transitionTarget] : ''}
        </DialogTitle>
        <DialogContent>
          <TextField
            label={
              ticket.status === 'CLOSED'
                ? 'Lý do mở lại phiếu (bắt buộc)'
                : 'Ghi chú (tùy chọn)'
            }
            fullWidth
            multiline
            minRows={2}
            value={transitionNote}
            onChange={(e) => setTransitionNote(e.target.value)}
            sx={{ mt: 1 }}
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setTransitionTarget(null)}>Hủy</Button>
          <Button variant="contained" onClick={handleTransitionSubmit}>
            Xác nhận
          </Button>
        </DialogActions>
      </Dialog>

      {/* Dialog sửa dòng chi tiết */}
      <Dialog open={itemsOpen} onClose={() => setItemsOpen(false)} fullWidth maxWidth="md">
        <DialogTitle>Cập nhật nội dung sửa chữa</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            <Box>
              <Button
                size="small"
                variant="outlined"
                onClick={() =>
                  setDraftItems((prev) => [
                    ...prev,
                    createRow(isManagerOrOwner ? 'LABOR' : 'PART'),
                  ])
                }
              >
                + Thêm nội dung
              </Button>
            </Box>
            {draftItems.map((row) => (
              <Stack key={row.rowKey} direction={{ xs: 'column', sm: 'row' }} spacing={1}>
                <TextField
                  size="small"
                  label="Nội dung"
                  value={row.name}
                  onChange={(e) => {
                    const val = e.target.value;
                    setDraftItems((prev) =>
                      prev.map((r) => (r.rowKey === row.rowKey ? { ...r, name: val } : r)),
                    );
                  }}
                  sx={{ flexGrow: 1 }}
                />
                <TextField
                  size="small"
                  type="number"
                  label="SL"
                  value={row.quantity}
                  onChange={(e) => {
                    const val = Number(e.target.value);
                    setDraftItems((prev) =>
                      prev.map((r) => (r.rowKey === row.rowKey ? { ...r, quantity: val } : r)),
                    );
                  }}
                  sx={{ width: 90 }}
                />
                <TextField
                  size="small"
                  type="number"
                  label="Đơn giá (đ)"
                  value={row.unitPrice}
                  onChange={(e) => {
                    const val = Number(e.target.value);
                    setDraftItems((prev) =>
                      prev.map((r) => (r.rowKey === row.rowKey ? { ...r, unitPrice: val } : r)),
                    );
                  }}
                  sx={{ width: 140 }}
                />
                <Button
                  size="small"
                  color="error"
                  onClick={() =>
                    setDraftItems((prev) => prev.filter((r) => r.rowKey !== row.rowKey))
                  }
                >
                  Xóa
                </Button>
              </Stack>
            ))}
            {isManagerOrOwner && (
              <Stack
                direction={{ xs: 'column', sm: 'row' }}
                spacing={2}
                sx={{ justifyContent: 'space-between', alignItems: { sm: 'center' }, pt: 1 }}
              >
                <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1.5}>
                  <TextField
                    size="small"
                    type="number"
                    label="Giảm giá (đồng)"
                    value={draftDiscount}
                    onChange={(e) => setDraftDiscount(Number(e.target.value))}
                    sx={{ width: 180 }}
                  />
                  <TextField
                    size="small"
                    type="number"
                    label="VAT (%)"
                    value={draftVatRate}
                    onChange={(e) => setDraftVatRate(Number(e.target.value))}
                    sx={{ width: 120 }}
                  />
                </Stack>
                <Typography variant="body2" color="text.secondary">
                  Tổng dự kiến:{' '}
                  <strong>
                    {(() => {
                      const sub = draftItems.reduce(
                        (sum, r) =>
                          sum + Math.round((Number(r.quantity) || 0) * (Number(r.unitPrice) || 0)),
                        0,
                      );
                      const taxable = Math.max(0, sub - (Number(draftDiscount) || 0));
                      const vat = Math.round(taxable * ((Number(draftVatRate) || 0) / 100));
                      return formatMoney(taxable + vat);
                    })()}
                  </strong>
                </Typography>
              </Stack>
            )}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setItemsOpen(false)}>Hủy</Button>
          <Button variant="contained" onClick={handleItemsSubmit}>
            Lưu
          </Button>
        </DialogActions>
      </Dialog>

      {/* Dialog thu tiền */}
      <Dialog open={payOpen} onClose={() => setPayOpen(false)} fullWidth maxWidth="xs">
        <DialogTitle>Thu tiền phiếu {ticket.code}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            <TextField
              type="number"
              label="Số tiền thu (đồng)"
              fullWidth
              value={payAmount}
              onChange={(e) => setPayAmount(Number(e.target.value))}
            />
            <TextField
              select
              label="Phương thức"
              fullWidth
              value={payMethod}
              onChange={(e) => setPayMethod(e.target.value as PaymentMethod)}
            >
              <MenuItem value="CASH">Tiền mặt</MenuItem>
              <MenuItem value="TRANSFER">Chuyển khoản</MenuItem>
            </TextField>
            <TextField
              label="Ghi chú"
              fullWidth
              value={payNote}
              onChange={(e) => setPayNote(e.target.value)}
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setPayOpen(false)}>Hủy</Button>
          <Button variant="contained" onClick={handlePaymentSubmit}>
            Ghi nhận thu tiền
          </Button>
        </DialogActions>
      </Dialog>

      {/* Dialog hủy khoản thu */}
      <Dialog open={Boolean(cancelPayId)} onClose={() => setCancelPayId(null)} fullWidth maxWidth="xs">
        <DialogTitle>Hủy khoản thu</DialogTitle>
        <DialogContent>
          <TextField
            label="Lý do hủy (bắt buộc)"
            fullWidth
            multiline
            minRows={2}
            value={cancelReason}
            onChange={(e) => setCancelReason(e.target.value)}
            sx={{ mt: 1 }}
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setCancelPayId(null)}>Đóng</Button>
          <Button color="error" variant="contained" onClick={handleCancelPaymentSubmit}>
            Xác nhận hủy
          </Button>
        </DialogActions>
      </Dialog>
    </Stack>
  );
}
