import axios from 'axios';
import { useQuery } from '@tanstack/react-query';
import { Alert, Box, Card, CardContent, Chip, Stack, Typography } from '@mui/material';
import { StateView } from '../../shared/components/StateView';
import { formatDate, formatMoney } from '../../lib/format';

interface ActuatorHealthResponse {
  status: string;
}

async function fetchBackendHealth(): Promise<ActuatorHealthResponse> {
  const { data } = await axios.get<ActuatorHealthResponse>('/actuator/health');
  return data;
}

export function HomePage() {
  const healthQuery = useQuery({
    queryKey: ['system', 'health'],
    queryFn: fetchBackendHealth,
  });

  return (
    <Stack spacing={3} sx={{ maxWidth: 860 }}>
      <Box>
        <Typography variant="h5" gutterBottom>
          Chào mừng đến với RepairBook
        </Typography>
        <Typography variant="body2" color="text.secondary">
          Khung ứng dụng quản lý cửa hàng sửa chữa điện lạnh (Lát cắt 0). Các phân hệ nghiệp vụ sẽ
          được bổ sung lần lượt theo lộ trình lát cắt dọc.
        </Typography>
      </Box>

      <Card variant="outlined">
        <CardContent>
          <Typography variant="subtitle1" sx={{ fontWeight: 600 }} gutterBottom>
            Trạng thái kết nối máy chủ (Backend Health)
          </Typography>
          {healthQuery.isLoading && <StateView loading />}
          {healthQuery.isError && (
            <StateView
              error="Chưa kết nối được tới backend (/actuator/health). Hãy đảm bảo backend đang chạy ở cổng 8080."
              onRetry={() => healthQuery.refetch()}
            />
          )}
          {healthQuery.isSuccess && (
            <Alert severity={healthQuery.data.status === 'UP' ? 'success' : 'warning'}>
              Backend đang hoạt động — trạng thái: <strong>{healthQuery.data.status}</strong>
            </Alert>
          )}
        </CardContent>
      </Card>

      <Card variant="outlined">
        <CardContent>
          <Typography variant="subtitle1" sx={{ fontWeight: 600 }} gutterBottom>
            Kiểm tra nhanh bộ định dạng tiếng Việt
          </Typography>
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1.5} useFlexGap sx={{ flexWrap: 'wrap' }}>
            <Chip label={`Tiền tệ mẫu: ${formatMoney(1_234_000)}`} variant="outlined" />
            <Chip label={`Ngày hiện tại: ${formatDate(new Date())}`} variant="outlined" />
          </Stack>
        </CardContent>
      </Card>
    </Stack>
  );
}
