import { StyleSheet, Text, View } from 'react-native';
import { fonts } from '../../constants/theme';
import type { MobileAttendance } from '../../types/attendance.types';
import AttendanceActionButton from './AttendanceActionButton';
import AttendanceDateCard from './AttendanceDateCard';
import AttendanceStatus from './AttendanceStatus';
import AttendanceTimePanel from './AttendanceTimePanel';

interface AttendanceCardProps {
  attendance: MobileAttendance;
  onStart: () => void;
  onEnd: () => void;
}

export default function AttendanceCard({
  attendance,
  onStart,
  onEnd,
}: AttendanceCardProps) {
  const completed = attendance.state === 'completed';
  return (
    <View style={styles.card} testID="attendance-card">
      <View style={styles.topRow}>
        <AttendanceDateCard />

        <View style={styles.titleBlock}>
          <Text allowFontScaling={false} style={styles.title}>
            ATTENDANCE
          </Text>
          <AttendanceStatus
            state={attendance.state}
            label={attendance.statusLabel}
            rawStatus={attendance.rawStatus}
          />
        </View>

        {!completed ? (
          <AttendanceActionButton
            state={attendance.state === 'on_duty' ? 'on_duty' : 'not_started'}
            onPress={attendance.state === 'on_duty' ? onEnd : onStart}
          />
        ) : null}
      </View>

      <AttendanceTimePanel
        startedAt={attendance.startedAtLabel}
        endedAt={attendance.endedAtLabel}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  card: {
    marginHorizontal: 12.5,
    marginTop: 14.1,
    paddingTop: 13.25,
    paddingHorizontal: 12.25,
    paddingBottom: 14.9,
    borderRadius: 18,
    borderWidth: 1,
    borderColor: '#E1E2E4',
    backgroundColor: '#FFFFFF',
    shadowColor: '#000000',
    shadowOffset: { width: 0, height: 5 },
    shadowOpacity: 0.08,
    shadowRadius: 12,
    elevation: 3,
  },
  topRow: {
    minHeight: 68.7,
    flexDirection: 'row',
    alignItems: 'center',
  },
  titleBlock: {
    flex: 1,
    minWidth: 0,
    marginLeft: 12.5,
    marginRight: 9,
    gap: 6.5,
  },
  title: {
    color: '#969BA2',
    fontFamily: fonts.bold,
    fontSize: 11,
    letterSpacing: 0.8,
  },
});
