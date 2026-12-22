import { useState } from 'react';
import { Outlet, Link as RouterLink, useLocation, useNavigate } from 'react-router-dom';
import {
  Alert,
  AppBar,
  Box,
  Button,
  Chip,
  Divider,
  Drawer,
  IconButton,
  List,
  ListItemButton,
  ListItemIcon,
  ListItemText,
  Snackbar,
  Stack,
  SvgIcon,
  Toolbar,
  Typography,
} from '@mui/material';
import { useAuth } from '../auth/AuthContext';
import { type Role } from '../../features/auth/api';
import { ChangePasswordDialog } from '../../features/auth/components/ChangePasswordDialog';

function BuildIcon() {
  return (
    <SvgIcon color="primary">
      <path d="M22.7 19l-9.1-9.1c.9-2.3.4-5-1.5-6.9-2-2-5-2.4-7.4-1.3L9 6 6 9 1.6 4.7C.4 7.1.9 10.1 2.9 12.1c1.9 1.9 4.6 2.4 6.9 1.5l9.1 9.1c.4.4 1 .4 1.4 0l2.3-2.3c.5-.4.5-1.1.1-1.4z" />
    </SvgIcon>
  );
}

function DashboardIcon({ active }: { active: boolean }) {
  return (
    <SvgIcon color={active ? 'primary' : 'inherit'} fontSize="small">
      <path d="M3 13h8V3H3v10zm0 8h8v-6H3v6zm10 0h8V11h-8v10zm0-18v6h8V3h-8z" />
    </SvgIcon>
  );
}

function PeopleIcon({ active }: { active: boolean }) {
  return (
    <SvgIcon color={active ? 'primary' : 'inherit'} fontSize="small">
      <path d="M16 11c1.66 0 2.99-1.34 2.99-3S17.66 5 16 5c-1.66 0-3 1.34-3 3s1.34 3 3 3zm-8 0c1.66 0 2.99-1.34 2.99-3S9.66 5 8 5C6.34 5 5 6.34 5 8s1.34 3 3 3zm0 2c-2.33 0-7 1.17-7 3.5V19h14v-2.5c0-2.33-4.67-3.5-7-3.5zm8 0c-.29 0-.62.02-.97.05 1.16.84 1.97 1.97 1.97 3.45V19h6v-2.5c0-2.33-4.67-3.5-7-3.5z" />
    </SvgIcon>
  );
}

function MenuIcon() {
  return (
    <SvgIcon>
      <path d="M3 18h18v-2H3v2zm0-5h18v-2H3v2zm0-7v2h18V6H3z" />
    </SvgIcon>
  );
}

const DRAWER_WIDTH = 248;

const ROLE_LABEL: Record<Role, string> = {
  OWNER: 'Chủ cửa hàng',
  MANAGER: 'Quản lý',
  EMPLOYEE: 'Nhân viên',
};

interface NavItem {
  label: string;
  to: string;
  roles: Role[];
  icon: 'dashboard' | 'people' | 'ticket' | 'clock' | 'receipt' | 'wallet';
}

function WalletIcon({ active }: { active: boolean }) {
  return (
    <SvgIcon color={active ? 'primary' : 'inherit'} fontSize="small">
      <path d="M21 18v1c0 1.1-.9 2-2 2H5c-1.11 0-2-.9-2-2V5c0-1.1.89-2 2-2h14c1.1 0 2 .9 2 2v1h-9c-1.11 0-2 .9-2 2v8c0 1.1.89 2 2 2h9zm-9-2h10V8H12v8zm4-2.5c-.83 0-1.5-.67-1.5-1.5s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5z" />
    </SvgIcon>
  );
}

