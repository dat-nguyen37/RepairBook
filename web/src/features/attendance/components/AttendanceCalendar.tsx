import { Box, Button, Chip, Paper, Stack, Tooltip, Typography } from '@mui/material';
import dayjs from 'dayjs';
import { useMemo } from 'react';
import {
  ATTENDANCE_STATUS_LABEL,
  DAY_TYPE_LABEL,
  DAY_TYPE_SHORT,
  type AttendanceRecord,
  type DayType,
} from '../api';
import { formatWorkDays, formatWorkHours } from '../schemas';

interface AttendanceCalendarProps {
  /** Định dạng YYYY-MM */
  month: string;
  onMonthChange: (nextMonth: string) => void;
  records: AttendanceRecord[];
  /** Chế độ single (1 nhân viên) hiển thị giờ vào/ra từng ngày; chế độ group (tất cả nhân viên) hiển thị thẻ tổng hợp theo ngày */
  mode: 'single' | 'group';
  onDayClick?: (workDate: string, record: AttendanceRecord | null) => void;
}

const WEEKDAYS = ['Thứ 2', 'Thứ 3', 'Thứ 4', 'Thứ 5', 'Thứ 6', 'Thứ 7', 'CN'];

const DAY_TYPE_COLORS: Record<DayType, { bg: string; border: string; text: string }> = {
  WORK: { bg: '#e8f5e9', border: '#66bb6a', text: '#1b5e20' },
  LEAVE_PAID: { bg: '#e1f5fe', border: '#29b6f6', text: '#01579b' },
  HOLIDAY: { bg: '#f3e5f5', border: '#ab47bc', text: '#4a148c' },
  LEAVE_UNPAID: { bg: '#fff3e0', border: '#ffa726', text: '#e65100' },
  ABSENT: { bg: '#ffebee', border: '#ef5350', text: '#b71c1c' },
};

