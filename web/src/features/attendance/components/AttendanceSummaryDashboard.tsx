import { Box, Card, CardContent, Paper, Stack, Typography } from '@mui/material';
import { useMemo } from 'react';
import { type AttendanceRecord, type DayType } from '../api';
import { formatWorkDays, formatWorkHours } from '../schemas';

interface AttendanceSummaryDashboardProps {
  records: AttendanceRecord[];
  /** Tùy chọn: danh sách nhân viên để vẽ biểu đồ cột so sánh theo nhân viên (cho quản lý) */
  employeeBreakdown?: Array<{ id: number; name: string; code: string }>;
}

const DAY_TYPE_META: Record<DayType, { label: string; color: string }> = {
  WORK: { label: 'Đi làm', color: '#2e7d32' },
  LEAVE_PAID: { label: 'Phép có lương', color: '#0288d1' },
  HOLIDAY: { label: 'Nghỉ lễ', color: '#7b1fa2' },
  LEAVE_UNPAID: { label: 'Nghỉ không lương', color: '#ed6c02' },
  ABSENT: { label: 'Vắng mặt', color: '#d32f2f' },
};

const DAY_TYPE_ORDER: DayType[] = ['WORK', 'LEAVE_PAID', 'HOLIDAY', 'LEAVE_UNPAID', 'ABSENT'];

