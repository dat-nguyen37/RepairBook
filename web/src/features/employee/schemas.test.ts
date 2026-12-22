import { describe, expect, it } from 'vitest';
import { employeeFormSchema, payRateSchema } from './schemas';
import { loginSchema } from '../auth/schemas';

describe('Lát cắt 1 – Zod schemas', () => {
  it('chặn mức lương <= 0 đồng hoặc số lẻ thập phân', () => {
    const zeroResult = payRateSchema.safeParse({
      payType: 'DAILY',
      amount: 0,
      effectiveFrom: '2026-12-01',
    });
    expect(zeroResult.success).toBe(false);

    const decimalResult = payRateSchema.safeParse({
      payType: 'HOURLY',
      amount: 40000.5,
      effectiveFrom: '2026-12-01',
    });
    expect(decimalResult.success).toBe(false);

    const validResult = payRateSchema.safeParse({
      payType: 'MONTHLY',
      amount: 10_400_000,
      effectiveFrom: '2026-12-01',
    });
    expect(validResult.success).toBe(true);
  });

  it('kiểm tra bắt buộc tên đăng nhập và mật khẩu', () => {
    expect(loginSchema.safeParse({ username: '', password: '' }).success).toBe(false);
    expect(loginSchema.safeParse({ username: 'owner', password: 'Owner@123456' }).success).toBe(true);
  });

  it('kiểm tra dữ liệu tạo nhân viên', () => {
    expect(
      employeeFormSchema.safeParse({
        code: 'NV001',
        fullName: 'Nguyễn Văn A',
        employmentType: 'OFFICIAL',
      }).success,
    ).toBe(true);
  });
});

