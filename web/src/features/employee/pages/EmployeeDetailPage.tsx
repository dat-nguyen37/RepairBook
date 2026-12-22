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
import { type PayType } from '../api';
import { AccountDialog } from '../components/AccountDialog';
import { EmployeeFormDialog } from '../components/EmployeeFormDialog';
import { PayRateDialog } from '../components/PayRateDialog';
import {
  useAddPayRate,
  useCreateEmployeeAccount,
  useEmployee,
  useEmployeeAccount,
  usePayRates,
  useResetEmployeePassword,
  useUpdateEmployee,
  useUpdateEmployeeAccount,
} from '../hooks';
import { type EmployeeFormValues, type PayRateFormValues } from '../schemas';
import { type CreateUserFormValues } from '../../auth/schemas';

const PAY_TYPE_LABEL: Record<PayType, string> = {
  MONTHLY: 'Theo tháng',
  DAILY: 'Theo ngày',
  HOURLY: 'Theo giờ',
};

export function EmployeeDetailPage() {
  const { id: idParam } = useParams();
  const { user } = useAuth();
  const isOwner = user?.role === 'OWNER';
  const isManagerOrOwner = user?.role === 'OWNER' || user?.role === 'MANAGER';
  const employeeId = idParam === 'me' ? (user?.employeeId ?? 0) : Number(idParam);

  const [editOpen, setEditOpen] = useState(false);
  const [payRateOpen, setPayRateOpen] = useState(false);
  const [accountOpen, setAccountOpen] = useState(false);
  const [resetOpen, setResetOpen] = useState(false);
  const [newPassword, setNewPassword] = useState('');
  const [actionMessage, setActionMessage] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const employeeQuery = useEmployee(employeeId);
  const payRatesQuery = usePayRates(employeeId, isOwner);
  const accountQuery = useEmployeeAccount(employeeId, isManagerOrOwner);

  const updateEmployeeMutation = useUpdateEmployee(employeeId);
  const addPayRateMutation = useAddPayRate(employeeId);
  const createAccountMutation = useCreateEmployeeAccount(employeeId);
  const updateAccountMutation = useUpdateEmployeeAccount(employeeId);
  const resetPasswordMutation = useResetEmployeePassword();

  if (idParam === 'me' && !user?.employeeId) {
    return (
      <Alert severity="info">
        Tài khoản hiện tại chưa được gắn với hồ sơ nhân viên nào.
      </Alert>
    );
  }

  if (employeeQuery.isLoading) {
    return <StateView loading />;
  }

  if (employeeQuery.isError) {
    return (
      <StateView
        error={employeeQuery.error.message}
        onRetry={() => employeeQuery.refetch()}
      />
    );
  }

  const emp = employeeQuery.data;
  if (!emp) {
    return <StateView empty emptyMessage="Không tìm thấy hồ sơ nhân viên." />;
  }

  const handleUpdateEmployee = async (values: EmployeeFormValues) => {
    await updateEmployeeMutation.mutateAsync({
      fullName: values.fullName,
      phone: values.phone || null,
      position: values.position || null,
      employmentType: values.employmentType,
      status: values.status,
      hiredOn: values.hiredOn || null,
      leftOn: values.leftOn || null,
      note: values.note || null,
    });
  };

  const handleAddPayRate = async (values: PayRateFormValues) => {
    await addPayRateMutation.mutateAsync({
      payType: values.payType,
      amount: values.amount,
      effectiveFrom: values.effectiveFrom,
      effectiveTo: values.effectiveTo || null,
    });
  };

  const handleCreateAccount = async (values: CreateUserFormValues) => {
    await createAccountMutation.mutateAsync(values);
  };

  const handleToggleAccountLock = async () => {
    if (!accountQuery.data) return;
    setActionError(null);
    setActionMessage(null);
    const nextStatus = accountQuery.data.status === 'ACTIVE' ? 'LOCKED' : 'ACTIVE';
    try {
      await updateAccountMutation.mutateAsync({
        userId: accountQuery.data.id,
        payload: { status: nextStatus },
      });
      setActionMessage(
        nextStatus === 'LOCKED' ? 'Đã khóa tài khoản nhân viên.' : 'Đã mở khóa tài khoản nhân viên.',
      );
    } catch (err) {
      setActionError(err instanceof ApiError ? err.detail : 'Không thể cập nhật trạng thái tài khoản.');
    }
  };

  const handleResetPassword = async () => {
    if (!accountQuery.data || newPassword.length < 8) {
      setActionError('Mật khẩu mới phải có tối thiểu 8 ký tự.');
      return;
    }
    setActionError(null);
    setActionMessage(null);
    try {
      await resetPasswordMutation.mutateAsync({
        userId: accountQuery.data.id,
        newPassword,
      });
      setResetOpen(false);
      setNewPassword('');
      setActionMessage('Đã đặt lại mật khẩu thành công.');
    } catch (err) {
      setActionError(err instanceof ApiError ? err.detail : 'Không thể đặt lại mật khẩu.');
    }
  };

  return (
    <Stack spacing={3} sx={{ maxWidth: 960 }}>
      <Stack
        direction="row"
        spacing={2}
        sx={{ justifyContent: 'space-between', alignItems: 'center' }}
      >
        <Box>
          {isManagerOrOwner && (
            <Button component={RouterLink} to="/employees" size="small" sx={{ mb: 0.5 }}>
              ← Danh sách nhân viên
            </Button>
          )}
          <Typography variant="h5">
            {emp.fullName} ({emp.code})
          </Typography>
        </Box>
        {isOwner && (
          <Button variant="outlined" onClick={() => setEditOpen(true)}>
            Sửa hồ sơ
          </Button>
        )}
      </Stack>

      {actionMessage && <Alert severity="success">{actionMessage}</Alert>}
      {actionError && <Alert severity="error">{actionError}</Alert>}

      <Card variant="outlined">
        <CardContent>
          <Typography variant="subtitle1" sx={{ fontWeight: 600 }} gutterBottom>
            Thông tin hồ sơ
          </Typography>
          <Stack spacing={1} divider={<Divider flexItem />}>
            <Typography variant="body2">Số điện thoại: {emp.phone ?? '—'}</Typography>
            <Typography variant="body2">Chức danh: {emp.position ?? '—'}</Typography>
            <Typography variant="body2">
              Loại hợp đồng: {emp.employmentType === 'OFFICIAL' ? 'Chính thức' : 'Thời vụ'}
            </Typography>
            <Typography variant="body2">
              Trạng thái: {emp.status === 'ACTIVE' ? 'Đang làm việc' : 'Đã nghỉ việc'}
            </Typography>
            <Typography variant="body2">Ngày vào làm: {formatDate(emp.hiredOn)}</Typography>
            {emp.leftOn && (
              <Typography variant="body2">Ngày nghỉ việc: {formatDate(emp.leftOn)}</Typography>
            )}
            <Typography variant="body2">Ghi chú: {emp.note ?? '—'}</Typography>
          </Stack>
        </CardContent>
      </Card>

      {isOwner && (
        <Card variant="outlined">
          <CardContent>
            <Stack
              direction="row"
              sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 2 }}
            >
              <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
                Lịch sử mức lương
              </Typography>
              <Button size="small" variant="contained" onClick={() => setPayRateOpen(true)}>
                Thêm mức lương
              </Button>
            </Stack>
            {payRatesQuery.isLoading && <StateView loading />}
            {payRatesQuery.isError && (
              <StateView
                error={payRatesQuery.error.message}
                onRetry={() => payRatesQuery.refetch()}
              />
            )}
            {payRatesQuery.isSuccess && payRatesQuery.data.length === 0 && (
              <StateView empty emptyMessage="Nhân viên chưa có mức lương nào." />
            )}
            {payRatesQuery.isSuccess && payRatesQuery.data.length > 0 && (
              <TableContainer>
                <Table size="small">
                  <TableHead>
                    <TableRow>
                      <TableCell>Kiểu trả lương</TableCell>
                      <TableCell>Mức lương</TableCell>
                      <TableCell>Hiệu lực từ</TableCell>
                      <TableCell>Đến ngày</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {payRatesQuery.data.map((rate) => (
                      <TableRow key={rate.id}>
                        <TableCell>{PAY_TYPE_LABEL[rate.payType]}</TableCell>
                        <TableCell sx={{ fontWeight: 600 }}>{formatMoney(rate.amount)}</TableCell>
                        <TableCell>{formatDate(rate.effectiveFrom)}</TableCell>
                        <TableCell>
                          {rate.effectiveTo ? (
                            formatDate(rate.effectiveTo)
                          ) : (
                            <Chip size="small" label="Đang áp dụng" color="success" variant="outlined" />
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

      {isManagerOrOwner && (
        <Card variant="outlined">
          <CardContent>
            <Stack
              direction="row"
              sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 1.5 }}
            >
              <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
                Tài khoản đăng nhập
              </Typography>
              {isOwner && !accountQuery.data && !accountQuery.isLoading && (
                <Button size="small" variant="outlined" onClick={() => setAccountOpen(true)}>
                  Tạo tài khoản
                </Button>
              )}
            </Stack>
            {accountQuery.isLoading && <StateView loading />}
            {accountQuery.isSuccess && !accountQuery.data && (
              <Typography variant="body2" color="text.secondary">
                Nhân viên này chưa có tài khoản đăng nhập (quản lý có thể nhập hộ công/hoàn ứng).
              </Typography>
            )}
            {accountQuery.isSuccess && accountQuery.data && (
              <Stack spacing={1.5}>
                <Stack direction="row" spacing={1.5} useFlexGap sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
                  <Typography variant="body2">
                    Tên đăng nhập: <strong>{accountQuery.data.username}</strong>
                  </Typography>
                  <Chip size="small" label={accountQuery.data.role} variant="outlined" />
                  <Chip
                    size="small"
                    label={accountQuery.data.status === 'ACTIVE' ? 'Đang hoạt động' : 'Đã khóa'}
                    color={accountQuery.data.status === 'ACTIVE' ? 'success' : 'error'}
                  />
                </Stack>
                <Stack direction="row" spacing={1}>
                  {isOwner && (
                    <Button size="small" variant="outlined" onClick={handleToggleAccountLock}>
                      {accountQuery.data.status === 'ACTIVE' ? 'Khóa tài khoản' : 'Mở khóa'}
                    </Button>
                  )}
                  <Button size="small" variant="outlined" onClick={() => setResetOpen(true)}>
                    Đặt lại mật khẩu
                  </Button>
                </Stack>
              </Stack>
            )}
          </CardContent>
        </Card>
      )}

      <EmployeeFormDialog
        open={editOpen}
        onClose={() => setEditOpen(false)}
        initialData={emp}
        onSubmitValues={handleUpdateEmployee}
      />

      <PayRateDialog
        open={payRateOpen}
        onClose={() => setPayRateOpen(false)}
        onSubmitValues={handleAddPayRate}
      />

      <AccountDialog
        open={accountOpen}
        onClose={() => setAccountOpen(false)}
        onCreateAccount={handleCreateAccount}
      />

      <Dialog open={resetOpen} onClose={() => setResetOpen(false)} fullWidth maxWidth="xs">
        <DialogTitle>Đặt lại mật khẩu</DialogTitle>
        <DialogContent>
          <TextField
            label="Mật khẩu mới (tối thiểu 8 ký tự)"
            type="password"
            fullWidth
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            sx={{ mt: 1 }}
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setResetOpen(false)}>Hủy</Button>
          <Button variant="contained" onClick={handleResetPassword}>
            Xác nhận
          </Button>
        </DialogActions>
      </Dialog>
    </Stack>
  );
}
