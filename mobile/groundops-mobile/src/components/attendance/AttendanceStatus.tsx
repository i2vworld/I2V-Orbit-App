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
    backgroundColor: '#F1F2F3',
    borderColor: '#DADCE0',
  },
  onDuty: {
    backgroundColor: '#E8F8EE',
    borderColor: '#BFEAD0',
  },
  completed: {
    backgroundColor: '#E8F8EE',
    borderColor: '#BFEAD0',
  },
  absent: {
    backgroundColor: '#FDEDEE',
    borderColor: '#F2B8BD',
  },
  dot: {
    width: 7,
    height: 7,
    borderRadius: 4,
  },
  notStartedDot: {
    backgroundColor: '#969CA3',
  },
  onDutyDot: {
    backgroundColor: '#1AA650',
  },
  completedDot: {
    backgroundColor: '#1AA650',
  },
  absentDot: {
    backgroundColor: '#D92D3A',
  },
  label: {
    fontFamily: fonts.bold,
    fontSize: 12,
  },
  notStartedText: {
    color: '#8C929A',
  },
  onDutyText: {
    color: '#149447',
  },
  completedText: {
    color: '#149447',
  },
  absentText: {
    color: '#B4232E',
  },
});
