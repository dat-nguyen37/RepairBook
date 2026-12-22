import { describe, expect, it } from 'vitest';
import { createAdjustmentSchema, createPeriodSchema } from './schemas';

describe('payroll schemas', () => {
  it('validates createPeriodSchema with standardWorkdays 26 or 27', () => {
    expect(createPeriodSchema.safeParse({ year: 2026, month: 12, standardWorkdays: 26 }).success).toBe(true);
    expect(createPeriodSchema.safeParse({ year: 2026, month: 12, standardWorkdays: 27 }).success).toBe(true);
    expect(createPeriodSchema.safeParse({ year: 2026, month: 13, standardWorkdays: 26 }).success).toBe(false);
    expect(createPeriodSchema.safeParse({ year: 2026, month: 12, standardWorkdays: 0 }).success).toBe(false);
  });

  it('validates createAdjustmentSchema requires positive amount and reason', () => {
    expect(
      createAdjustmentSchema.safeParse({ type: 'BONUS', amount: 200000, reason: 'Thưởng nóng' }).success,
    ).toBe(true);
    expect(
      createAdjustmentSchema.safeParse({ type: 'PENALTY', amount: 0, reason: 'Đi trễ' }).success,
    ).toBe(false);
    expect(
      createAdjustmentSchema.safeParse({ type: 'ADVANCE', amount: 100000, reason: '   ' }).success,
    ).toBe(false);
  });
});
