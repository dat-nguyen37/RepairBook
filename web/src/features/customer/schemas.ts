import { z } from 'zod';

export const customerFormSchema = z.object({
  name: z.string().trim().min(1, 'Vui lòng nhập tên khách hàng').max(150, 'Tối đa 150 ký tự'),
  phone: z.string().trim().max(30, 'Tối đa 30 ký tự').optional().or(z.literal('')),
  address: z.string().trim().max(500, 'Tối đa 500 ký tự').optional().or(z.literal('')),
  note: z.string().max(1000, 'Tối đa 1000 ký tự').optional().or(z.literal('')),
  status: z.enum(['ACTIVE', 'INACTIVE']).optional(),
});

export type CustomerFormValues = z.infer<typeof customerFormSchema>;