function ReceiptIcon({ active }: { active: boolean }) {
  return (
    <SvgIcon color={active ? 'primary' : 'inherit'} fontSize="small">
      <path d="M18 17H6v-2h12v2zm0-4H6v-2h12v2zm0-4H6V7h12v2zM3 22l1.5-1.5L6 22l1.5-1.5L9 22l1.5-1.5L12 22l1.5-1.5L15 22l1.5-1.5L18 22l1.5-1.5L21 22V2l-1.5 1.5L18 2l-1.5 1.5L15 2l-1.5 1.5L12 2 10.5 3.5 9 2 7.5 3.5 6 2 4.5 3.5 3 2v20z" />
    </SvgIcon>
  );
}

function ClockIcon({ active }: { active: boolean }) {
  return (
    <SvgIcon color={active ? 'primary' : 'inherit'} fontSize="small">
      <path d="M11.99 2C6.47 2 2 6.48 2 12s4.47 10 9.99 10C17.52 22 22 17.52 22 12S17.52 2 11.99 2zM12 20c-4.42 0-8-3.58-8-8s3.58-8 8-8 8 3.58 8 8-3.58 8-8 8zm.5-13H11v6l5.25 3.15.75-1.23-4.5-2.67z" />
    </SvgIcon>
  );
}

const NAV_ITEMS: NavItem[] = [
  { label: 'Tổng quan', to: '/', roles: ['OWNER', 'MANAGER', 'EMPLOYEE'], icon: 'dashboard' },
  { label: 'Phiếu sửa chữa', to: '/tickets', roles: ['OWNER', 'MANAGER'], icon: 'ticket' },
  { label: 'Phiếu của tôi', to: '/tickets', roles: ['EMPLOYEE'], icon: 'ticket' },
  { label: 'Chấm công', to: '/attendance', roles: ['OWNER', 'MANAGER'], icon: 'clock' },
  { label: 'Chấm công của tôi', to: '/attendance/me', roles: ['EMPLOYEE'], icon: 'clock' },
  { label: 'Hoàn ứng chi tiêu', to: '/expenses', roles: ['OWNER', 'MANAGER', 'EMPLOYEE'], icon: 'receipt' },
  { label: 'Bảng lương', to: '/payroll', roles: ['OWNER', 'MANAGER'], icon: 'wallet' },
  { label: 'Phiếu lương của tôi', to: '/payroll/me', roles: ['EMPLOYEE'], icon: 'wallet' },
  { label: 'Khách hàng', to: '/customers', roles: ['OWNER', 'MANAGER'], icon: 'people' },
  { label: 'Nhân viên', to: '/employees', roles: ['OWNER', 'MANAGER'], icon: 'people' },
  { label: 'Hồ sơ của tôi', to: '/employees/me', roles: ['EMPLOYEE'], icon: 'people' },
];

