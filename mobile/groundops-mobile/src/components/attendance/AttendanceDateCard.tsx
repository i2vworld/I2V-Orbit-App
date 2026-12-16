import { StyleSheet, Text, View } from 'react-native';
import { fonts } from '../../constants/theme';
import { getDeviceDateParts } from '../../utils/dateTime';

export default function AttendanceDateCard() {
  const date = getDeviceDateParts();
  return (
    <View style={styles.card} testID="attendance-date-card">
      <Text allowFontScaling={false} style={styles.weekday}>
        {date.weekday}
      </Text>
      <Text allowFontScaling={false} style={styles.day}>
        {date.day}
      </Text>
      <Text allowFontScaling={false} style={styles.month}>
        {date.month}
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  card: {
    width: 57,
    height: 68.7,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#E2E3E6',
    backgroundColor: '#FFFFFF',
    paddingVertical: 3,
  },
  weekday: {
    color: '#9A9EA5',
    fontFamily: fonts.bold,
    fontSize: 10,
    letterSpacing: 0.8,
  },
  day: {
    color: '#181A1D',
    fontFamily: fonts.bold,
    fontSize: 27,
    lineHeight: 29,
    marginTop: 1,
  },
  month: {
    color: '#8C9197',
    fontFamily: fonts.bold,
    fontSize: 10,
    letterSpacing: 0.8,
    marginTop: 1,
  },
});
