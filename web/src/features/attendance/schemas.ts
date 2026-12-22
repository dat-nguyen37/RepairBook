import { z } from 'zod';

const TIME_PATTERN = /^([01]\d|2[0-3]):([0-5]\d)$/;

export const attendanceRequestSchema = z
  .object({
    workDate: z.string().min(1, 'Vui lòng chọn ngày công'),
    checkInTime: z.string().regex(TIME_PATTERN, 'Giờ vào không hợp lệ (HH:mm)'),
    checkOutTime: z.string().regex(TIME_PATTERN, 'Giờ ra không hợp lệ (HH:mm)'),
    breakMinutes: z.number().int().min(0, 'Phút nghỉ không được âm').max(600),
    reason: z.string().trim().min(1, 'Vui lòng nhập lý do bổ sung công').max(500),
  })
  .refine((data) => data.checkOutTime > data.checkInTime, {
    message: 'Giờ ra ca phải sau giờ vào ca',
    path: ['checkOutTime'],
  });

export type AttendanceRequestFormValues = z.infer<typeof attendanceRequestSchema>;

export const upsertAttendanceSchema = z
  .object({
    dayType: z.enum(['WORK', 'LEAVE_PAID', 'LEAVE_UNPAID', 'ABSENT', 'HOLIDAY']),
    checkInTime: z.string(),
    checkOutTime: z.string(),
    breakMinutes: z.number().int().min(0, 'Phút nghỉ không được âm').max(600),
    reason: z.string().max(500),
    note: z.string().max(500),
  })
  .superRefine((data, ctx) => {
    if (data.dayType === 'WORK') {
      if (data.checkInTime && !TIME_PATTERN.test(data.checkInTime)) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          message: 'Giờ vào không hợp lệ (HH:mm)',
          path: ['checkInTime'],
        });
      }
      if (data.checkOutTime && !TIME_PATTERN.test(data.checkOutTime)) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          message: 'Giờ ra không hợp lệ (HH:mm)',
          path: ['checkOutTime'],
        });
      }
      if (data.checkInTime && data.checkOutTime && data.checkOutTime <= data.checkInTime) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          message: 'Giờ ra ca phải sau giờ vào ca',
          path: ['checkOutTime'],
        });
      }
    }
  });

export type UpsertAttendanceFormValues = z.infer<typeof upsertAttendanceSchema>;

export const overtimeDecisionSchema = z
  .object({
    decision: z.enum(['PAID', 'UNPAID']),
    multiplier: z.number().optional(),
    note: z.string().max(500),
  })
  .superRefine((data, ctx) => {
    if (data.decision === 'PAID') {
      if (data.multiplier === undefined || Number.isNaN(data.multiplier) || data.multiplier <= 0) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          message: 'Hệ số làm thêm phải lớn hơn 0 khi chọn tính lương',
          path: ['multiplier'],
        });
      }
    }
  });

export type OvertimeDecisionFormValues = z.infer<typeof overtimeDecisionSchema>;

/**
 * Ghép ngày (yyyy-MM-dd) và giờ địa phương VN (HH:mm) thành ISO-8601 có múi giờ +07:00.
 */
export function buildVnIsoInstant(workDate: string, timeHm: string): string {
  return `${workDate}T${timeHm}:00+07:00`;
}

/**
 * Chuyển số phút thành chuỗi hiển thị gọn (ví dụ 360 -> "6h00").
 */
export function formatWorkHours(minutes: number): string {
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  return `${h}h${String(m).padStart(2, '0')}`;
}

export function formatWorkDays(regularMinutes: number): string {
  const days = regularMinutes / 480;
  return days.toLocaleString('vi-VN', { minimumFractionDigits: 0, maximumFractionDigits: 2 });
}
