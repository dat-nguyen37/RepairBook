import { useState } from 'react';
import { Link as RouterLink, useSearchParams } from 'react-router-dom';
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
import { formatDate } from '../../../lib/format';
import { StateView } from '../../../shared/components/StateView';
import { type EmployeeStatus, type EmploymentType } from '../api';
import { EmployeeFormDialog } from '../components/EmployeeFormDialog';
import { useCreateEmployee, useEmployees } from '../hooks';
import { type EmployeeFormValues } from '../schemas';

const EMPLOYMENT_LABEL: Record<EmploymentType, string> = {
  OFFICIAL: 'Chính thức',
  SEASONAL: 'Thời vụ',
};

const STATUS_LABEL: Record<EmployeeStatus, string> = {
  ACTIVE: 'Đang làm',
  INACTIVE: 'Nghỉ việc',
};

export function EmployeeListPage() {
  const { user } = useAuth();
  const isOwner = user?.role === 'OWNER';
  const [searchParams, setSearchParams] = useSearchParams();
  const [createOpen, setCreateOpen] = useState(false);

  const page = Math.max(0, Number(searchParams.get('page') ?? '0') || 0);
  const size = Math.min(100, Math.max(1, Number(searchParams.get('size') ?? '20') || 20));
  const status = (searchParams.get('status') ?? '') as EmployeeStatus | '';
  const employmentType = (searchParams.get('employmentType') ?? '') as EmploymentType | '';
  const q = searchParams.get('q') ?? '';
  const [searchInput, setSearchInput] = useState(q);

  const employeesQuery = useEmployees({ page, size, status, employmentType, q });
  const createMutation = useCreateEmployee();

  const updateParams = (updates: Record<string, string | number | null>) => {
    const next = new URLSearchParams(searchParams);
    Object.entries(updates).forEach(([key, val]) => {
      if (val === null || val === '') {
        next.delete(key);
      } else {
        next.set(key, String(val));
      }
    });
    setSearchParams(next, { replace: true });
  };

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    updateParams({ q: searchInput.trim(), page: 0 });
  };

  const handleCreate = async (values: EmployeeFormValues) => {
    await createMutation.mutateAsync({
      code: values.code,
      fullName: values.fullName,
      phone: values.phone || null,
      position: values.position || null,
      employmentType: values.employmentType,
      hiredOn: values.hiredOn || null,
      note: values.note || null,
    });
  };

  return (
    <Stack spacing={2.5}>
      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={2}
        sx={{ justifyContent: 'space-between', alignItems: { xs: 'stretch', sm: 'center' } }}
      >
        <Box>
          <Typography variant="h5">Nhân viên</Typography>
          <Typography variant="body2" color="text.secondary">
            Quản lý hồ sơ nhân viên, loại hợp đồng và mức lương.
          </Typography>
        </Box>
        {isOwner && (
          <Button variant="contained" onClick={() => setCreateOpen(true)}>
            Thêm nhân viên
          </Button>
        )}
      </Stack>

      <Card variant="outlined">
        <CardContent>
          <Box component="form" onSubmit={handleSearchSubmit}>
            <Stack direction={{ xs: 'column', md: 'row' }} spacing={1.5}>
              <TextField
                size="small"
                label="Tìm theo tên, SĐT hoặc mã"
                value={searchInput}
                onChange={(e) => setSearchInput(e.target.value)}
                sx={{ flexGrow: 1 }}
              />
              <TextField
                select
                size="small"
                label="Trạng thái"
                value={status}
                onChange={(e) => updateParams({ status: e.target.value, page: 0 })}
                sx={{ minWidth: 160 }}
              >
                <MenuItem value="">Tất cả</MenuItem>
                <MenuItem value="ACTIVE">Đang làm</MenuItem>
                <MenuItem value="INACTIVE">Nghỉ việc</MenuItem>
              </TextField>
              <TextField
                select
                size="small"
                label="Hợp đồng"
                value={employmentType}
                onChange={(e) => updateParams({ employmentType: e.target.value, page: 0 })}
                sx={{ minWidth: 160 }}
              >
                <MenuItem value="">Tất cả</MenuItem>
                <MenuItem value="OFFICIAL">Chính thức</MenuItem>
                <MenuItem value="SEASONAL">Thời vụ</MenuItem>
              </TextField>
              <Button type="submit" variant="outlined">
                Tìm kiếm
              </Button>
            </Stack>
          </Box>
        </CardContent>
      </Card>

      <Card variant="outlined">
        {employeesQuery.isLoading && <StateView loading />}
        {employeesQuery.isError && (
          <Box sx={{ p: 2 }}>
            <StateView
              error={employeesQuery.error.message}
              onRetry={() => employeesQuery.refetch()}
            />
          </Box>
        )}
        {employeesQuery.isSuccess && employeesQuery.data.items.length === 0 && (
          <StateView empty emptyMessage="Chưa có nhân viên nào khớp điều kiện lọc." />
        )}
        {employeesQuery.isSuccess && employeesQuery.data.items.length > 0 && (
          <>
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Mã NV</TableCell>
                    <TableCell>Họ và tên</TableCell>
                    <TableCell>Số điện thoại</TableCell>
                    <TableCell>Chức danh</TableCell>
                    <TableCell>Hợp đồng</TableCell>
                    <TableCell>Ngày vào</TableCell>
                    <TableCell>Trạng thái</TableCell>
                    <TableCell align="right">Chi tiết</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {employeesQuery.data.items.map((emp) => (
                    <TableRow key={emp.id} hover>
                      <TableCell>{emp.code}</TableCell>
                      <TableCell sx={{ fontWeight: 500 }}>{emp.fullName}</TableCell>
                      <TableCell>{emp.phone ?? '—'}</TableCell>
                      <TableCell>{emp.position ?? '—'}</TableCell>
                      <TableCell>{EMPLOYMENT_LABEL[emp.employmentType]}</TableCell>
                      <TableCell>{formatDate(emp.hiredOn)}</TableCell>
                      <TableCell>
                        <Chip
                          size="small"
                          label={STATUS_LABEL[emp.status]}
                          color={emp.status === 'ACTIVE' ? 'success' : 'default'}
                          variant="outlined"
                        />
                      </TableCell>
                      <TableCell align="right">
                        <Button size="small" component={RouterLink} to={`/employees/${emp.id}`}>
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
              count={employeesQuery.data.totalItems ?? 0}
              page={employeesQuery.data.page}
              rowsPerPage={employeesQuery.data.size}
              rowsPerPageOptions={[10, 20, 50, 100]}
              onPageChange={(_, nextPage) => updateParams({ page: nextPage })}
              onRowsPerPageChange={(e) =>
                updateParams({ size: Number(e.target.value), page: 0 })
              }
            />
          </>
        )}
      </Card>

      <EmployeeFormDialog
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        onSubmitValues={handleCreate}
      />
    </Stack>
  );
}