export function AttendanceSummaryDashboard({
  records,
  employeeBreakdown,
}: AttendanceSummaryDashboardProps) {
  const stats = useMemo(() => {
    let totalRegularMinutes = 0;
    let totalOvertimeMinutes = 0;
    let pendingCount = 0;
    let rejectedCount = 0;

    const counts: Record<DayType, number> = {
      WORK: 0,
      LEAVE_PAID: 0,
      HOLIDAY: 0,
      LEAVE_UNPAID: 0,
      ABSENT: 0,
    };

    for (const r of records) {
      if (r.status === 'PENDING') {
        pendingCount += 1;
        continue;
      }
      if (r.status === 'REJECTED') {
        rejectedCount += 1;
        continue;
      }
      counts[r.dayType] += 1;
      totalRegularMinutes += r.regularMinutes;
      totalOvertimeMinutes += r.overtimeMinutes;
    }

    const totalConfirmed = DAY_TYPE_ORDER.reduce((sum, k) => sum + counts[k], 0);
    return {
      totalRegularMinutes,
      totalOvertimeMinutes,
      pendingCount,
      rejectedCount,
      counts,
      totalConfirmed,
    };
  }, [records]);

  // Tính các cung tròn cho Donut Chart SVG
  const donutSegments = useMemo(() => {
    const radius = 56;
    const circumference = 2 * Math.PI * radius;
    if (stats.totalConfirmed === 0) return [];

    let offset = 0;
    return DAY_TYPE_ORDER.filter((type) => stats.counts[type] > 0).map((type) => {
      const fraction = stats.counts[type] / stats.totalConfirmed;
      const dash = fraction * circumference;
      const seg = {
        type,
        label: DAY_TYPE_META[type].label,
        color: DAY_TYPE_META[type].color,
        count: stats.counts[type],
        percent: Math.round(fraction * 100),
        dashArray: `${dash} ${circumference - dash}`,
        dashOffset: -offset,
      };
      offset += dash;
      return seg;
    });
  }, [stats]);

  // Biểu đồ cột ngang theo nhân viên (quản lý) hoặc theo tuần (cá nhân)
  const barRows = useMemo(() => {
    if (employeeBreakdown && employeeBreakdown.length > 0) {
      const byEmp = new Map<
        number,
        { workDays: number; otHours: number; leaveDays: number; absentDays: number }
      >();
      for (const r of records) {
        if (r.status !== 'CONFIRMED') continue;
        const cur = byEmp.get(r.employeeId) ?? {
          workDays: 0,
          otHours: 0,
          leaveDays: 0,
          absentDays: 0,
        };
        if (r.dayType === 'WORK') {
          cur.workDays += r.regularMinutes / 480;
          cur.otHours += r.overtimeMinutes / 60;
        } else if (r.dayType === 'LEAVE_PAID' || r.dayType === 'HOLIDAY') {
          cur.leaveDays += 1;
        } else {
          cur.absentDays += 1;
        }
        byEmp.set(r.employeeId, cur);
      }
      return employeeBreakdown.slice(0, 8).map((emp) => {
        const d = byEmp.get(emp.id) ?? { workDays: 0, otHours: 0, leaveDays: 0, absentDays: 0 };
        return {
          key: String(emp.id),
          label: emp.name,
          sublabel: emp.code,
          workDays: d.workDays,
          leaveDays: d.leaveDays,
          absentDays: d.absentDays,
          otHours: d.otHours,
        };
      });
    }

    // Chế độ cá nhân: gom theo tuần (1-7, 8-14, 15-21, 22-28, 29-31)
    const weeks = [
      { label: 'Tuần 1', range: 'Ngày 1–7', workDays: 0, leaveDays: 0, absentDays: 0, otHours: 0 },
      { label: 'Tuần 2', range: 'Ngày 8–14', workDays: 0, leaveDays: 0, absentDays: 0, otHours: 0 },
      { label: 'Tuần 3', range: 'Ngày 15–21', workDays: 0, leaveDays: 0, absentDays: 0, otHours: 0 },
      { label: 'Tuần 4', range: 'Ngày 22–28', workDays: 0, leaveDays: 0, absentDays: 0, otHours: 0 },
      { label: 'Tuần 5', range: 'Ngày 29–31', workDays: 0, leaveDays: 0, absentDays: 0, otHours: 0 },
    ];
    for (const r of records) {
      if (r.status !== 'CONFIRMED') continue;
      const day = Number(r.workDate.slice(8, 10));
      const idx = Math.min(4, Math.floor((day - 1) / 7));
      if (r.dayType === 'WORK') {
        weeks[idx].workDays += r.regularMinutes / 480;
        weeks[idx].otHours += r.overtimeMinutes / 60;
      } else if (r.dayType === 'LEAVE_PAID' || r.dayType === 'HOLIDAY') {
        weeks[idx].leaveDays += 1;
      } else {
        weeks[idx].absentDays += 1;
      }
    }
    return weeks.map((w, i) => ({
      key: `w${i}`,
      label: w.label,
      sublabel: w.range,
      workDays: w.workDays,
      leaveDays: w.leaveDays,
      absentDays: w.absentDays,
      otHours: w.otHours,
    }));
  }, [records, employeeBreakdown]);

  const maxBarTotal = useMemo(() => {
    const m = Math.max(...barRows.map((r) => r.workDays + r.leaveDays + r.absentDays), 1);
    return m;
  }, [barRows]);

  const kpiCards = [
    {
      title: 'Tổng công chuẩn',
      value: `${formatWorkDays(stats.totalRegularMinutes)} công`,
      sub: `${stats.counts.WORK} ngày đi làm`,
      color: '#1976d2',
      bg: 'rgba(25, 118, 210, 0.06)',
    },
    {
      title: 'Giờ làm thêm (OT)',
      value: formatWorkHours(stats.totalOvertimeMinutes),
      sub: `${stats.totalOvertimeMinutes} phút tăng ca`,
      color: '#6a1b9a',
      bg: 'rgba(106, 27, 154, 0.06)',
    },
    {
      title: 'Phép & Nghỉ lễ',
      value: `${stats.counts.LEAVE_PAID + stats.counts.HOLIDAY} ngày`,
      sub: `${stats.counts.LEAVE_PAID} phép · ${stats.counts.HOLIDAY} lễ`,
      color: '#0288d1',
      bg: 'rgba(2, 136, 209, 0.06)',
    },
    {
      title: 'Vắng & Không lương',
      value: `${stats.counts.ABSENT + stats.counts.LEAVE_UNPAID} ngày`,
      sub: `${stats.counts.ABSENT} vắng · ${stats.counts.LEAVE_UNPAID} nghỉ KL`,
      color: '#d32f2f',
      bg: 'rgba(211, 47, 47, 0.06)',
    },
    {
      title: 'Chờ duyệt bổ sung',
      value: `${stats.pendingCount}`,
      sub: stats.rejectedCount > 0 ? `${stats.rejectedCount} từ chối` : 'Yêu cầu bổ sung công',
      color: '#ed6c02',
      bg: 'rgba(237, 108, 2, 0.06)',
    },
  ];

  return (
    <Stack spacing={2}>
      {/* Các thẻ KPI */}
      <Box
        sx={{
          display: 'grid',
          gridTemplateColumns: {
            xs: 'repeat(2, 1fr)',
            sm: 'repeat(3, 1fr)',
            lg: 'repeat(5, 1fr)',
          },
          gap: 1.5,
        }}
      >
        {kpiCards.map((card) => (
          <Card
            key={card.title}
            variant="outlined"
            sx={{
              borderLeft: '4px solid',
              borderLeftColor: card.color,
              bgcolor: card.bg,
            }}
          >
            <CardContent sx={{ py: 1.5, px: 2, '&:last-child': { pb: 1.5 } }}>
              <Typography variant="caption" color="text.secondary" sx={{ fontWeight: 600 }}>
                {card.title}
              </Typography>
              <Typography variant="h6" sx={{ fontWeight: 700, color: card.color, mt: 0.25 }}>
                {card.value}
              </Typography>
              <Typography variant="caption" color="text.secondary">
                {card.sub}
              </Typography>
            </CardContent>
          </Card>
        ))}
      </Box>

      {/* Biểu đồ Donut cơ cấu ngày + Biểu đồ cột phân bổ */}
      <Box
        sx={{
          display: 'grid',
          gridTemplateColumns: { xs: '1fr', md: '1fr 1.4fr' },
          gap: 2,
        }}
      >
        <Paper variant="outlined" sx={{ p: 2 }}>
          <Typography variant="subtitle2" sx={{ fontWeight: 700, mb: 1.5 }}>
            Cơ cấu công, phép &amp; vắng mặt
          </Typography>
          <Stack
            direction={{ xs: 'column', sm: 'row' }}
            spacing={2.5}
            sx={{ alignItems: 'center' }}
          >
            <Box sx={{ position: 'relative', width: 140, height: 140, flexShrink: 0 }}>
              <svg width="140" height="140" viewBox="0 0 140 140">
                <circle
                  cx="70"
                  cy="70"
                  r="56"
                  fill="none"
                  stroke="#e0e0e0"
                  strokeWidth="16"
                />
                {donutSegments.map((seg) => (
                  <circle
                    key={seg.type}
                    cx="70"
                    cy="70"
                    r="56"
                    fill="none"
                    stroke={seg.color}
                    strokeWidth="16"
                    strokeDasharray={seg.dashArray}
                    strokeDashoffset={seg.dashOffset}
                    transform="rotate(-90 70 70)"
                  />
                ))}
              </svg>
              <Box
                sx={{
                  position: 'absolute',
                  inset: 0,
                  display: 'flex',
                  flexDirection: 'column',
                  alignItems: 'center',
                  justifyContent: 'center',
                }}
              >
                <Typography variant="h6" sx={{ fontWeight: 700, lineHeight: 1.1 }}>
                  {stats.totalConfirmed}
                </Typography>
                <Typography variant="caption" color="text.secondary">
                  lượt công
                </Typography>
              </Box>
            </Box>

            <Stack spacing={1} sx={{ flexGrow: 1, width: '100%' }}>
              {DAY_TYPE_ORDER.map((type) => {
                const count = stats.counts[type];
                const pct =
                  stats.totalConfirmed > 0 ? Math.round((count / stats.totalConfirmed) * 100) : 0;
                return (
                  <Stack
                    key={type}
                    direction="row"
                    spacing={1}
                    sx={{ alignItems: 'center', justifyContent: 'space-between' }}
                  >
                    <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                      <Box
                        sx={{
                          width: 10,
                          height: 10,
                          borderRadius: '50%',
                          bgcolor: DAY_TYPE_META[type].color,
                          flexShrink: 0,
                        }}
                      />
                      <Typography variant="body2">{DAY_TYPE_META[type].label}</Typography>
                    </Stack>
                    <Typography variant="body2" sx={{ fontWeight: 600 }}>
                      {count} ({pct}%)
                    </Typography>
                  </Stack>
                );
              })}
            </Stack>
          </Stack>
        </Paper>

        <Paper variant="outlined" sx={{ p: 2 }}>
          <Stack
            direction="row"
            sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 1.5 }}
          >
            <Typography variant="subtitle2" sx={{ fontWeight: 700 }}>
              {employeeBreakdown && employeeBreakdown.length > 0
                ? 'Biểu đồ công & vắng theo nhân viên'
                : 'Phân bổ công theo tuần trong tháng'}
            </Typography>
            <Stack direction="row" spacing={1.5}>
              <Stack direction="row" spacing={0.5} sx={{ alignItems: 'center' }}>
                <Box sx={{ width: 8, height: 8, borderRadius: 0.5, bgcolor: '#2e7d32' }} />
                <Typography variant="caption" color="text.secondary">
                  Công
                </Typography>
              </Stack>
              <Stack direction="row" spacing={0.5} sx={{ alignItems: 'center' }}>
                <Box sx={{ width: 8, height: 8, borderRadius: 0.5, bgcolor: '#0288d1' }} />
                <Typography variant="caption" color="text.secondary">
                  Phép/Lễ
                </Typography>
              </Stack>
              <Stack direction="row" spacing={0.5} sx={{ alignItems: 'center' }}>
                <Box sx={{ width: 8, height: 8, borderRadius: 0.5, bgcolor: '#d32f2f' }} />
                <Typography variant="caption" color="text.secondary">
                  Vắng/KL
                </Typography>
              </Stack>
            </Stack>
          </Stack>

          <Stack spacing={1.25}>
            {barRows.map((row) => {
              const workPct = (row.workDays / maxBarTotal) * 100;
              const leavePct = (row.leaveDays / maxBarTotal) * 100;
              const absentPct = (row.absentDays / maxBarTotal) * 100;
              return (
                <Box key={row.key}>
                  <Stack
                    direction="row"
                    sx={{ justifyContent: 'space-between', alignItems: 'baseline', mb: 0.25 }}
                  >
                    <Typography variant="body2" sx={{ fontWeight: 500 }}>
                      {row.label}{' '}
                      <Typography component="span" variant="caption" color="text.secondary">
                        ({row.sublabel})
                      </Typography>
                    </Typography>
                    <Typography variant="caption" color="text.secondary">
                      <strong>
                        {row.workDays.toLocaleString('vi-VN', { maximumFractionDigits: 2 })} công
                      </strong>
                      {row.otHours > 0
                        ? ` · +${row.otHours.toLocaleString('vi-VN', { maximumFractionDigits: 1 })}h OT`
                        : ''}
                      {row.leaveDays > 0 ? ` · ${row.leaveDays} phép` : ''}
                      {row.absentDays > 0 ? ` · ${row.absentDays} vắng` : ''}
                    </Typography>
                  </Stack>
                  <Box
                    sx={{
                      height: 10,
                      borderRadius: 5,
                      bgcolor: 'action.hover',
                      overflow: 'hidden',
                      display: 'flex',
                    }}
                  >
                    {workPct > 0 && (
                      <Box sx={{ width: `${workPct}%`, bgcolor: '#2e7d32', transition: 'width 0.3s' }} />
                    )}
                    {leavePct > 0 && (
                      <Box sx={{ width: `${leavePct}%`, bgcolor: '#0288d1', transition: 'width 0.3s' }} />
                    )}
                    {absentPct > 0 && (
                      <Box sx={{ width: `${absentPct}%`, bgcolor: '#d32f2f', transition: 'width 0.3s' }} />
                    )}
                  </Box>
                </Box>
              );
            })}
          </Stack>
        </Paper>
      </Box>
    </Stack>
  );
}
