import Ionicons from '@expo/vector-icons/Ionicons';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  ActivityIndicator,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import WorkspaceHeader from '../../components/common/WorkspaceHeader';
import {
  formatDisplayDate,
  localTodayIso,
  parseIsoDate,
} from '../../components/expenses/expenseFormat';
import { fonts } from '../../constants/theme';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import { getAttendanceCalendar } from '../../services/api/attendanceService';
import type { AttendanceCalendar, MobileAttendance } from '../../types/attendance.types';

type Props = NativeStackScreenProps<AppStackParamList, 'AttendanceCalendar'>;

const MONTH_NAMES = [
  'January',
  'February',
  'March',
  'April',
  'May',
  'June',
  'July',
  'August',
  'September',
  'October',
  'November',
  'December',
];

const WEEKDAY_LABELS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
const WEEKDAY_LONG = [
  'Sunday',
  'Monday',
  'Tuesday',
  'Wednesday',
  'Thursday',
  'Friday',
  'Saturday',
];

type Tone = 'completed' | 'on_duty' | 'partial' | 'absent' | 'leave' | 'none';

interface TonePalette {
  background: string;
  border: string;
  text: string;
  dot: string;
}

const TONES: Record<Tone, TonePalette> = {
  completed: {
    background: '#DCFCE7',
    border: '#DCFCE7',
    text: '#15803D',
    dot: '#16A34A',
  },
  on_duty: {
    background: '#DBEAFE',
    border: '#BFDBFE',
    text: '#1D4ED8',
    dot: '#1D4ED8',
  },
  partial: {
    background: '#FEF3C7',
    border: '#FDE68A',
    text: '#B45309',
    dot: '#D97706',
  },
  absent: {
    background: '#FDECEC',
    border: '#F3B4B7',
    text: '#B3141A',
    dot: '#D71920',
  },
  leave: {
    background: '#FEF3C7',
    border: '#FDE68A',
    text: '#B45309',
    dot: '#D97706',
  },
  none: {
    background: 'transparent',
    border: 'transparent',
    text: '#1E293B',
    dot: 'transparent',
  },
};

const FALLBACK_TONE_LABEL: Record<Tone, string> = {
  completed: 'Completed',
  on_duty: 'On duty',
  partial: 'Partial day',
  absent: 'Absent',
  leave: 'Leave',
  none: 'Not started',
};

const LEGEND: { label: string; dot: string }[] = [
  { label: 'Completed', dot: TONES.completed.dot },
  { label: 'On duty', dot: TONES.on_duty.dot },
  { label: 'Absent / Leave', dot: TONES.absent.dot },
  { label: 'No record', dot: '#CBD5E1' },
];

interface CalendarDay {
  day: number;
  dateKey: string;
  record: MobileAttendance | null;
}

interface CalendarCell {
  key: string;
  day: CalendarDay | null;
}

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'Attendance calendar could not be loaded.';
}

function currentMonthKey(): string {
  const now = new Date();
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`;
}

function shiftMonth(month: string, delta: number): string {
  const match = /^(\d{4})-(\d{2})$/.exec(month);
  if (!match) {
    return month;
  }
  const year = Number(match[1]);
  const monthIndex = Number(match[2]) - 1 + delta;
  const next = new Date(year, monthIndex, 1);
  return `${next.getFullYear()}-${String(next.getMonth() + 1).padStart(2, '0')}`;
}

function monthLabel(month: string): string {
  const match = /^(\d{4})-(\d{2})$/.exec(month);
  if (!match) {
    return month;
  }
  const name = MONTH_NAMES[Number(match[2]) - 1] ?? '';
  return `${name} ${match[1]}`.trim();
}

function dateKeyFor(year: number, month: number, day: number): string {
  return `${year}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
}

function formatLongDate(iso: string): string {
  const parts = parseIsoDate(iso);
  const display = formatDisplayDate(iso) || iso;
  if (!parts) {
    return display;
  }
  const weekday = WEEKDAY_LONG[new Date(parts.year, parts.month - 1, parts.day).getDay()] ?? '';
  return weekday ? `${weekday}, ${display}` : display;
}

