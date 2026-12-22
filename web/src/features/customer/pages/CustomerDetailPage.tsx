import { useState } from 'react';
import { Link as RouterLink, useParams } from 'react-router-dom';
import {
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  Divider,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material';
import { formatDate, formatMoney } from '../../../lib/format';
import { StateView } from '../../../shared/components/StateView';
import { CustomerFormDialog } from '../components/CustomerFormDialog';
import { useCustomer, useUpdateCustomer } from '../hooks';
import { type CustomerFormValues } from '../schemas';
import { useCustomerTickets } from '../../ticket/hooks';
import { TICKET_STATUS_LABEL } from '../../ticket/api';

export function CustomerDetailPage() {
  const { id } = useParams();
  const customerId = Number(id);
  const [editOpen, setEditOpen] = useState(false);

  const customerQuery = useCustomer(customerId);
  const ticketsQuery = useCustomerTickets(customerId);
  const updateMutation = useUpdateCustomer(customerId);

  if (customerQuery.isLoading) return <StateView loading />;
  if (customerQuery.isError) {
    return (
      <StateView error={customerQuery.error.message} onRetry={() => customerQuery.refetch()} />
    );
  }
  const customer = customerQuery.data;
  if (!customer) return <StateView empty emptyMessage="Không tìm thấy khách hàng." />;

  const handleUpdate = async (values: CustomerFormValues) => {
    await updateMutation.mutateAsync({
      name: values.name,
      phone: values.phone || null,
      address: values.address || null,
      note: values.note || null,
      status: values.status,
    });
  };

  return (
    <Stack spacing={3} sx={{ maxWidth: 960 }}>
      <Stack
        direction="row"
        spacing={2}
        sx={{ justifyContent: 'space-between', alignItems: 'center' }}
      >
        <Box>
          <Button component={RouterLink} to="/customers" size="small" sx={{ mb: 0.5 }}>
            ← Danh sách khách hàng
          </Button>
          <Typography variant="h5">{customer.name}</Typography>
        </Box>
        <Button variant="outlined" onClick={() => setEditOpen(true)}>
          Sửa thông tin
        </Button>
      </Stack>

      <Card variant="outlined">
        <CardContent>
          <Stack spacing={1} divider={<Divider flexItem />}>
            <Typography variant="body2">Số điện thoại: {customer.phone ?? '—'}</Typography>
            <Typography variant="body2">Địa chỉ: {customer.address ?? '—'}</Typography>
            <Typography variant="body2">Ghi chú: {customer.note ?? '—'}</Typography>
            <Typography variant="body2">
              Tổng số phiếu: <strong>{customer.ticketCount}</strong> · Đã thu:{' '}
              <strong>{formatMoney(customer.totalPaid)}</strong> · Công nợ:{' '}
              <strong>{formatMoney(customer.totalDebt)}</strong>
            </Typography>
          </Stack>
        </CardContent>
      </Card>

      <Card variant="outlined">
        <CardContent>
          <Typography variant="subtitle1" sx={{ fontWeight: 600 }} gutterBottom>
            Lịch sử phiếu sửa chữa
          </Typography>
          {ticketsQuery.isLoading && <StateView loading />}
          {ticketsQuery.isSuccess && ticketsQuery.data.items.length === 0 && (
            <StateView empty emptyMessage="Khách hàng chưa có phiếu sửa chữa nào." />
          )}
          {ticketsQuery.isSuccess && ticketsQuery.data.items.length > 0 && (
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Mã phiếu</TableCell>
                    <TableCell>Thiết bị</TableCell>
                    <TableCell>Trạng thái</TableCell>
                    <TableCell align="right">Tổng tiền</TableCell>
                    <TableCell align="right">Còn nợ</TableCell>
                    <TableCell>Ngày tạo</TableCell>
                    <TableCell align="right">Xem</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {ticketsQuery.data.items.map((t) => (
                    <TableRow key={t.id} hover>
                      <TableCell>{t.code}</TableCell>
                      <TableCell>
                        {t.deviceType} {t.deviceBrand ? `(${t.deviceBrand})` : ''}
                      </TableCell>
                      <TableCell>
                        <Chip size="small" label={TICKET_STATUS_LABEL[t.status]} variant="outlined" />
                      </TableCell>
                      <TableCell align="right">{formatMoney(t.totalAmount)}</TableCell>
                      <TableCell align="right">{formatMoney(t.debtAmount)}</TableCell>
                      <TableCell>{formatDate(t.createdAt)}</TableCell>
                      <TableCell align="right">
                        <Button size="small" component={RouterLink} to={`/tickets/${t.id}`}>
                          Chi tiết
                        </Button>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          )}
        </CardContent>
      </Card>

      <CustomerFormDialog
        open={editOpen}
        onClose={() => setEditOpen(false)}
        initialData={customer}
        onSubmitValues={handleUpdate}
      />
    </Stack>
  );
}