export function AppLayout() {
  const [mobileOpen, setMobileOpen] = useState(false);
  const [changePwOpen, setChangePwOpen] = useState(false);
  const [pwSuccess, setPwSuccess] = useState(false);
  const location = useLocation();
  const navigate = useNavigate();
  const { user, logout } = useAuth();

  const visibleNav = NAV_ITEMS.filter((item) => !user || item.roles.includes(user.role));

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  const drawerContent = (
    <Box sx={{ display: 'flex', flexDirection: 'column', height: '100%' }}>
      <Toolbar sx={{ gap: 1.5 }}>
        <BuildIcon />
        <Box>
          <Typography variant="subtitle1" sx={{ fontWeight: 700, lineHeight: 1.2 }}>
            RepairBook
          </Typography>
          <Typography variant="caption" color="text.secondary">
            Quản lý sửa chữa điện lạnh
          </Typography>
        </Box>
      </Toolbar>
      <Divider />
      <List sx={{ px: 1, py: 1.5, flexGrow: 1 }}>
        {visibleNav.map((item) => {
          const selected =
            item.to === '/'
              ? location.pathname === '/'
              : location.pathname.startsWith(item.to);
          return (
            <ListItemButton
              key={item.to}
              component={RouterLink}
              to={item.to}
              selected={selected}
              onClick={() => setMobileOpen(false)}
              sx={{ borderRadius: 1.5, mb: 0.5 }}
            >
              <ListItemIcon sx={{ minWidth: 38 }}>
                {item.icon === 'dashboard' ? (
                  <DashboardIcon active={selected} />
                ) : item.icon === 'ticket' ? (
                  <BuildIcon />
                ) : item.icon === 'clock' ? (
                  <ClockIcon active={selected} />
                ) : item.icon === 'receipt' ? (
                  <ReceiptIcon active={selected} />
                ) : item.icon === 'wallet' ? (
                  <WalletIcon active={selected} />
                ) : (
                  <PeopleIcon active={selected} />
                )}
              </ListItemIcon>
              <ListItemText primary={item.label} />
            </ListItemButton>
          );
        })}
      </List>
      <Divider />
      <Box sx={{ p: 2 }}>
        <Typography variant="caption" color="text.secondary" sx={{ display: 'block' }}>
          Lát cắt 5 – Bảng lương &amp; Phiếu lương
        </Typography>
      </Box>
    </Box>
  );

  return (
    <Box sx={{ display: 'flex', minHeight: '100vh' }}>
      <AppBar
        position="fixed"
        color="inherit"
        elevation={0}
        sx={{
          width: { md: `calc(100% - ${DRAWER_WIDTH}px)` },
          ml: { md: `${DRAWER_WIDTH}px` },
          borderBottom: '1px solid',
          borderColor: 'divider',
          bgcolor: 'background.paper',
        }}
      >
        <Toolbar>
          <IconButton
            color="inherit"
            edge="start"
            onClick={() => setMobileOpen((prev) => !prev)}
            sx={{ mr: 1.5, display: { md: 'none' } }}
            aria-label="Mở menu điều hướng"
          >
            <MenuIcon />
          </IconButton>
          <Typography variant="h6" component="div" sx={{ flexGrow: 1 }}>
            RepairBook
          </Typography>
          {user && (
            <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
              <Chip
                label={`${user.username} (${ROLE_LABEL[user.role]})`}
                size="small"
                color="primary"
                variant="outlined"
              />
              <Button size="small" onClick={() => setChangePwOpen(true)}>
                Đổi mật khẩu
              </Button>
              <Button size="small" color="inherit" onClick={handleLogout}>
                Đăng xuất
              </Button>
            </Stack>
          )}
        </Toolbar>
      </AppBar>

      <Box component="nav" sx={{ width: { md: DRAWER_WIDTH }, flexShrink: { md: 0 } }}>
        <Drawer
          variant="temporary"
          open={mobileOpen}
          onClose={() => setMobileOpen(false)}
          ModalProps={{ keepMounted: true }}
          sx={{
            display: { xs: 'block', md: 'none' },
            '& .MuiDrawer-paper': { boxSizing: 'border-box', width: DRAWER_WIDTH },
          }}
        >
          {drawerContent}
        </Drawer>
        <Drawer
          variant="permanent"
          open
          sx={{
            display: { xs: 'none', md: 'block' },
            '& .MuiDrawer-paper': { boxSizing: 'border-box', width: DRAWER_WIDTH },
          }}
        >
          {drawerContent}
        </Drawer>
      </Box>

      <Box
        component="main"
        sx={{
          flexGrow: 1,
          p: { xs: 2, sm: 3 },
          width: { md: `calc(100% - ${DRAWER_WIDTH}px)` },
        }}
      >
        <Toolbar />
        <Outlet />
      </Box>

      <ChangePasswordDialog
        open={changePwOpen}
        onClose={() => setChangePwOpen(false)}
        onSuccess={() => setPwSuccess(true)}
      />

      <Snackbar
        open={pwSuccess}
        autoHideDuration={4000}
        onClose={() => setPwSuccess(false)}
      >
        <Alert severity="success" onClose={() => setPwSuccess(false)}>
          Đổi mật khẩu thành công.
        </Alert>
      </Snackbar>
    </Box>
  );
}
