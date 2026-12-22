import { zodResolver } from '@hookform/resolvers/zod';
import {
  Alert,
  Box,
  Button,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Paper,
  Snackbar,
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
import dayjs from 'dayjs';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { useNavigate } from 'react-router-dom';
import { normalizeApiError } from '../../../api/errors';
import { useAuth } from '../../../app/auth/AuthContext';
import { formatDate } from '../../../lib/format';
import { StateView } from '../../../shared/components/StateView';
import { PAYROLL_STATUS_LABEL, type PayrollPeriodStatus } from '../api';
import { useCreatePayrollPeriod, usePayrollPeriods } from '../hooks';
import { createPeriodSchema, type CreatePeriodFormValues } from '../schemas';

const STATUS_COLOR: Record<PayrollPeriodStatus, 'info' | 'warning' | 'success'> = {
  OPEN: 'info',
  LOCKED: 'warning',
  PAID: 'success',
};

export function PayrollPeriodsPage() {
  const { user } = useAuth();
  const isOwner = user?.role === 'OWNER';
  const navigate = useNavigate();

  const [page, setPage] = useState(0);
  const [size, setSize] = useState(20);
  const [createOpen, setCreateOpen] = useState(false);
  const [toast, setToast] = useState<string | null>(null);

  const periodsQuery = usePayrollPeriods(page, size);
  const createMutation = useCreatePayrollPeriod();

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<CreatePeriodFormValues>({
    resolver: zodResolver(createPeriodSchema),
    defaultValues: {
      year: dayjs().year(),
      month: dayjs().month() + 1,
      standardWorkdays: 26,
    },
  });

  const openCreate = () => {
    createMutation.reset();
    reset({ year: dayjs().year(), month: dayjs().month() + 1, standardWorkdays: 26 });
    setCreateOpen(true);
  };

  const onCreate = async (values: CreatePeriodFormValues) => {
    const created = await createMutation.mutateAsync(values);
    setCreateOpen(false);
    setToast(`Đã mở kỳ lương tháng ${created.month}/${created.year}.`);
    navigate(`/payroll/${created.id}`);
  };

  const items = periodsQuery.data?.items ?? [];

  return (
    <Stack spacing={3}>
      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={2}
        sx={{ justifyContent: 'space-between', alignItems: { sm: 'center' } }}
      >
        <Box>
          <Typography variant="h5" sx={{ fontWeight: 700 }}>
            Bảng lương theo kỳ
          </Typography>
          <Typography variant="body2" color="text.secondary">
            Quản lý kỳ lương tháng, thiết lập công chuẩn (26/27…), xem tính tạm, chốt và thanh toán.
          </Typography>
        </Box>
        {isOwner && (
          <Button variant="contained" onClick={openCreate}>
            + Mở kỳ lương mới
          </Button>
        )}
      </Stack>

      <Paper variant="outlined" sx={{ p: 2 }}>
        {periodsQuery.isLoading || periodsQuery.isError || items.length === 0 ? (
          <StateView
            loading={periodsQuery.isLoading}
            error={periodsQuery.isError ? normalizeApiError(periodsQuery.error).detail : null}
            onRetry={() => periodsQuery.refetch()}
            empty={!periodsQuery.isLoading && !periodsQuery.isError && items.length === 0}
            emptyMessage="Chưa có kỳ lương nào. Chủ cửa hàng có thể bấm 'Mở kỳ lương mới' để bắt đầu."
          />
        ) : (
          <>
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Kỳ lương</TableCell>
                    <TableCell align="right">Công chuẩn</TableCell>
                    <TableCell>Trạng thái</TableCell>
                    <TableCell>Ngày chốt</TableCell>
                    <TableCell>Ngày trả</TableCell>
                    <TableCell align="right">Thao tác</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {items.map((p) => (
                    <TableRow
                      key={p.id}
                      hover
                      sx={{ cursor: 'pointer' }}
                      onClick={() => navigate(`/payroll/${p.id}`)}
                    >
                      <TableCell sx={{ fontWeight: 700 }}>
                        Tháng {String(p.month).padStart(2, '0')}/{p.year}
                      </TableCell>
                      <TableCell align="right">{p.standardWorkdays} công</TableCell>
                      <TableCell>
                        <Chip
                          size="small"
                          color={STATUS_COLOR[p.status]}
                          label={PAYROLL_STATUS_LABEL[p.status]}
                        />
                      </TableCell>
                      <TableCell>{formatDate(p.lockedAt)}</TableCell>
                      <TableCell>{formatDate(p.paidAt)}</TableCell>
                      <TableCell align="right">
                        <Button size="small" onClick={() => navigate(`/payroll/${p.id}`)}>
                          Xem bảng lương
                        </Button>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
            <TablePagination
              component="div"
              count={periodsQuery.data?.totalItems ?? 0}
              page={page}
              onPageChange={(_, p) => setPage(p)}
              rowsPerPage={size}
              onRowsPerPageChange={(e) => {
                setSize(Number(e.target.value));
                setPage(0);
              }}
              rowsPerPageOptions={[10, 20]}
              labelRowsPerPage="Số dòng:"
            />
          </>
        )}
      </Paper>

      <Dialog open={createOpen} onClose={() => setCreateOpen(false)} fullWidth maxWidth="xs">
        <form onSubmit={handleSubmit(onCreate)} noValidate>
          <DialogTitle>Mở kỳ lương mới</DialogTitle>
          <DialogContent>
            <Stack spacing={2} sx={{ mt: 1 }}>
              {createMutation.isError && (
                <Alert severity="error">{normalizeApiError(createMutation.error).detail}</Alert>
              )}
              <Stack direction="row" spacing={2}>
                <TextField
                  label="Tháng"
                  type="number"
                  {...register('month', { valueAsNumber: true })}
                  error={!!errors.month}
                  helperText={errors.month?.message}
                  fullWidth
                />
                <TextField
                  label="Năm"
                  type="number"
                  {...register('year', { valueAsNumber: true })}
                  error={!!errors.year}
                  helperText={errors.year?.message}
                  fullWidth
                />
              </Stack>
              <TextField
                label="Công chuẩn của kỳ (ngày)"
                type="number"
                slotProps={{ htmlInput: { step: '0.5' } }}
                {...register('standardWorkdays', { valueAsNumber: true })}
                error={!!errors.standardWorkdays}
                helperText={errors.standardWorkdays?.message || 'Thường là 26 hoặc 27 tùy tháng'}
                fullWidth
              />
            </Stack>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setCreateOpen(false)}>Hủy</Button>
            <Button type="submit" variant="contained" disabled={createMutation.isPending}>
              {createMutation.isPending ? 'Đang tạo...' : 'Mở kỳ lương'}
            </Button>
          </DialogActions>
        </form>
      </Dialog>

      <Snackbar open={!!toast} autoHideDuration={4000} onClose={() => setToast(null)}>
        <Alert severity="success" onClose={() => setToast(null)}>
          {toast}
        </Alert>
      </Snackbar>
    </Stack>
  );
}
