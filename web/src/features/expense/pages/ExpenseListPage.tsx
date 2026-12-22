import {
  Alert,
  Box,
  Button,
  Chip,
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
  Typography,
} from '@mui/material';
import { useState } from 'react';
import { normalizeApiError } from '../../../api/errors';
import { useAuth } from '../../../app/auth/AuthContext';
import { formatDate, formatMoney } from '../../../lib/format';
import { StateView } from '../../../shared/components/StateView';
import { useEmployees } from '../../employee/hooks';
import {
  EXPENSE_SOURCE_LABEL,
  EXPENSE_STATUS_LABEL,
  type ExpenseStatus,
} from '../api';
import { ExpenseDetailDialog } from '../components/ExpenseDetailDialog';
import { ExpenseFormDialog } from '../components/ExpenseFormDialog';
import { useExpenseList } from '../hooks';

const STATUS_COLOR: Record<ExpenseStatus, 'warning' | 'success' | 'error' | 'default'> = {
  SUBMITTED: 'warning',
  APPROVED: 'success',
  REJECTED: 'error',
  CANCELLED: 'default',
};

export function ExpenseListPage() {
  const { user } = useAuth();
  const isManager = user?.role === 'OWNER' || user?.role === 'MANAGER';

  const [tab, setTab] = useState(0); // Manager: 0 = Chờ duyệt, 1 = Tất cả
  const [statusFilter, setStatusFilter] = useState<ExpenseStatus | ''>('');
  const [employeeFilter, setEmployeeFilter] = useState<number | ''>('');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(20);

  const [formMode, setFormMode] = useState<'self' | 'manager' | null>(null);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [toast, setToast] = useState<string | null>(null);

  const employeesQuery = useEmployees({ page: 0, size: 100, status: 'ACTIVE' }, isManager);
  const employees = employeesQuery.data?.items ?? [];

  const effectiveStatus: ExpenseStatus | '' =
    isManager && tab === 0 ? 'SUBMITTED' : statusFilter;

  const listQuery = useExpenseList({
    status: effectiveStatus,
    employeeId: isManager ? employeeFilter : '',
    from: fromDate || undefined,
    to: toDate || undefined,
    page,
    size,
  });

  const items = listQuery.data?.items ?? [];

  return (
    <Stack spacing={3}>
      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={2}
        sx={{ justifyContent: 'space-between', alignItems: { sm: 'center' } }}
      >
        <Box>
          <Typography variant="h5" sx={{ fontWeight: 700 }}>
            {isManager ? 'Quản lý hoàn ứng chi tiêu' : 'Hoàn ứng chi tiêu của tôi'}
          </Typography>
          <Typography variant="body2" color="text.secondary">
            {isManager
              ? 'Duyệt hóa đơn nhân viên gửi lên hoặc tạo hộ + duyệt ngay cho nhân viên không dùng app.'
              : 'Chụp hóa đơn mua vật tư/chi phí để gửi duyệt và cộng vào bảng lương.'}
          </Typography>
        </Box>
        <Stack direction="row" spacing={1}>
          {isManager ? (
            <Button variant="contained" onClick={() => setFormMode('manager')}>
              + Tạo hộ &amp; duyệt
            </Button>
          ) : (
            <Button variant="contained" onClick={() => setFormMode('self')}>
              + Gửi hoàn ứng
            </Button>
          )}
        </Stack>
      </Stack>

      <Paper variant="outlined">
        {isManager && (
          <Tabs
            value={tab}
            onChange={(_, v: number) => {
              setTab(v);
              setPage(0);
            }}
            sx={{ borderBottom: 1, borderColor: 'divider', px: 1 }}
          >
            <Tab label="Hàng đợi chờ duyệt" />
            <Tab label="Tất cả đề nghị" />
          </Tabs>
        )}

        <Box sx={{ p: 2 }}>
          <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ mb: 2 }}>
            {(!isManager || tab === 1) && (
              <TextField
                size="small"
                select
                label="Trạng thái"
                value={statusFilter}
                onChange={(e) => {
                  setStatusFilter(e.target.value as ExpenseStatus | '');
                  setPage(0);
                }}
                sx={{ minWidth: 160 }}
              >
                <MenuItem value="">Tất cả</MenuItem>
                <MenuItem value="SUBMITTED">Chờ duyệt</MenuItem>
                <MenuItem value="APPROVED">Đã duyệt</MenuItem>
                <MenuItem value="REJECTED">Từ chối</MenuItem>
                <MenuItem value="CANCELLED">Đã hủy</MenuItem>
              </TextField>
            )}
            {isManager && (
              <TextField
                size="small"
                select
                label="Nhân viên"
                value={employeeFilter}
                onChange={(e) => {
                  setEmployeeFilter(e.target.value === '' ? '' : Number(e.target.value));
                  setPage(0);
                }}
                sx={{ minWidth: 200 }}
              >
                <MenuItem value="">Tất cả nhân viên</MenuItem>
                {employees.map((emp) => (
                  <MenuItem key={emp.id} value={emp.id}>
                    {emp.code} — {emp.fullName}
                  </MenuItem>
                ))}
              </TextField>
            )}
            <TextField
              size="small"
              type="date"
              label="Chi từ ngày"
              value={fromDate}
              onChange={(e) => {
                setFromDate(e.target.value);
                setPage(0);
              }}
              slotProps={{ inputLabel: { shrink: true } }}
            />
            <TextField
              size="small"
              type="date"
              label="Đến ngày"
              value={toDate}
              onChange={(e) => {
                setToDate(e.target.value);
                setPage(0);
              }}
              slotProps={{ inputLabel: { shrink: true } }}
            />
          </Stack>

          {listQuery.isLoading || listQuery.isError || items.length === 0 ? (
            <StateView
              loading={listQuery.isLoading}
              error={listQuery.isError ? normalizeApiError(listQuery.error).detail : null}
              onRetry={() => listQuery.refetch()}
              empty={!listQuery.isLoading && !listQuery.isError && items.length === 0}
              emptyMessage={
                isManager && tab === 0
                  ? 'Không có đề nghị hoàn ứng nào đang chờ duyệt.'
                  : 'Chưa có đề nghị hoàn ứng nào.'
              }
            />
          ) : (
            <>
              <TableContainer>
                <Table size="small">
                  <TableHead>
                    <TableRow>
                      <TableCell>Mã</TableCell>
                      {isManager && <TableCell>Nhân viên</TableCell>}
                      <TableCell>Nội dung chi</TableCell>
                      <TableCell>Ngày chi</TableCell>
                      <TableCell align="right">Số tiền</TableCell>
                      <TableCell align="center">Ảnh</TableCell>
                      <TableCell>Nguồn</TableCell>
                      <TableCell>Trạng thái</TableCell>
                      <TableCell align="right">Thao tác</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {items.map((row) => (
                      <TableRow
                        key={row.id}
                        hover
                        sx={{ cursor: 'pointer' }}
                        onClick={() => setSelectedId(row.id)}
                      >
                        <TableCell sx={{ fontWeight: 600 }}>{row.code}</TableCell>
                        {isManager && <TableCell>{row.employeeName}</TableCell>}
                        <TableCell sx={{ maxWidth: 260 }}>
                          <Typography variant="body2" noWrap>
                            {row.description}
                          </Typography>
                        </TableCell>
                        <TableCell>{formatDate(row.spentOn)}</TableCell>
                        <TableCell align="right" sx={{ fontWeight: 600 }}>
                          {formatMoney(row.amount)}
                        </TableCell>
                        <TableCell align="center">
                          <Chip size="small" variant="outlined" label={`${row.attachmentCount}`} />
                        </TableCell>
                        <TableCell>{EXPENSE_SOURCE_LABEL[row.source]}</TableCell>
                        <TableCell>
                          <Chip
                            size="small"
                            color={STATUS_COLOR[row.status]}
                            label={EXPENSE_STATUS_LABEL[row.status]}
                          />
                        </TableCell>
                        <TableCell align="right">
                          <Button
                            size="small"
                            onClick={(e) => {
                              e.stopPropagation();
                              setSelectedId(row.id);
                            }}
                          >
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
                count={listQuery.data?.totalItems ?? 0}
                page={page}
                onPageChange={(_, p) => setPage(p)}
                rowsPerPage={size}
                onRowsPerPageChange={(e) => {
                  setSize(Number(e.target.value));
                  setPage(0);
                }}
                rowsPerPageOptions={[10, 20, 50]}
                labelRowsPerPage="Số dòng:"
              />
            </>
          )}
        </Box>
      </Paper>

      {formMode && (
        <ExpenseFormDialog
          open
          mode={formMode}
          employees={employees}
          onClose={() => setFormMode(null)}
          onSuccess={() =>
            setToast(
              formMode === 'manager'
                ? 'Đã tạo hoàn ứng hộ nhân viên.'
                : 'Đã gửi đề nghị hoàn ứng, chờ quản lý duyệt.',
            )
          }
        />
      )}

      <ExpenseDetailDialog
        claimId={selectedId}
        canDecide={isManager}
        onClose={() => setSelectedId(null)}
        onActionSuccess={(msg) => setToast(msg)}
      />

      <Snackbar open={!!toast} autoHideDuration={4000} onClose={() => setToast(null)}>
        <Alert severity="success" onClose={() => setToast(null)}>
          {toast}
        </Alert>
      </Snackbar>
    </Stack>
  );
}
