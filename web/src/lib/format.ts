import dayjs from 'dayjs';

const numberFormatter = new Intl.NumberFormat('vi-VN', {
  maximumFractionDigits: 0,
});

/**
 * Định dạng số tiền đơn vị đồng theo chuẩn tiếng Việt: "1.234.000 ₫".
 */
export function formatMoney(amount: number | null | undefined): string {
  if (amount === null || amount === undefined || Number.isNaN(amount)) {
    return '—';
  }
  const rounded = Math.round(amount);
  const formattedNumber = numberFormatter.format(rounded);
  return `${formattedNumber} ₫`;
}

/**
 * Định dạng ngày theo chuẩn dd/MM/yyyy.
 */
export function formatDate(value: string | Date | number | null | undefined): string {
  if (value === null || value === undefined || value === '') {
    return '—';
  }
  const parsed = dayjs(value);
  if (!parsed.isValid()) {
    return '—';
  }
  return parsed.format('DD/MM/YYYY');
}
