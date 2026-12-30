import { StyleSheet, Text, View } from 'react-native';
import { fonts } from '../../constants/theme';
import type { AttendanceState } from '../../types/attendance.types';

interface AttendanceStatusProps {
  state: AttendanceState;
  label: string;
  rawStatus?: string | null;
}

export default function AttendanceStatus({
  state,
  label,
  rawStatus,
}: AttendanceStatusProps) {
  const absent = rawStatus?.trim().toLowerCase() === 'absent';
  const completedFailure = state === 'completed' && absent;
  return (
    <View
      style={[
        styles.pill,
        state === 'not_started' ? styles.notStarted : null,
        state === 'on_duty' ? styles.onDuty : null,
        state === 'completed'
          ? completedFailure
            ? styles.absent
            : styles.completed
          : null,
      ]}
      testID="attendance-status"
      accessibilityLabel={label}
    >
      <View
        style={[
          styles.dot,
          state === 'not_started' ? styles.notStartedDot : null,
          state === 'on_duty' ? styles.onDutyDot : null,
          state === 'completed'
            ? completedFailure
              ? styles.absentDot
              : styles.completedDot
            : null,
        ]}
      />
      <Text
        allowFontScaling={false}
        style={[
          styles.label,
          state === 'not_started' ? styles.notStartedText : null,
          state === 'on_duty' ? styles.onDutyText : null,
          state === 'completed'
            ? completedFailure
              ? styles.absentText
              : styles.completedText
            : null,
        ]}
      >
        {label}
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  pill: {
    minHeight: 29,
    paddingHorizontal: 11.8,
    borderRadius: 14,
    borderWidth: 1,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    alignSelf: 'flex-start',
  },
  notStarted: {
    backgroundColor: '#EEF2F6',
    borderColor: '#CBD5E1',
  },
  onDuty: {
    backgroundColor: '#DCFCE7',
    borderColor: '#DCFCE7',
  },
  completed: {
    backgroundColor: '#DCFCE7',
    borderColor: '#DCFCE7',
  },
  absent: {
    backgroundColor: '#FDECEC',
    borderColor: '#F3B4B7',
  },
  dot: {
    width: 7,
    height: 7,
    borderRadius: 4,
  },
  notStartedDot: {
    backgroundColor: '#94A3B8',
  },
  onDutyDot: {
    backgroundColor: '#16A34A',
  },
  completedDot: {
    backgroundColor: '#16A34A',
  },
  absentDot: {
    backgroundColor: '#D71920',
  },
  label: {
    fontFamily: fonts.bold,
    fontSize: 12,
  },
  notStartedText: {
    color: '#94A3B8',
  },
  onDutyText: {
    color: '#16A34A',
  },
  completedText: {
    color: '#16A34A',
  },
  absentText: {
    color: '#B3141A',
  },
});
