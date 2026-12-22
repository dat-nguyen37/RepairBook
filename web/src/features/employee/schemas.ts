import { z } from 'zod';

export const employeeFormSchema = z.object({
  code: z.string().trim().min(1, 'Vui lòng nhập mã nhân viên').max(32, 'Tối đa 32 ký tự'),
  fullName: z.string().trim().min(1, 'Vui lòng nhập họ tên').max(150, 'Tối đa 150 ký tự'),
  phone: z.string().trim().max(30, 'Tối đa 30 ký tự').optional().or(z.literal('')),
  position: z.string().trim().max(100, 'Tối đa 100 ký tự').optional().or(z.literal('')),
  employmentType: z.enum(['OFFICIAL', 'SEASONAL']),
  status: z.enum(['ACTIVE', 'INACTIVE']).optional(),
  hiredOn: z.string().optional().or(z.literal('')),
  leftOn: z.string().optional().or(z.literal('')),
  note: z.string().max(1000, 'Tối đa 1000 ký tự').optional().or(z.literal('')),
});

export type EmployeeFormValues = z.infer<typeof employeeFormSchema>;

export const payRateSchema = z.object({
  payType: z.enum(['MONTHLY', 'DAILY', 'HOURLY']),
  amount: z
    .number({ message: 'Vui lòng nhập số tiền hợp lệ' })
    .int('Số tiền phải là số nguyên đồng')
    .positive('Mức lương phải lớn hơn 0 đồng'),
  effectiveFrom: z.string().min(1, 'Vui lòng chọn ngày bắt đầu hiệu lực'),
  effectiveTo: z.string().optional().or(z.literal('')),
});

export type PayRateFormValues = z.infer<typeof payRateSchema>;

