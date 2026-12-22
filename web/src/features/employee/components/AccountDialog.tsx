import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  MenuItem,
  Stack,
  TextField,
} from '@mui/material';
import { ApiError } from '../../../api/errors';
import { createUserSchema, type CreateUserFormValues } from '../../auth/schemas';

interface AccountDialogProps {
  open: boolean;
  onClose: () => void;
  onCreateAccount: (values: CreateUserFormValues) => Promise<void>;
}

export function AccountDialog({ open, onClose, onCreateAccount }: AccountDialogProps) {
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<CreateUserFormValues>({
    resolver: zodResolver(createUserSchema),
    defaultValues: { username: '', password: '', role: 'EMPLOYEE' },
  });

  useEffect(() => {
    if (open) {
      setServerError(null);
      reset({ username: '', password: '', role: 'EMPLOYEE' });
    }
  }, [open, reset]);

  const onSubmit = async (values: CreateUserFormValues) => {
    setServerError(null);
    try {
      await onCreateAccount(values);
      onClose();
    } catch (err) {
      setServerError(err instanceof ApiError ? err.detail : 'Không thể tạo tài khoản.');
    }
  };

  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="xs">
      <DialogTitle>Tạo tài khoản đăng nhập</DialogTitle>
      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {serverError && <Alert severity="error">{serverError}</Alert>}
            <TextField
              label="Tên đăng nhập"
              fullWidth
              error={Boolean(errors.username)}
              helperText={errors.username?.message}
              {...register('username')}
            />
            <TextField
              label="Mật khẩu ban đầu"
              type="password"
              fullWidth
              error={Boolean(errors.password)}
              helperText={errors.password?.message}
              {...register('password')}
            />
            <TextField select label="Vai trò" fullWidth defaultValue="EMPLOYEE" {...register('role')}>
              <MenuItem value="EMPLOYEE">Nhân viên / Thợ</MenuItem>
              <MenuItem value="MANAGER">Quản lý</MenuItem>
              <MenuItem value="OWNER">Chủ cửa hàng</MenuItem>
            </TextField>
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose} disabled={isSubmitting}>
            Hủy
          </Button>
          <Button type="submit" variant="contained" disabled={isSubmitting}>
            {isSubmitting ? 'Đang tạo...' : 'Tạo tài khoản'}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  );
}

