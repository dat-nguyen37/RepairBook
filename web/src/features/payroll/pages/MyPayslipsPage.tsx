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
import { normalizeApiError } from '../../../api/errors';
import { formatMoney } from '../../../lib/format';
import { StateView } from '../../../shared/components/StateView';
import { formatWorkDays, formatWorkHours } from '../../attendance/schemas';
import { downloadPayslipPdfApi, LINE_TYPE_LABEL, PAY_TYPE_LABEL, type Payslip } from '../api';
import { useMyPayslips } from '../hooks';

export function MyPayslipsPage() {
  const query = useMyPayslips();
  const slips = query.data ?? [];

  const handleDownloadPdf = async (slip: Payslip) => {
    const blob = await downloadPayslipPdfApi(slip.periodId, slip.employeeId);
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `phieu-luong-${slip.month}-${slip.year}.pdf`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <Stack spacing={3}>
      <Box>
        <Typography variant="h5" sx={{ fontWeight: 700 }}>
          Phiếu lương của tôi
        </Typography>
        <Typography variant="body2" color="text.secondary">
          Hiển thị các phiếu lương đã được chốt theo từng tháng.
        </Typography>
      </Box>

      {query.isLoading || query.isError || slips.length === 0 ? (
        <StateView
          loading={query.isLoading}
          error={query.isError ? normalizeApiError(query.error).detail : null}
          onRetry={() => query.refetch()}
          empty={!query.isLoading && !query.isError && slips.length === 0}
          emptyMessage="Chưa có phiếu lương nào được chốt."
        />
      ) : (
        <Stack spacing={2.5}>
          {slips.map((slip) => (
            <Card key={slip.periodId} variant="outlined">
              <CardContent>
                <Stack
                  direction={{ xs: 'column', sm: 'row' }}
                  spacing={2}
                  sx={{ justifyContent: 'space-between', alignItems: { sm: 'center' }, mb: 1.5 }}
                >
                  <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center' }}>
                    <Typography variant="h6" sx={{ fontWeight: 700 }}>
                      Tháng {String(slip.month).padStart(2, '0')}/{slip.year}
                    </Typography>
                    <Chip
                      size="small"
                      color={slip.status === 'PAID' ? 'success' : 'warning'}
                      label={slip.status === 'PAID' ? 'Đã trả lương' : 'Đã chốt'}
                    />
                  </Stack>
                  <Stack direction="row" spacing={2} sx={{ alignItems: 'center' }}>
                    <Typography variant="h6" color="primary.main" sx={{ fontWeight: 700 }}>
                      Thực nhận: {formatMoney(slip.netAmount)}
                    </Typography>
                    <Button size="small" variant="outlined" onClick={() => handleDownloadPdf(slip)}>
                      Tải PDF
                    </Button>
                  </Stack>
                </Stack>

                <Typography variant="body2" color="text.secondary" sx={{ mb: 1.5 }}>
                  Kiểu lương: {PAY_TYPE_LABEL[slip.payType]} ({formatMoney(slip.rateAmount)}) · Công:{' '}
                  {formatWorkDays(slip.regularMinutes)}
                  {slip.paidOvertimeMinutes > 0
                    ? ` · Tăng ca: ${formatWorkHours(slip.paidOvertimeMinutes)}`
                    : ''}
                </Typography>

                <Divider sx={{ mb: 1.5 }} />

                <TableContainer>
                  <Table size="small">
                    <TableHead>
                      <TableRow>
                        <TableCell>Hạng mục</TableCell>
                        <TableCell>Diễn giải</TableCell>
                        <TableCell align="right">Thành tiền</TableCell>
                      </TableRow>
                    </TableHead>
                    <TableBody>
                      {slip.lines.map((line, idx) => (
                        <TableRow key={idx}>
                          <TableCell>{LINE_TYPE_LABEL[line.lineType]}</TableCell>
                          <TableCell>{line.description}</TableCell>
                          <TableCell
                            align="right"
                            sx={{
                              fontWeight: 600,
                              color: line.amount < 0 ? 'error.main' : 'text.primary',
                            }}
                          >
                            {formatMoney(line.amount)}
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </TableContainer>
              </CardContent>
            </Card>
          ))}
        </Stack>
      )}
    </Stack>
  );
}
