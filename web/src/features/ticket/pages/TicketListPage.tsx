import { useState } from 'react';
import { Link as RouterLink, useNavigate, useSearchParams } from 'react-router-dom';
import {
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  MenuItem,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TablePagination,
  TableRow,
  TextField,
  Typography,
} from '@mui/material';
import { useAuth } from '../../../app/auth/AuthContext';
import { formatDate, formatMoney } from '../../../lib/format';
import { StateView } from '../../../shared/components/StateView';
import { TICKET_STATUS_LABEL, type TicketStatus } from '../api';
import { CreateTicketDialog } from '../components/CreateTicketDialog';
import { useCreateTicket, useTickets } from '../hooks';
import { type CreateTicketFormValues } from '../schemas';

const STATUS_COLOR: Record<TicketStatus, 'default' | 'info' | 'warning' | 'success' | 'error'> = {
  NEW: 'default',
  ASSIGNED: 'info',
  IN_PROGRESS: 'warning',
  COMPLETED: 'success',
  CLOSED: 'default',
  CANCELLED: 'error',
};

export function TicketListPage() {
  const { user } = useAuth();
  const isManagerOrOwner = user?.role === 'OWNER' || user?.role === 'MANAGER';
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const [createOpen, setCreateOpen] = useState(false);

  const page = Math.max(0, Number(searchParams.get('page') ?? '0') || 0);
  const size = Math.min(100, Math.max(1, Number(searchParams.get('size') ?? '20') || 20));
  const status = (searchParams.get('status') ?? '') as TicketStatus | '';
  const hasDebtParam = searchParams.get('hasDebt') ?? '';
  const hasDebt = hasDebtParam === 'true' ? true : hasDebtParam === 'false' ? false : '';
  const from = searchParams.get('from') ?? '';
  const to = searchParams.get('to') ?? '';
  const q = searchParams.get('q') ?? '';
  const [searchInput, setSearchInput] = useState(q);

  const ticketsQuery = useTickets({ page, size, status, hasDebt, from, to, q });
  const createMutation = useCreateTicket();

  const updateParams = (updates: Record<string, string | number | null>) => {
    const next = new URLSearchParams(searchParams);
    Object.entries(updates).forEach(([key, val]) => {
      if (val === null || val === '') next.delete(key);
      else next.set(key, String(val));
    });
    setSearchParams(next, { replace: true });
  };

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    updateParams({ q: searchInput.trim(), page: 0 });
  };

  const handleCreate = async (values: CreateTicketFormValues) => {
    const created = await createMutation.mutateAsync({
      customerId: values.customerId,
      deviceType: values.deviceType,
      deviceBrand: values.deviceBrand || null,
      deviceModel: values.deviceModel || null,
      problemDescription: values.problemDescription,
      serviceAddress: values.serviceAddress || null,
      warrantyUntil: values.warrantyUntil || null,
    });
    navigate(`/tickets/${created.id}`);
  };

  return (
    <Stack spacing={2.5}>
      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={2}
        sx={{ justifyContent: 'space-between', alignItems: { xs: 'stretch', sm: 'center' } }}
      >
        <Box>
          <Typography variant="h5">
            {isManagerOrOwner ? 'Phiếu sửa chữa' : 'Phiếu của tôi'}
          </Typography>
          <Typography variant="body2" color="text.secondary">
            {isManagerOrOwner
              ? 'Theo dõi tiếp nhận, phân công thợ, thu tiền và công nợ.'
              : 'Danh sách các phiếu sửa chữa được gán cho bạn.'}
          </Typography>
        </Box>
        {isManagerOrOwner && (
          <Button variant="contained" onClick={() => setCreateOpen(true)}>
            Tạo phiếu mới
          </Button>
        )}
      </Stack>

      <Card variant="outlined">
        <CardContent>
          <Box component="form" onSubmit={handleSearch}>
            <Stack direction={{ xs: 'column', md: 'row' }} spacing={1.5} useFlexGap sx={{ flexWrap: 'wrap' }}>
              <TextField
                size="small"
                label="Tìm mã phiếu, khách, SĐT, thiết bị"
                value={searchInput}
                onChange={(e) => setSearchInput(e.target.value)}
                sx={{ flexGrow: 1, minWidth: 220 }}
              />
              <TextField
                select
                size="small"
                label="Trạng thái"
                value={status}
                onChange={(e) => updateParams({ status: e.target.value, page: 0 })}
                sx={{ minWidth: 150 }}
              >
                <MenuItem value="">Tất cả</MenuItem>
                {(Object.keys(TICKET_STATUS_LABEL) as TicketStatus[]).map((st) => (
                  <MenuItem key={st} value={st}>
                    {TICKET_STATUS_LABEL[st]}
                  </MenuItem>
                ))}
              </TextField>
              <TextField
                select
                size="small"
                label="Công nợ"
                value={hasDebtParam}
                onChange={(e) => updateParams({ hasDebt: e.target.value, page: 0 })}
                sx={{ minWidth: 140 }}
              >
                <MenuItem value="">Tất cả</MenuItem>
                <MenuItem value="true">Còn nợ</MenuItem>
                <MenuItem value="false">Không nợ</MenuItem>
              </TextField>
              <TextField
                size="small"
                type="date"
                label="Từ ngày"
                value={from}
                slotProps={{ inputLabel: { shrink: true } }}
                onChange={(e) => updateParams({ from: e.target.value, page: 0 })}
              />
              <TextField
                size="small"
                type="date"
                label="Đến ngày"
                value={to}
                slotProps={{ inputLabel: { shrink: true } }}
                onChange={(e) => updateParams({ to: e.target.value, page: 0 })}
              />
              <Button type="submit" variant="outlined">
                Lọc
              </Button>
            </Stack>
          </Box>
        </CardContent>
      </Card>

      <Card variant="outlined">
        {ticketsQuery.isLoading && <StateView loading />}
        {ticketsQuery.isError && (
          <Box sx={{ p: 2 }}>
            <StateView error={ticketsQuery.error.message} onRetry={() => ticketsQuery.refetch()} />
          </Box>
        )}
        {ticketsQuery.isSuccess && ticketsQuery.data.items.length === 0 && (
          <StateView empty emptyMessage="Chưa có phiếu sửa chữa nào khớp bộ lọc." />
        )}
        {ticketsQuery.isSuccess && ticketsQuery.data.items.length > 0 && (
          <>
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Mã phiếu</TableCell>
                    <TableCell>Khách hàng</TableCell>
                    <TableCell>Thiết bị</TableCell>
                    <TableCell>Trạng thái</TableCell>
                    <TableCell align="right">Tổng tiền</TableCell>
                    <TableCell align="right">Đã thu</TableCell>
                    <TableCell align="right">Còn nợ</TableCell>
                    <TableCell>Ngày tạo</TableCell>
                    <TableCell align="right">Chi tiết</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {ticketsQuery.data.items.map((t) => (
                    <TableRow key={t.id} hover>
                      <TableCell sx={{ fontWeight: 600 }}>{t.code}</TableCell>
                      <TableCell>
                        {t.customerName}
                        {t.customerPhone ? ` (${t.customerPhone})` : ''}
                      </TableCell>
                      <TableCell>
                        {t.deviceType}
                        {t.deviceBrand ? ` - ${t.deviceBrand}` : ''}
                      </TableCell>
                      <TableCell>
                        <Chip
                          size="small"
                          label={TICKET_STATUS_LABEL[t.status]}
                          color={STATUS_COLOR[t.status]}
                          variant="outlined"
                        />
                      </TableCell>
                      <TableCell align="right">{formatMoney(t.totalAmount)}</TableCell>
                      <TableCell align="right">{formatMoney(t.paidAmount)}</TableCell>
                      <TableCell align="right">{formatMoney(t.debtAmount)}</TableCell>
                      <TableCell>{formatDate(t.createdAt)}</TableCell>
                      <TableCell align="right">
                        <Button size="small" component={RouterLink} to={`/tickets/${t.id}`}>
                          Xem
                        </Button>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
            <TablePagination
              component="div"
              count={ticketsQuery.data.totalItems ?? 0}
              page={ticketsQuery.data.page}
              rowsPerPage={ticketsQuery.data.size}
              rowsPerPageOptions={[10, 20, 50, 100]}
              onPageChange={(_, nextPage) => updateParams({ page: nextPage })}
              onRowsPerPageChange={(e) => updateParams({ size: Number(e.target.value), page: 0 })}
            />
          </>
        )}
      </Card>

      {isManagerOrOwner && (
        <CreateTicketDialog
          open={createOpen}
          onClose={() => setCreateOpen(false)}
          onSubmitValues={handleCreate}
        />
      )}
    </Stack>
  );
}
