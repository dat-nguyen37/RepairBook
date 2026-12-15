import { Link as RouterLink } from 'react-router-dom';
import { Box, Button, Typography } from '@mui/material';

export function NotFoundPage() {
  return (
    <Box sx={{ py: 8, textAlign: 'center' }}>
      <Typography variant="h2" color="primary" sx={{ fontWeight: 700 }} gutterBottom>
        404
      </Typography>
      <Typography variant="h6" gutterBottom>
        Không tìm thấy trang bạn yêu cầu
      </Typography>
      <Typography variant="body2" color="text.secondary" sx={{ mb: 3 }}>
        Đường dẫn không tồn tại hoặc tính năng chưa được triển khai trong lát cắt hiện tại.
      </Typography>
      <Button variant="contained" component={RouterLink} to="/">
        Quay về trang chủ
      </Button>
    </Box>
  );
}
