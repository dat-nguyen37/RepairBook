import { z } from 'zod';

export const createTicketSchema = z.object({
  customerId: z.number({ message: 'Vui lòng chọn khách hàng' }).int().positive('Vui lòng chọn khách hàng'),
  deviceType: z.string().trim().min(1, 'Vui lòng nhập loại thiết bị').max(60),
  deviceBrand: z.string().trim().max(80).optional().or(z.literal('')),
  deviceModel: z.string().trim().max(80).optional().or(z.literal('')),
  problemDescription: z.string().trim().min(1, 'Vui lòng nhập mô tả lỗi').max(2000),
  serviceAddress: z.string().trim().max(500).optional().or(z.literal('')),
  warrantyUntil: z.string().optional().or(z.literal('')),
});

export type CreateTicketFormValues = z.infer<typeof createTicketSchema>;

export const paymentFormSchema = z.object({
  amount: z
    .number({ message: 'Vui lòng nhập số tiền' })
    .int('Số tiền phải là số nguyên đồng')
    .positive('Số tiền thu phải lớn hơn 0 đồng'),
  method: z.enum(['CASH', 'TRANSFER']),
  note: z.string().max(500).optional().or(z.literal('')),
});

export type PaymentFormValues = z.infer<typeof paymentFormSchema>;
