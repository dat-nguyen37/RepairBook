import { z } from 'zod';

export const createPeriodSchema = z.object({
  year: z.number().int().min(2020).max(2100),
  month: z.number().int().min(1).max(12),
  standardWorkdays: z.number().min(1, 'Công chuẩn phải lớn hơn 0').max(31, 'Tối đa 31 công'),
});

export type CreatePeriodFormValues = z.infer<typeof createPeriodSchema>;

export const createAdjustmentSchema = z.object({
  type: z.enum(['BONUS', 'PENALTY', 'ADVANCE']),
  amount: z.number().int().positive('Số tiền phải lớn hơn 0'),
  reason: z.string().trim().min(1, 'Vui lòng nhập lý do').max(500),
});

export type CreateAdjustmentFormValues = z.infer<typeof createAdjustmentSchema>;
