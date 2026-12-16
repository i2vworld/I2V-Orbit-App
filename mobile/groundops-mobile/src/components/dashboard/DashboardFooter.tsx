import MaterialCommunityIcons from '@expo/vector-icons/MaterialCommunityIcons';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { APP_VERSION } from '../../constants/appInfo';
import { fonts } from '../../constants/theme';

interface DashboardFooterProps {
  username: string;
  onHistoryPress: () => void;
}

export default function DashboardFooter({
  username,
  onHistoryPress,
}: DashboardFooterProps) {
  return (
    <View style={styles.footer}>
      <Text allowFontScaling={false} style={styles.identity}>
        {username} - {APP_VERSION}
      </Text>
      <Pressable
        onPress={onHistoryPress}
        accessibilityRole="button"
        accessibilityLabel="View attendance history"
        testID="view-history-button"
        style={({ pressed }) => [
          styles.history,
          pressed ? styles.historyPressed : null,
        ]}
      >
        <MaterialCommunityIcons name="history" size={16} color="#111111" />
        <Text allowFontScaling={false} style={styles.historyText}>
          View History
        </Text>
      </Pressable>
    </View>
  );
}

const styles = StyleSheet.create({
  footer: {
    height: 48.5,
    position: 'relative',
    backgroundColor: '#323232',
  },
  identity: {
    position: 'absolute',
    left: 12.5,
    top: 5.5,
    color: '#1B1B1B',
    fontFamily: fonts.regular,
    fontSize: 11,
  },
  history: {
    position: 'absolute',
    top: 0,
    left: '50%',
    marginLeft: -60,
    width: 120,
    height: 35,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    borderRadius: 17.5,
    backgroundColor: '#2D2D2D',
  },
  historyPressed: {
    backgroundColor: '#383838',
  },
  historyText: {
    color: '#111111',
    fontFamily: fonts.regular,
    fontSize: 12,
  },
});