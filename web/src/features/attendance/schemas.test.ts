import { describe, expect, it } from 'vitest';
import {
  attendanceRequestSchema,
  buildVnIsoInstant,
  formatWorkDays,
  formatWorkHours,
  overtimeDecisionSchema,
  upsertAttendanceSchema,
} from './schemas';

describe('attendance schemas and helpers', () => {
  it('validates attendance request requires checkOutTime after checkInTime and non-empty reason', () => {
    const invalidTime = attendanceRequestSchema.safeParse({
      workDate: '2026-12-10',
      checkInTime: '17:00',
      checkOutTime: '08:00',
      breakMinutes: 0,
      reason: 'Quên chấm',
    });
    expect(invalidTime.success).toBe(false);

    const valid = attendanceRequestSchema.safeParse({
      workDate: '2026-12-10',
      checkInTime: '08:00',
      checkOutTime: '17:30',
      breakMinutes: 60,
      reason: 'Đi công trình quên bấm vào ca',
    });
    expect(valid.success).toBe(true);
  });

  it('requires multiplier > 0 when overtime decision is PAID', () => {
    const missingMultiplier = overtimeDecisionSchema.safeParse({
      decision: 'PAID',
      multiplier: 0,
      note: '',
    });
    expect(missingMultiplier.success).toBe(false);

    const validPaid = overtimeDecisionSchema.safeParse({
      decision: 'PAID',
      multiplier: 1.5,
      note: 'Tăng ca tối',
    });
    expect(validPaid.success).toBe(true);

    const validUnpaid = overtimeDecisionSchema.safeParse({
      decision: 'UNPAID',
      note: 'Không tính',
    });
    expect(validUnpaid.success).toBe(true);
  });

  it('validates upsertAttendanceSchema for WORK and non-WORK days', () => {
    expect(
      upsertAttendanceSchema.safeParse({
        dayType: 'LEAVE_PAID',
        checkInTime: '',
        checkOutTime: '',
        breakMinutes: 0,
        reason: '',
        note: '',
      }).success,
    ).toBe(true);

    expect(
      upsertAttendanceSchema.safeParse({
        dayType: 'WORK',
        checkInTime: '08:00',
        checkOutTime: '07:00',
        breakMinutes: 0,
        reason: '',
        note: '',
      }).success,
    ).toBe(false);
  });

  it('formats hours, workdays and VN ISO timestamps', () => {
    expect(formatWorkHours(360)).toBe('6h00');
    expect(formatWorkDays(360)).toBe('0,75');
    expect(formatWorkDays(480)).toBe('1');
    expect(buildVnIsoInstant('2026-12-10', '08:30')).toBe('2026-12-10T08:30:00+07:00');
  });
});
