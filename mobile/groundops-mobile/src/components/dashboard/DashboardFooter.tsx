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
        <MaterialCommunityIcons name="history" size={16} color="#FFFFFF" />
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
    backgroundColor: '#0F2430',
  },
  identity: {
    position: 'absolute',
    left: 12.5,
    top: 5.5,
    color: '#94A3B8',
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
    backgroundColor: '#1B3A48',
  },
  historyPressed: {
    backgroundColor: '#234554',
  },
  historyText: {
    color: '#FFFFFF',
    fontFamily: fonts.regular,
    fontSize: 12,
  },
});