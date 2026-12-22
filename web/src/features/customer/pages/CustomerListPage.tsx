import { useState } from 'react';
import { Link as RouterLink, useSearchParams } from 'react-router-dom';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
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
import { formatMoney } from '../../../lib/format';
import { StateView } from '../../../shared/components/StateView';
import { CustomerFormDialog } from '../components/CustomerFormDialog';
import { useCreateCustomer, useCustomers } from '../hooks';
import { type CustomerFormValues } from '../schemas';

export function CustomerListPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [createOpen, setCreateOpen] = useState(false);
  const [dupWarning, setDupWarning] = useState<string | null>(null);

  const page = Math.max(0, Number(searchParams.get('page') ?? '0') || 0);
  const size = Math.min(100, Math.max(1, Number(searchParams.get('size') ?? '20') || 20));
  const q = searchParams.get('q') ?? '';
  const [searchInput, setSearchInput] = useState(q);

  const customersQuery = useCustomers({ page, size, q });
  const createMutation = useCreateCustomer();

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

  const handleCreate = async (values: CustomerFormValues) => {
    const res = await createMutation.mutateAsync({
      name: values.name,
      phone: values.phone || null,
      address: values.address || null,
      note: values.note || null,
    });
    setDupWarning(res.duplicatePhoneWarning ? res.warningMessage : null);
  };

  return (
    <Stack spacing={2.5}>
      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={2}
        sx={{ justifyContent: 'space-between', alignItems: { xs: 'stretch', sm: 'center' } }}
      >
        <Box>
          <Typography variant="h5">Khách hàng</Typography>
          <Typography variant="body2" color="text.secondary">
            Danh bạ khách hàng, lịch sử sửa chữa và theo dõi công nợ.
          </Typography>
        </Box>
        <Button variant="contained" onClick={() => setCreateOpen(true)}>
          Thêm khách hàng
        </Button>
      </Stack>

      {dupWarning && (
        <Alert severity="warning" onClose={() => setDupWarning(null)}>
          {dupWarning}
        </Alert>
      )}

      <Card variant="outlined">
        <CardContent>
          <Box component="form" onSubmit={handleSearch}>
            <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1.5}>
              <TextField
                size="small"
                label="Tìm theo tên hoặc số điện thoại"
                value={searchInput}
                onChange={(e) => setSearchInput(e.target.value)}
                sx={{ flexGrow: 1 }}
              />
              <Button type="submit" variant="outlined">
                Tìm kiếm
              </Button>
            </Stack>
          </Box>
        </CardContent>
      </Card>

      <Card variant="outlined">
        {customersQuery.isLoading && <StateView loading />}
        {customersQuery.isError && (
          <Box sx={{ p: 2 }}>
            <StateView
              error={customersQuery.error.message}
              onRetry={() => customersQuery.refetch()}
            />
          </Box>
        )}
        {customersQuery.isSuccess && customersQuery.data.items.length === 0 && (
          <StateView empty emptyMessage="Chưa có khách hàng nào khớp điều kiện tìm kiếm." />
        )}
        {customersQuery.isSuccess && customersQuery.data.items.length > 0 && (
          <>
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Tên khách hàng</TableCell>
                    <TableCell>Số điện thoại</TableCell>
                    <TableCell>Địa chỉ</TableCell>
                    <TableCell align="right">Số phiếu</TableCell>
                    <TableCell align="right">Đã thu</TableCell>
                    <TableCell align="right">Công nợ</TableCell>
                    <TableCell align="right">Chi tiết</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {customersQuery.data.items.map((c) => (
                    <TableRow key={c.id} hover>
                      <TableCell sx={{ fontWeight: 500 }}>{c.name}</TableCell>
                      <TableCell>{c.phone ?? '—'}</TableCell>
                      <TableCell>{c.address ?? '—'}</TableCell>
                      <TableCell align="right">{c.ticketCount}</TableCell>
                      <TableCell align="right">{formatMoney(c.totalPaid)}</TableCell>
                      <TableCell align="right">
                        {c.totalDebt > 0 ? (
                          <Chip
                            size="small"
                            color="warning"
                            variant="outlined"
                            label={formatMoney(c.totalDebt)}
                          />
                        ) : (
                          '0 ₫'
                        )}
                      </TableCell>
                      <TableCell align="right">
                        <Button size="small" component={RouterLink} to={`/customers/${c.id}`}>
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
              count={customersQuery.data.totalItems ?? 0}
              page={customersQuery.data.page}
              rowsPerPage={customersQuery.data.size}
              rowsPerPageOptions={[10, 20, 50, 100]}
              onPageChange={(_, nextPage) => updateParams({ page: nextPage })}
              onRowsPerPageChange={(e) =>
                updateParams({ size: Number(e.target.value), page: 0 })
              }
            />
          </>
        )}
      </Card>

      <CustomerFormDialog
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        onSubmitValues={handleCreate}
      />
    </Stack>
  );
}
