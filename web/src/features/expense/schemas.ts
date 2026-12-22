import { z } from 'zod';

export const ALLOWED_IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp'];
export const MAX_IMAGE_BYTES = 10 * 1024 * 1024;

export const expenseFormSchema = z.object({
  description: z.string().trim().min(1, 'Vui lòng nhập nội dung chi tiêu').max(500),
  amount: z.number().int().positive('Số tiền hoàn ứng phải lớn hơn 0'),
  spentOn: z.string().min(1, 'Vui lòng chọn ngày chi'),
  ticketId: z.string(),
  employeeId: z.string(),
  autoApprove: z.boolean(),
});

export type ExpenseFormValues = z.infer<typeof expenseFormSchema>;

export function validateExpenseFiles(files: File[], required: boolean): string | null {
  if (required && files.length === 0) {
    return 'Vui lòng chụp hoặc chọn ít nhất 1 ảnh hóa đơn.';
  }
  for (const file of files) {
    if (!ALLOWED_IMAGE_TYPES.includes(file.type)) {
      return `Tệp "${file.name}" không đúng định dạng ảnh (chỉ hỗ trợ JPG, PNG, WebP).`;
    }
    if (file.size > MAX_IMAGE_BYTES) {
      return `Tệp "${file.name}" vượt quá giới hạn 10 MB.`;
    }
  }
  return null;
}
