import { describe, expect, it } from 'vitest';
import { formatDate, formatMoney } from './format';

describe('formatMoney', () => {
  it('định dạng số tiền dương theo chuẩn 1.234.000 ₫', () => {
    expect(formatMoney(1_234_000)).toBe('1.234.000 ₫');
    expect(formatMoney(250_000)).toBe('250.000 ₫');
    expect(formatMoney(0)).toBe('0 ₫');
  });

  it('định dạng số tiền âm và làm tròn số nguyên đồng', () => {
    expect(formatMoney(-500_000)).toBe('-500.000 ₫');
    expect(formatMoney(412_500)).toBe('412.500 ₫');
  });

  it('trả về dấu gạch ngang khi giá trị rỗng hoặc không hợp lệ', () => {
    expect(formatMoney(null)).toBe('—');
    expect(formatMoney(undefined)).toBe('—');
    expect(formatMoney(Number.NaN)).toBe('—');
  });
});

describe('formatDate', () => {
  it('định dạng ngày ISO và Date sang dd/MM/yyyy', () => {
    expect(formatDate('2026-12-15')).toBe('15/12/2026');
    expect(formatDate('2026-01-05T08:30:00Z')).toBe('05/01/2026');
    expect(formatDate(new Date(2026, 4, 9))).toBe('09/05/2026');
  });

  it('trả về dấu gạch ngang khi ngày rỗng hoặc không hợp lệ', () => {
    expect(formatDate(null)).toBe('—');
    expect(formatDate(undefined)).toBe('—');
    expect(formatDate('')).toBe('—');
    expect(formatDate('khong-phai-ngay')).toBe('—');
  });
});
