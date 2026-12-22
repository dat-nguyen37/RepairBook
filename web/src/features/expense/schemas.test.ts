import { describe, expect, it } from 'vitest';
import { expenseFormSchema, validateExpenseFiles } from './schemas';

describe('expense schemas and file validation', () => {
  it('validates expense form requires positive amount and description', () => {
    expect(
      expenseFormSchema.safeParse({
        description: '',
        amount: 0,
        spentOn: '2026-12-14',
        ticketId: '',
        employeeId: '',
        autoApprove: false,
      }).success,
    ).toBe(false);

    expect(
      expenseFormSchema.safeParse({
        description: 'Mua ống đồng và băng cuốn',
        amount: 180000,
        spentOn: '2026-12-14',
        ticketId: '',
        employeeId: '12',
        autoApprove: true,
      }).success,
    ).toBe(true);
  });

  it('rejects missing files when required and invalid MIME types', () => {
    expect(validateExpenseFiles([], true)).not.toBeNull();
    expect(validateExpenseFiles([], false)).toBeNull();

    const fakeFile = new File(['hello'], 'evil.txt', { type: 'text/plain' });
    expect(validateExpenseFiles([fakeFile], true)).not.toBeNull();

    const okFile = new File([new Uint8Array([1, 2, 3])], 'bill.jpg', { type: 'image/jpeg' });
    expect(validateExpenseFiles([okFile], true)).toBeNull();
  });
});