export function AttendanceCalendar({
  month,
  onMonthChange,
  records,
  mode,
  onDayClick,
}: AttendanceCalendarProps) {
  const firstDay = dayjs(`${month}-01`);
  const daysInMonth = firstDay.daysInMonth();
  const todayStr = dayjs().format('YYYY-MM-DD');

  // Thứ 2 = 0 ... Chủ nhật = 6
  const startOffset = (firstDay.day() + 6) % 7;

  const recordsByDate = useMemo(() => {
    const map = new Map<string, AttendanceRecord[]>();
    for (const rec of records) {
      const list = map.get(rec.workDate) ?? [];
      list.push(rec);
      map.set(rec.workDate, list);
    }
    return map;
  }, [records]);

  const cells = useMemo(() => {
    const list: Array<{ day: number | null; workDate: string | null }> = [];
    for (let i = 0; i < startOffset; i += 1) {
      list.push({ day: null, workDate: null });
    }
    for (let d = 1; d <= daysInMonth; d += 1) {
      list.push({
        day: d,
        workDate: `${month}-${String(d).padStart(2, '0')}`,
      });
    }
    while (list.length % 7 !== 0) {
      list.push({ day: null, workDate: null });
    }
    return list;
  }, [month, startOffset, daysInMonth]);

  const goPrev = () => onMonthChange(firstDay.subtract(1, 'month').format('YYYY-MM'));
  const goNext = () => onMonthChange(firstDay.add(1, 'month').format('YYYY-MM'));
  const goToday = () => onMonthChange(dayjs().format('YYYY-MM'));

  return (
    <Paper variant="outlined" sx={{ p: 2 }}>
      {/* Thanh tiêu đề tờ lịch */}
      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={1.5}
        sx={{ justifyContent: 'space-between', alignItems: { sm: 'center' }, mb: 2 }}
      >
        <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
          <Button size="small" variant="outlined" onClick={goPrev}>
            ‹ Trước
          </Button>
          <Typography variant="h6" sx={{ fontWeight: 700, minWidth: 165, textAlign: 'center' }}>
            Tháng {firstDay.format('MM / YYYY')}
          </Typography>
          <Button size="small" variant="outlined" onClick={goNext}>
            Sau ›
          </Button>
          <Button size="small" onClick={goToday}>
            Hôm nay
          </Button>
        </Stack>

        <Stack direction="row" spacing={1} sx={{ flexWrap: 'wrap', gap: 0.5 }}>
          <Chip size="small" label="Đi làm" sx={{ bgcolor: '#e8f5e9', color: '#1b5e20' }} />
          <Chip size="small" label="Phép" sx={{ bgcolor: '#e1f5fe', color: '#01579b' }} />
          <Chip size="small" label="Lễ" sx={{ bgcolor: '#f3e5f5', color: '#4a148c' }} />
          <Chip size="small" label="Vắng / KL" sx={{ bgcolor: '#ffebee', color: '#b71c1c' }} />
          <Chip size="small" label="Chờ duyệt" color="warning" variant="outlined" />
        </Stack>
      </Stack>

      {/* Tiêu đề các thứ trong tuần */}
      <Box
        sx={{
          display: 'grid',
          gridTemplateColumns: 'repeat(7, minmax(0, 1fr))',
          gap: 1,
          mb: 1,
        }}
      >
        {WEEKDAYS.map((dayName, idx) => (
          <Box
            key={dayName}
            sx={{
              textAlign: 'center',
              py: 0.75,
              borderRadius: 1,
              bgcolor: idx >= 5 ? 'rgba(211, 47, 47, 0.06)' : 'action.hover',
              fontWeight: 700,
              fontSize: '0.8rem',
              color: idx >= 5 ? 'error.main' : 'text.secondary',
            }}
          >
            {dayName}
          </Box>
        ))}
      </Box>

      {/* Lưới ô ngày */}
      <Box
        sx={{
          display: 'grid',
          gridTemplateColumns: 'repeat(7, minmax(0, 1fr))',
          gap: 1,
        }}
      >
        {cells.map((cell, index) => {
          if (!cell.day || !cell.workDate) {
            return (
              <Box
                key={`empty-${index}`}
                sx={{
                  minHeight: { xs: 78, sm: 102 },
                  borderRadius: 1.5,
                  bgcolor: 'action.hover',
                  opacity: 0.35,
                }}
              />
            );
          }

          const workDate = cell.workDate;
          const dayRecords = recordsByDate.get(workDate) ?? [];
          const isToday = workDate === todayStr;
          const isWeekend = index % 7 >= 5;

          if (mode === 'single') {
            const rec = dayRecords[0] ?? null;
            const palette = rec ? DAY_TYPE_COLORS[rec.dayType] : null;
            const isPending = rec?.status === 'PENDING';
            const isRejected = rec?.status === 'REJECTED';

            return (
              <Tooltip
                key={workDate}
                title={
                  rec
                    ? `${DAY_TYPE_LABEL[rec.dayType]} · ${ATTENDANCE_STATUS_LABEL[rec.status]}${
                        rec.note ? ` · ${rec.note}` : ''
                      }`
                    : onDayClick
                      ? 'Bấm để ghi / bổ sung công'
                      : ''
                }
              >
                <Box
                  onClick={() => onDayClick?.(workDate, rec)}
                  sx={{
                    minHeight: { xs: 78, sm: 102 },
                    p: 1,
                    borderRadius: 1.5,
                    border: isToday ? '2px solid' : '1px solid',
                    borderColor: isToday
                      ? 'primary.main'
                      : isPending
                        ? 'warning.main'
                        : isRejected
                          ? 'error.main'
                          : palette
                            ? palette.border
                            : 'divider',
                    bgcolor: isPending
                      ? 'rgba(237, 108, 2, 0.08)'
                      : isRejected
                        ? 'rgba(211, 47, 47, 0.06)'
                        : palette
                          ? palette.bg
                          : isWeekend
                            ? 'rgba(0, 0, 0, 0.02)'
                            : 'background.paper',
                    cursor: onDayClick ? 'pointer' : 'default',
                    display: 'flex',
                    flexDirection: 'column',
                    justifyContent: 'space-between',
                    transition: 'transform 0.12s, box-shadow 0.12s',
                    '&:hover': onDayClick
                      ? { boxShadow: 2, transform: 'translateY(-1px)' }
                      : undefined,
                  }}
                >
                  <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center' }}>
                    <Typography
                      variant="body2"
                      sx={{
                        fontWeight: isToday ? 800 : 700,
                        color: isToday
                          ? 'primary.main'
                          : isWeekend
                            ? 'error.main'
                            : 'text.primary',
                      }}
                    >
                      {cell.day}
                    </Typography>
                    {rec && rec.overtimeMinutes > 0 && (
                      <Chip
                        size="small"
                        label={`+${formatWorkHours(rec.overtimeMinutes)}`}
                        sx={{
                          height: 18,
                          fontSize: '0.65rem',
                          bgcolor: '#6a1b9a',
                          color: '#fff',
                          '& .MuiChip-label': { px: 0.75 },
                        }}
                      />
                    )}
                  </Stack>

                  {rec ? (
                    <Box sx={{ mt: 0.5 }}>
                      <Typography
                        variant="caption"
                        sx={{
                          display: 'block',
                          fontWeight: 700,
                          color: isPending
                            ? 'warning.dark'
                            : isRejected
                              ? 'error.dark'
                              : palette?.text,
                          lineHeight: 1.2,
                        }}
                      >
                        {rec.dayType === 'WORK'
                          ? `${formatWorkDays(rec.regularMinutes)} công`
                          : DAY_TYPE_SHORT[rec.dayType]}
                        {isPending ? ' (Chờ)' : isRejected ? ' (Từ chối)' : ''}
                      </Typography>
                      {rec.dayType === 'WORK' && rec.checkInAt && (
                        <Typography
                          variant="caption"
                          color="text.secondary"
                          sx={{ display: 'block', fontSize: '0.7rem', mt: 0.25 }}
                        >
                          {dayjs(rec.checkInAt).format('HH:mm')}–
                          {rec.checkOutAt ? dayjs(rec.checkOutAt).format('HH:mm') : '...'}
                        </Typography>
                      )}
                    </Box>
                  ) : (
                    <Typography variant="caption" color="text.disabled" sx={{ fontSize: '0.7rem' }}>
                      {isToday ? 'Hôm nay' : ''}
                    </Typography>
                  )}
                </Box>
              </Tooltip>
            );
          }

          // Chế độ group (quản lý xem toàn đội theo ngày)
          let workCount = 0;
          let leaveCount = 0;
          let absentCount = 0;
          let pendingCount = 0;
          let otCount = 0;

          for (const r of dayRecords) {
            if (r.status === 'PENDING') {
              pendingCount += 1;
            } else if (r.status === 'CONFIRMED') {
              if (r.dayType === 'WORK') {
                workCount += 1;
                if (r.overtimeMinutes > 0) otCount += 1;
              } else if (r.dayType === 'LEAVE_PAID' || r.dayType === 'HOLIDAY') {
                leaveCount += 1;
              } else {
                absentCount += 1;
              }
            }
          }

          return (
            <Box
              key={workDate}
              onClick={() => onDayClick?.(workDate, null)}
              sx={{
                minHeight: { xs: 84, sm: 108 },
                p: 1,
                borderRadius: 1.5,
                border: isToday ? '2px solid' : '1px solid',
                borderColor: isToday ? 'primary.main' : 'divider',
                bgcolor: isWeekend ? 'rgba(0, 0, 0, 0.02)' : 'background.paper',
                cursor: onDayClick ? 'pointer' : 'default',
                display: 'flex',
                flexDirection: 'column',
                justifyContent: 'space-between',
                '&:hover': onDayClick ? { boxShadow: 2, borderColor: 'primary.light' } : undefined,
              }}
            >
              <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center' }}>
                <Typography
                  variant="body2"
                  sx={{
                    fontWeight: isToday ? 800 : 700,
                    color: isToday ? 'primary.main' : isWeekend ? 'error.main' : 'text.primary',
                  }}
                >
                  {cell.day}
                </Typography>
                {dayRecords.length > 0 && (
                  <Typography variant="caption" color="text.secondary" sx={{ fontSize: '0.68rem' }}>
                    {dayRecords.length} NV
                  </Typography>
                )}
              </Stack>

              <Stack spacing={0.4} sx={{ mt: 0.5 }}>
                {workCount > 0 && (
                  <Box
                    sx={{
                      px: 0.75,
                      py: 0.15,
                      borderRadius: 0.75,
                      bgcolor: '#e8f5e9',
                      color: '#1b5e20',
                      fontSize: '0.7rem',
                      fontWeight: 600,
                    }}
                  >
                    {workCount} đi làm{otCount > 0 ? ` (${otCount} OT)` : ''}
                  </Box>
                )}
                {leaveCount > 0 && (
                  <Box
                    sx={{
                      px: 0.75,
                      py: 0.15,
                      borderRadius: 0.75,
                      bgcolor: '#e1f5fe',
                      color: '#01579b',
                      fontSize: '0.7rem',
                      fontWeight: 600,
                    }}
                  >
                    {leaveCount} phép/lễ
                  </Box>
                )}
                {absentCount > 0 && (
                  <Box
                    sx={{
                      px: 0.75,
                      py: 0.15,
                      borderRadius: 0.75,
                      bgcolor: '#ffebee',
                      color: '#b71c1c',
                      fontSize: '0.7rem',
                      fontWeight: 600,
                    }}
                  >
                    {absentCount} vắng/KL
                  </Box>
                )}
                {pendingCount > 0 && (
                  <Box
                    sx={{
                      px: 0.75,
                      py: 0.15,
                      borderRadius: 0.75,
                      bgcolor: '#fff3e0',
                      color: '#e65100',
                      fontSize: '0.7rem',
                      fontWeight: 600,
                    }}
                  >
                    {pendingCount} chờ duyệt
                  </Box>
                )}
              </Stack>
            </Box>
          );
        })}
      </Box>
    </Paper>
  );
}
