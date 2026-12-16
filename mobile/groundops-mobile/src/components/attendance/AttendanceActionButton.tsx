import { Pressable, StyleSheet, Text } from 'react-native';
import { fonts } from '../../constants/theme';
import type { AttendanceState } from '../../types/attendance.types';

interface AttendanceActionButtonProps {
  state: Exclude<AttendanceState, 'completed'>;
  onPress: () => void;
}

export default function AttendanceActionButton({
  state,
  onPress,
}: AttendanceActionButtonProps) {
  const start = state === 'not_started';
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel={start ? 'Start work' : 'End work'}
      testID={start ? 'start-work-button' : 'end-work-button'}
      style={({ pressed }) => [
        styles.button,
        start ? styles.start : styles.end,
        pressed ? (start ? styles.startPressed : styles.endPressed) : null,
      ]}
    >
      <Text allowFontScaling={false} style={styles.label}>
        {start ? 'Start work' : 'End work'}
      </Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  button: {
    width: 112,
    height: 47,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 8,
    shadowColor: '#000000',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.08,
    shadowRadius: 4,
    elevation: 1,
  },
  start: {
    backgroundColor: '#E00000',
  },
  startPressed: {
    backgroundColor: '#C90000',
  },
  end: {
    backgroundColor: '#050505',
  },
  endPressed: {
    backgroundColor: '#1D1D1D',
  },
  label: {
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 15,
  },
});
