import Ionicons from '@expo/vector-icons/Ionicons';
import { StyleSheet, Text, View } from 'react-native';
import { fonts } from '../../constants/theme';

interface AttendanceTimePanelProps {
  startedAt: string | null;
  endedAt: string | null;
}

function TimeSection({
  icon,
  label,
  value,
  active,
  testID,
}: {
  icon: 'log-in-outline' | 'log-out-outline';
  label: string;
  value: string | null;
  active: boolean;
  testID: string;
}) {
  return (
    <View style={styles.section}>
      <View style={[styles.iconBox, active ? styles.iconBoxActive : null]}>
        <Ionicons
          name={icon}
          size={16}
          color={active ? '#1C9C4B' : '#C5C7CB'}
        />
      </View>
      <View style={styles.textBlock}>
        <Text allowFontScaling={false} style={styles.label}>
          {label}
        </Text>
        <Text
          allowFontScaling={false}
          style={[styles.value, value ? styles.valueActive : null]}
          testID={testID}
        >
          {value || '—'}
        </Text>
      </View>
    </View>
  );
}

export default function AttendanceTimePanel({
  startedAt,
  endedAt,
}: AttendanceTimePanelProps) {
  return (
    <View style={styles.panel} testID="attendance-time-panel">
      <TimeSection
        icon="log-in-outline"
        label="STARTED AT"
        value={startedAt}
        active={Boolean(startedAt)}
        testID="started-at-value"
      />
      <View style={styles.divider} />
      <TimeSection
        icon="log-out-outline"
        label="ENDED AT"
        value={endedAt}
        active={Boolean(endedAt)}
        testID="ended-at-value"
      />
    </View>
  );
}

const styles = StyleSheet.create({
  panel: {
    minHeight: 63,
    flexDirection: 'row',
    alignItems: 'stretch',
    marginTop: 6.4,
    paddingHorizontal: 9,
    paddingTop: 13.4,
    paddingBottom: 1.6,
    borderWidth: 1,
    borderColor: '#E5E6E8',
    borderRadius: 9,
    backgroundColor: '#F9FAFC',
  },
  section: {
    flex: 1,
    minWidth: 0,
    paddingLeft: 24,
    flexDirection: 'row',
    alignItems: 'center',
  },
  iconBox: {
    width: 29,
    height: 29,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 8,
    backgroundColor: '#F1F2F4',
  },
  iconBoxActive: {
    backgroundColor: '#E9F8EE',
  },
  textBlock: {
    marginLeft: 9,
    flex: 1,
    minWidth: 0,
  },
  label: {
    color: '#969BA2',
    fontFamily: fonts.bold,
    fontSize: 10.5,
    letterSpacing: 0.7,
  },
  value: {
    marginTop: 3,
    color: '#A5AAB0',
    fontFamily: fonts.bold,
    fontSize: 15,
  },
  valueActive: {
    color: '#1A1C1F',
    fontSize: 16,
  },
  divider: {
    width: 1,
    alignSelf: 'stretch',
    marginVertical: 3,
    marginHorizontal: 9,
    backgroundColor: '#E5E6E8',
  },
});