function toneForState(state: string | null | undefined): Tone {
  const value = (state ?? '').trim().toLowerCase();
  if (!value) {
    return 'none';
  }
  if (
    value === 'completed' ||
    value === 'present' ||
    value === 'full_day' ||
    value === 'fullday'
  ) {
    return 'completed';
  }
  if (
    value === 'on_duty' ||
    value === 'onduty' ||
    value === 'in_progress' ||
    value === 'open'
  ) {
    return 'on_duty';
  }
  if (value === 'partial' || value === 'half_day' || value === 'halfday') {
    return 'partial';
  }
  if (value.includes('absent')) {
    return 'absent';
  }
  if (value.includes('leave') || value === 'holiday') {
    return 'leave';
  }
  return 'none';
}

export default function AttendanceCalendarScreen({ navigation }: Props) {
  const currentMonth = currentMonthKey();
  const todayKey = localTodayIso();

  const [month, setMonth] = useState(currentMonth);
  const [data, setData] = useState<AttendanceCalendar | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [selectedDate, setSelectedDate] = useState<string | null>(() => localTodayIso());
  const requestIdRef = useRef(0);

  const load = useCallback(async (targetMonth: string) => {
    const requestId = ++requestIdRef.current;
    setLoading(true);
    setError(null);
    try {
      const calendar = await getAttendanceCalendar(targetMonth);
      if (requestId !== requestIdRef.current) {
        return;
      }
      setData(calendar);
    } catch (loadError) {
      if (requestId !== requestIdRef.current) {
        return;
      }
      setData(null);
      setError(messageFor(loadError));
    } finally {
      if (requestId === requestIdRef.current) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    void load(month);
  }, [load, month]);

  const records = useMemo(() => data?.records ?? [], [data]);

  const recordsByDate = useMemo(() => {
    const map = new Map<string, MobileAttendance>();
    for (const record of records) {
      const raw = typeof record.date === 'string' ? record.date.trim() : '';
      if (!raw) {
        continue;
      }
      const key = raw.slice(0, 10);
      if (!map.has(key)) {
        map.set(key, record);
      }
    }
    return map;
  }, [records]);

  const summary = useMemo(() => {
    let completed = 0;
    let onDuty = 0;
    let absentOrLeave = 0;
    for (const record of records) {
      const tone = toneForState(record.state);
      if (tone === 'completed') {
        completed += 1;
      } else if (tone === 'on_duty' || tone === 'partial') {
        onDuty += 1;
      } else if (tone === 'absent' || tone === 'leave') {
        absentOrLeave += 1;
      }
    }
    return { completed, onDuty, absentOrLeave, total: records.length };
  }, [records]);

  const weeks = useMemo(() => {
    const match = /^(\d{4})-(\d{2})$/.exec(month);
    const year = match ? Number(match[1]) : new Date().getFullYear();
    const monthNumber = match ? Number(match[2]) : new Date().getMonth() + 1;
    const firstWeekday = new Date(year, monthNumber - 1, 1).getDay();
    const leading = (firstWeekday + 6) % 7;
    const daysInMonth = new Date(year, monthNumber, 0).getDate();
    const cells: CalendarCell[] = [];

    for (let index = 0; index < leading; index += 1) {
      cells.push({ key: `blank-start-${index}`, day: null });
    }
    for (let day = 1; day <= daysInMonth; day += 1) {
      const dateKey = dateKeyFor(year, monthNumber, day);
      cells.push({
        key: dateKey,
        day: { day, dateKey, record: recordsByDate.get(dateKey) ?? null },
      });
    }
    const remainder = cells.length % 7;
    if (remainder !== 0) {
      for (let index = 0; index < 7 - remainder; index += 1) {
        cells.push({ key: `blank-end-${index}`, day: null });
      }
    }

    const rows: CalendarCell[][] = [];
    for (let index = 0; index < cells.length; index += 7) {
      rows.push(cells.slice(index, index + 7));
    }
    return rows;
  }, [month, recordsByDate]);

  const canGoNext = month < currentMonth;

  const changeMonth = (delta: number) => {
    const next = shiftMonth(month, delta);
    if (delta > 0 && next > currentMonth) {
      return;
    }
    setMonth(next);
    setSelectedDate(next === currentMonth ? todayKey : null);
  };

  const selectedRecord = selectedDate ? recordsByDate.get(selectedDate) ?? null : null;
  const selectedTone = toneForState(selectedRecord?.state);
  const selectedPalette = TONES[selectedTone];
  const selectedStatusLabel = selectedRecord
    ? selectedRecord.statusLabel?.trim() || FALLBACK_TONE_LABEL[selectedTone]
    : '';
  const selectedMeta = selectedRecord
    ? [selectedRecord.unitName, selectedRecord.squadName, selectedRecord.territoryName]
        .map((value) => (value ?? '').trim())
        .filter(Boolean)
        .join(' · ')
    : '';

  const renderDetail = () => {
    if (!selectedDate) {
      return (
        <View style={styles.detailHint}>
          <Ionicons name="calendar-outline" size={18} color="#94A3B8" />
          <Text allowFontScaling={false} style={styles.detailHintText}>
            Tap a date on the calendar to view attendance details.
          </Text>
        </View>
      );
    }

    return (
      <>
        <View style={styles.detailHeader}>
          <View style={styles.detailDateWrap}>
            <Text allowFontScaling={false} style={styles.detailDate}>
              {formatLongDate(selectedDate)}
            </Text>
            {selectedDate === todayKey ? (
              <View style={styles.todayBadge}>
                <Text allowFontScaling={false} style={styles.todayBadgeText}>
                  Today
                </Text>
              </View>
            ) : null}
          </View>
          {selectedRecord ? (
            <View
              style={[
                styles.statusPill,
                {
                  backgroundColor:
                    selectedTone === 'none' ? '#EEF2F6' : selectedPalette.background,
                  borderColor:
                    selectedTone === 'none' ? '#E2E8F0' : selectedPalette.border,
                },
              ]}
            >
              <View
                style={[
                  styles.statusDot,
                  {
                    backgroundColor:
                      selectedTone === 'none' ? '#94A3B8' : selectedPalette.dot,
                  },
                ]}
              />
              <Text
                allowFontScaling={false}
                style={[
                  styles.statusText,
                  { color: selectedTone === 'none' ? '#475569' : selectedPalette.text },
                ]}
              >
                {selectedStatusLabel}
              </Text>
            </View>
          ) : null}
        </View>

        {selectedRecord ? (
          <>
            <View style={styles.statsRow}>
              <View style={styles.statBox}>
                <Text allowFontScaling={false} style={styles.statLabel}>
                  IN
                </Text>
                <Text allowFontScaling={false} style={styles.statValue}>
                  {selectedRecord.startedAtLabel || '—'}
                </Text>
              </View>
              <View style={styles.statBox}>
                <Text allowFontScaling={false} style={styles.statLabel}>
                  OUT
                </Text>
                <Text allowFontScaling={false} style={styles.statValue}>
                  {selectedRecord.endedAtLabel || '—'}
                </Text>
              </View>
              <View style={styles.statBox}>
                <Text allowFontScaling={false} style={styles.statLabel}>
                  DURATION
                </Text>
                <Text allowFontScaling={false} style={styles.statValue}>
                  {selectedRecord.duration || '00:00'}
                </Text>
              </View>
            </View>
            {selectedMeta ? (
              <Text allowFontScaling={false} style={styles.detailMeta}>
                {selectedMeta}
              </Text>
            ) : null}
          </>
        ) : (
          <View style={styles.noRecordBox}>
            <Ionicons name="calendar-clear-outline" size={18} color="#94A3B8" />
            <Text allowFontScaling={false} style={styles.noRecordText}>
              No attendance recorded
            </Text>
          </View>
        )}
      </>
    );
  };

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <WorkspaceHeader title="Attendance Calendar" onBack={() => navigation.goBack()} />
      <ScrollView
        contentContainerStyle={styles.content}
        showsVerticalScrollIndicator={false}
      >
        <View style={styles.monthBar}>
          <Pressable
            onPress={() => changeMonth(-1)}
            accessibilityRole="button"
            accessibilityLabel="Previous month"
            testID="calendar-prev-month"
            style={({ pressed }) => [
              styles.monthButton,
              pressed ? styles.monthButtonPressed : null,
            ]}
          >
            <Ionicons name="chevron-back" size={18} color="#0F172A" />
          </Pressable>
          <Text allowFontScaling={false} style={styles.monthLabel}>
            {monthLabel(month)}
          </Text>
          <Pressable
            onPress={() => changeMonth(1)}
            disabled={!canGoNext}
            accessibilityRole="button"
            accessibilityLabel="Next month"
            accessibilityState={{ disabled: !canGoNext }}
            testID="calendar-next-month"
            style={({ pressed }) => [
              styles.monthButton,
              !canGoNext ? styles.monthButtonDisabled : null,
              pressed && canGoNext ? styles.monthButtonPressed : null,
            ]}
          >
            <Ionicons
              name="chevron-forward"
              size={18}
              color={canGoNext ? '#0F172A' : '#CBD5E1'}
            />
          </Pressable>
        </View>

        {loading ? (
          <View style={styles.stateCard}>
            <ActivityIndicator size="small" color="#D71920" />
            <Text allowFontScaling={false} style={styles.loadingText}>
              Loading calendar...
            </Text>
          </View>
        ) : error ? (
          <View style={styles.stateCard}>
            <View style={styles.errorIcon}>
              <Ionicons name="alert-circle-outline" size={26} color="#B3141A" />
            </View>
            <Text allowFontScaling={false} style={styles.errorText}>
              {error}
            </Text>
            <Pressable
              onPress={() => {
                void load(month);
              }}
              accessibilityRole="button"
              accessibilityLabel="Retry loading attendance calendar"
              testID="calendar-retry"
              style={styles.retry}
            >
              <Text allowFontScaling={false} style={styles.retryText}>
                Retry
              </Text>
            </Pressable>
          </View>
        ) : (
          <>
            <View style={styles.summaryRow}>
              <View style={styles.chip}>
                <View style={[styles.chipDot, { backgroundColor: TONES.completed.dot }]} />
                <Text allowFontScaling={false} style={styles.chipText}>
                  Completed
                </Text>
                <Text allowFontScaling={false} style={styles.chipCount}>
                  {summary.completed}
                </Text>
              </View>
              <View style={styles.chip}>
                <View style={[styles.chipDot, { backgroundColor: TONES.on_duty.dot }]} />
                <Text allowFontScaling={false} style={styles.chipText}>
                  On duty
                </Text>
                <Text allowFontScaling={false} style={styles.chipCount}>
                  {summary.onDuty}
                </Text>
              </View>
              <View style={styles.chip}>
                <View style={[styles.chipDot, { backgroundColor: TONES.absent.dot }]} />
                <Text allowFontScaling={false} style={styles.chipText}>
                  Absent / Leave
                </Text>
                <Text allowFontScaling={false} style={styles.chipCount}>
                  {summary.absentOrLeave}
                </Text>
              </View>
              <View style={styles.chip}>
                <View style={[styles.chipDot, { backgroundColor: '#94A3B8' }]} />
                <Text allowFontScaling={false} style={styles.chipText}>
                  Total records
                </Text>
                <Text allowFontScaling={false} style={styles.chipCount}>
                  {summary.total}
                </Text>
              </View>
            </View>

            <View style={styles.calendarCard}>
              <View style={styles.weekdayRow}>
                {WEEKDAY_LABELS.map((label) => (
                  <Text
                    key={label}
                    allowFontScaling={false}
                    style={styles.weekdayCell}
                  >
                    {label}
                  </Text>
                ))}
              </View>
              {weeks.map((week, weekIndex) => (
                <View key={`week-${weekIndex}`} style={styles.weekRow}>
                  {week.map((cell) => {
                    if (!cell.day) {
                      return <View key={cell.key} style={styles.dayCellWrap} />;
                    }
                    const { day, dateKey, record } = cell.day;
                    const tone = toneForState(record?.state);
                    const palette = TONES[tone];
                    const hasStatus = tone !== 'none';
                    const isToday = dateKey === todayKey;
                    const isSelected = dateKey === selectedDate;
                    const recordLabel = record
                      ? record.statusLabel?.trim() || FALLBACK_TONE_LABEL[tone]
                      : '';
                    return (
                      <View key={cell.key} style={styles.dayCellWrap}>
                        <Pressable
                          onPress={() => setSelectedDate(dateKey)}
                          accessibilityRole="button"
                          accessibilityLabel={
                            record
                              ? `${formatDisplayDate(dateKey)}, ${recordLabel}`
                              : `${formatDisplayDate(dateKey)}, no attendance recorded`
                          }
                          accessibilityState={{ selected: isSelected }}
                          testID={`calendar-day-${dateKey}`}
                          style={({ pressed }) => [
                            styles.dayCell,
                            hasStatus
                              ? {
                                  backgroundColor: palette.background,
                                  borderColor: palette.border,
                                }
                              : null,
                            isSelected && !isToday && !hasStatus
                              ? styles.dayCellSelectedEmpty
                              : null,
                            isSelected && !isToday && hasStatus
                              ? styles.dayCellSelected
                              : null,
                            isToday ? styles.dayCellToday : null,
                            isToday && isSelected ? styles.dayCellTodaySelected : null,
                            pressed ? styles.dayCellPressed : null,
                          ]}
                        >
                          <Text
                            allowFontScaling={false}
                            style={[
                              styles.dayNumber,
                              hasStatus ? { color: palette.text } : null,
                              hasStatus || isToday || isSelected
                                ? styles.dayNumberStrong
                                : null,
                            ]}
                          >
                            {day}
                          </Text>
                          <View
                            style={[
                              styles.dayDot,
                              hasStatus ? { backgroundColor: palette.dot } : null,
                            ]}
                          />
                        </Pressable>
                      </View>
                    );
                  })}
                </View>
              ))}
              <View style={styles.legendRow}>
                {LEGEND.map((item) => (
                  <View key={item.label} style={styles.legendItem}>
                    <View style={[styles.legendDot, { backgroundColor: item.dot }]} />
                    <Text allowFontScaling={false} style={styles.legendText}>
                      {item.label}
                    </Text>
                  </View>
                ))}
              </View>
            </View>

            <View style={styles.detailCard} testID="calendar-detail">
              {renderDetail()}
            </View>
          </>
        )}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F3F5F8' },
  content: {
    width: '100%',
    maxWidth: 600,
    alignSelf: 'center',
    padding: 14,
    paddingBottom: 34,
    gap: 12,
  },
  monthBar: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    padding: 8,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  monthButton: {
    width: 36,
    height: 36,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 18,
    backgroundColor: '#EEF2F6',
  },
  monthButtonPressed: { backgroundColor: '#E2E8F0' },
  monthButtonDisabled: { opacity: 0.55 },
  monthLabel: {
    flex: 1,
    textAlign: 'center',
    color: '#0F172A',
    fontFamily: fonts.bold,
    fontSize: 16,
  },
  stateCard: {
    alignItems: 'center',
    justifyContent: 'center',
    gap: 10,
    paddingVertical: 52,
    paddingHorizontal: 24,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  loadingText: { color: '#64748B', fontFamily: fonts.regular, fontSize: 12.5 },
  errorIcon: {
    width: 50,
    height: 50,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 25,
    backgroundColor: '#FDECEC',
  },
  errorText: {
    color: '#B3141A',
    fontFamily: fonts.regular,
    fontSize: 13,
    lineHeight: 18,
    textAlign: 'center',
  },
  retry: {
    paddingHorizontal: 16,
    paddingVertical: 8,
    borderRadius: 8,
    backgroundColor: '#EEF2F6',
  },
  retryText: { color: '#1E293B', fontFamily: fonts.bold, fontSize: 12 },
  summaryRow: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  chip: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    paddingHorizontal: 10,
    paddingVertical: 6,
    borderRadius: 999,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  chipDot: { width: 7, height: 7, borderRadius: 3.5 },
  chipText: { color: '#475569', fontFamily: fonts.regular, fontSize: 11 },
  chipCount: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 11.5 },
  calendarCard: {
    padding: 12,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  weekdayRow: { flexDirection: 'row', marginBottom: 4 },
  weekdayCell: {
    flex: 1,
    paddingVertical: 4,
    textAlign: 'center',
    color: '#94A3B8',
    fontFamily: fonts.bold,
    fontSize: 10.5,
  },
  weekRow: { flexDirection: 'row' },
  dayCellWrap: { flex: 1, padding: 2 },
  dayCell: {
    height: 50,
    alignItems: 'center',
    justifyContent: 'center',
    gap: 2,
    borderRadius: 10,
    borderWidth: 1.5,
    borderColor: 'transparent',
    backgroundColor: 'transparent',
  },
  dayCellSelectedEmpty: { backgroundColor: '#EEF2F6', borderColor: '#CBD5E1' },
  dayCellSelected: { borderColor: '#0F172A' },
  dayCellToday: { borderColor: '#D71920' },
  dayCellTodaySelected: { borderWidth: 2.5 },
  dayCellPressed: { opacity: 0.78 },
  dayNumber: { color: '#1E293B', fontFamily: fonts.regular, fontSize: 12.5 },
  dayNumberStrong: { fontFamily: fonts.bold },
  dayDot: { width: 5, height: 5, borderRadius: 2.5, backgroundColor: 'transparent' },
  legendRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    alignItems: 'center',
    gap: 12,
    marginTop: 10,
    paddingTop: 12,
    borderTopWidth: 1,
    borderTopColor: '#EEF2F6',
  },
  legendItem: { flexDirection: 'row', alignItems: 'center', gap: 5 },
  legendDot: { width: 7, height: 7, borderRadius: 3.5 },
  legendText: { color: '#475569', fontFamily: fonts.regular, fontSize: 10.5 },
  detailCard: {
    padding: 16,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  detailHeader: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 8,
  },
  detailDateWrap: { flexDirection: 'row', alignItems: 'center', gap: 7, flexShrink: 1 },
  detailDate: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 14.5 },
  todayBadge: {
    paddingHorizontal: 7,
    paddingVertical: 2.5,
    borderRadius: 999,
    backgroundColor: '#FDECEC',
  },
  todayBadgeText: {
    color: '#D71920',
    fontFamily: fonts.bold,
    fontSize: 9.5,
    letterSpacing: 0.2,
  },
  statusPill: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: 999,
    borderWidth: 1,
  },
  statusDot: { width: 6, height: 6, borderRadius: 3 },
  statusText: { fontFamily: fonts.bold, fontSize: 11 },
  statsRow: { flexDirection: 'row', gap: 8, marginTop: 14 },
  statBox: {
    flex: 1,
    alignItems: 'center',
    gap: 3,
    paddingVertical: 10,
    paddingHorizontal: 6,
    borderRadius: 10,
    backgroundColor: '#F3F5F8',
  },
  statLabel: {
    color: '#94A3B8',
    fontFamily: fonts.bold,
    fontSize: 9.5,
    letterSpacing: 0.5,
  },
  statValue: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 13 },
  detailMeta: {
    marginTop: 10,
    color: '#94A3B8',
    fontFamily: fonts.regular,
    fontSize: 11,
    lineHeight: 16,
  },
  noRecordBox: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    marginTop: 14,
    paddingHorizontal: 12,
    paddingVertical: 12,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    borderStyle: 'dashed',
    backgroundColor: '#F3F5F8',
  },
  noRecordText: { flex: 1, color: '#64748B', fontFamily: fonts.regular, fontSize: 12.5 },
  detailHint: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  detailHintText: { flex: 1, color: '#64748B', fontFamily: fonts.regular, fontSize: 12.5 },
});
