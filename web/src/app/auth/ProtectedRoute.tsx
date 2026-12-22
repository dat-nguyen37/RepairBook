import { type ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { Alert, Box, Button } from '@mui/material';
import { Link as RouterLink } from 'react-router-dom';
import { useAuth } from './AuthContext';
import { type Role } from '../../features/auth/api';
import { StateView } from '../../shared/components/StateView';

interface ProtectedRouteProps {
  children: ReactNode;
  allowedRoles?: Role[];
}

export function ProtectedRoute({ children, allowedRoles }: ProtectedRouteProps) {
  const { user, isLoading, isAuthenticated } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return <StateView loading />;
  }

  if (!isAuthenticated || !user) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (allowedRoles && !allowedRoles.includes(user.role)) {
    return (
      <Box sx={{ p: 3, maxWidth: 600 }}>
        <Alert
          severity="error"
          action={
            <Button component={RouterLink} to="/" color="inherit" size="small">
              Về trang chủ
            </Button>
          }
        >
          Bạn không có quyền truy cập chức năng này.
        </Alert>
      </Box>
    );
  }

  return <>{children}</>;
}

