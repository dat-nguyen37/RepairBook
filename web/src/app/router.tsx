import { createBrowserRouter } from 'react-router-dom';
import { ProtectedRoute } from './auth/ProtectedRoute';
import { AppLayout } from './layout/AppLayout';
import { HomePage } from './pages/HomePage';
import { NotFoundPage } from './pages/NotFoundPage';
import { LoginPage } from '../features/auth/pages/LoginPage';
import { EmployeeDetailPage } from '../features/employee/pages/EmployeeDetailPage';
import { EmployeeListPage } from '../features/employee/pages/EmployeeListPage';

export const router = createBrowserRouter([
  {
    path: '/login',
    element: <LoginPage />,
  },
  {
    path: '/',
    element: (
      <ProtectedRoute>
        <AppLayout />
      </ProtectedRoute>
    ),
    children: [
      {
        index: true,
        element: <HomePage />,
      },
      {
        path: 'employees',
        element: (
          <ProtectedRoute allowedRoles={['OWNER', 'MANAGER']}>
            <EmployeeListPage />
          </ProtectedRoute>
        ),
      },
      {
        path: 'employees/:id',
        element: <EmployeeDetailPage />,
      },
      {
        path: '*',
        element: <NotFoundPage />,
      },
    ],
  },
]);
