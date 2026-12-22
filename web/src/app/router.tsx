import { createBrowserRouter } from 'react-router-dom';
import { ProtectedRoute } from './auth/ProtectedRoute';
import { AppLayout } from './layout/AppLayout';
import { HomePage } from './pages/HomePage';
import { NotFoundPage } from './pages/NotFoundPage';
import { LoginPage } from '../features/auth/pages/LoginPage';
import { CustomerDetailPage } from '../features/customer/pages/CustomerDetailPage';
import { CustomerListPage } from '../features/customer/pages/CustomerListPage';
import { AttendanceManagementPage } from '../features/attendance/pages/AttendanceManagementPage';
import { MyAttendancePage } from '../features/attendance/pages/MyAttendancePage';
import { ExpenseListPage } from '../features/expense/pages/ExpenseListPage';
import { MyPayslipsPage } from '../features/payroll/pages/MyPayslipsPage';
import { PayrollPeriodDetailPage } from '../features/payroll/pages/PayrollPeriodDetailPage';
import { PayrollPeriodsPage } from '../features/payroll/pages/PayrollPeriodsPage';
import { EmployeeDetailPage } from '../features/employee/pages/EmployeeDetailPage';
import { EmployeeListPage } from '../features/employee/pages/EmployeeListPage';
import { TicketDetailPage } from '../features/ticket/pages/TicketDetailPage';
import { TicketListPage } from '../features/ticket/pages/TicketListPage';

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
        path: 'customers',
        element: (
          <ProtectedRoute allowedRoles={['OWNER', 'MANAGER']}>
            <CustomerListPage />
          </ProtectedRoute>
        ),
      },
      {
        path: 'customers/:id',
        element: (
          <ProtectedRoute allowedRoles={['OWNER', 'MANAGER']}>
            <CustomerDetailPage />
          </ProtectedRoute>
        ),
      },
      {
        path: 'tickets',
        element: <TicketListPage />,
      },
      {
        path: 'tickets/:id',
        element: <TicketDetailPage />,
      },
      {
        path: 'attendance/me',
        element: <MyAttendancePage />,
      },
      {
        path: 'attendance',
        element: (
          <ProtectedRoute allowedRoles={['OWNER', 'MANAGER']}>
            <AttendanceManagementPage />
          </ProtectedRoute>
        ),
      },
      {
        path: 'expenses',
        element: <ExpenseListPage />,
      },
      {
        path: 'payroll/me',
        element: <MyPayslipsPage />,
      },
      {
        path: 'payroll',
        element: (
          <ProtectedRoute allowedRoles={['OWNER', 'MANAGER']}>
            <PayrollPeriodsPage />
          </ProtectedRoute>
        ),
      },
      {
        path: 'payroll/:id',
        element: (
          <ProtectedRoute allowedRoles={['OWNER', 'MANAGER']}>
            <PayrollPeriodDetailPage />
          </ProtectedRoute>
        ),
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
