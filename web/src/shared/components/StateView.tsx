import { Alert, Box, Button, CircularProgress, Typography } from '@mui/material';

interface StateViewProps {
  loading?: boolean;
  error?: string | null;
  empty?: boolean;
  emptyMessage?: string;
  onRetry?: () => void;
}

export function StateView({
  loading,
  error,
  empty,
  emptyMessage = 'Chưa có dữ liệu để hiển thị.',
  onRetry,
}: StateViewProps) {
  if (loading) {
    return (
      <Box sx={{ py: 6, display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 1.5 }}>
        <CircularProgress size={32} />
        <Typography variant="body2" color="text.secondary">
          Đang tải dữ liệu...
        </Typography>
      </Box>
    );
  }

  if (error) {
    return (
      <Alert
        severity="error"
        action={
          onRetry ? (
            <Button color="inherit" size="small" onClick={onRetry}>
              Thử lại
            </Button>
          ) : undefined
        }
      >
        {error}
      </Alert>
    );
  }

  if (empty) {
    return (
      <Box sx={{ py: 6, textAlign: 'center' }}>
        <Typography variant="body2" color="text.secondary">
          {emptyMessage}
        </Typography>
      </Box>
    );
  }

  return null;
}
