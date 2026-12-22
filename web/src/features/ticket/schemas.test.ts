import { describe, expect, it } from 'vitest';
import { createTicketSchema, paymentFormSchema } from './schemas';

describe('Lát cắt 2 – Ticket Zod schemas', () => {
  it('kiểm tra tạo phiếu sửa chữa bắt buộc khách hàng, thiết bị và mô tả lỗi', () => {
    expect(
      createTicketSchema.safeParse({
        customerId: 0,
        deviceType: '',
        problemDescription: '',
      }).success,
    ).toBe(false);

    expect(
      createTicketSchema.safeParse({
        customerId: 1,
        deviceType: 'Điều hòa',
        deviceBrand: 'Daikin',
        problemDescription: 'Không lạnh',
      }).success,
    ).toBe(true);
  });

  it('kiểm tra thu tiền phải là số nguyên dương', () => {
    expect(paymentFormSchema.safeParse({ amount: 0, method: 'CASH' }).success).toBe(false);
    expect(paymentFormSchema.safeParse({ amount: 250_000, method: 'TRANSFER' }).success).toBe(true);
  });
});
