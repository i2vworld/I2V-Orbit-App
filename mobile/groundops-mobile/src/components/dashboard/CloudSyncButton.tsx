import Ionicons from '@expo/vector-icons/Ionicons';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { fonts } from '../../constants/theme';
import { useSync } from '../../contexts/SyncContext';

interface CloudSyncButtonProps {
  onPress: () => void;
}

function syncAccessibilityLabel(
  online: boolean,
  syncing: boolean,
  pendingCount: number,
  failedCount: number,
): string {
  if (syncing) {
    return 'Cloud sync: syncing';
  }
  if (!online) {
    const total = pendingCount + failedCount;
    return total > 0
      ? `Cloud sync: offline, ${total} pending`
      : 'Cloud sync: offline';
  }
  if (failedCount > 0 && pendingCount > 0) {
    return `Cloud sync: ${pendingCount} pending, ${failedCount} failed`;
  }
  if (failedCount > 0) {
    return `Cloud sync: ${failedCount} failed`;
  }
  if (pendingCount > 0) {
    return `Cloud sync: ${pendingCount} pending`;
  }
  return 'Cloud sync: up to date';
}

export default function CloudSyncButton({ onPress }: CloudSyncButtonProps) {
  const { online, syncing, pendingCount, failedCount } = useSync();
  const badgeCount = pendingCount + failedCount;
  const hasFailed = failedCount > 0;
  const badgeLabel = badgeCount > 99 ? '99+' : String(badgeCount);

  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel={syncAccessibilityLabel(
        online,
        syncing,
        pendingCount,
        failedCount,
      )}
      testID="cloud-sync-button"
      style={({ pressed }) => [styles.button, pressed ? styles.pressed : null]}
    >
      <View style={styles.iconWrap}>
        <Ionicons name="cloud-upload-outline" size={22} color="#0F172A" />
        {badgeCount > 0 ? (
          <View
            testID="cloud-sync-badge"
            style={[styles.badge, hasFailed ? styles.badgeFailed : null]}
          >
            <Text allowFontScaling={false} style={styles.badgeText}>
              {badgeLabel}
            </Text>
          </View>
        ) : null}
      </View>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  button: {
    width: 75,
    height: 37.5,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 8,
    backgroundColor: '#F3F5F8',
  },
  pressed: {
    backgroundColor: '#E2E8F0',
  },
  iconWrap: {
    width: 26,
    height: 24,
    alignItems: 'center',
    justifyContent: 'center',
    overflow: 'visible',
  },
  badge: {
    position: 'absolute',
    top: -6,
    right: -10,
    minWidth: 17,
    height: 17,
    paddingHorizontal: 3,
    borderRadius: 9,
    borderWidth: 1.5,
    borderColor: '#F3F5F8',
    backgroundColor: '#D71920',
    alignItems: 'center',
    justifyContent: 'center',
  },
  badgeFailed: {
    backgroundColor: '#7F1D1D',
  },
  badgeText: {
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 9,
    lineHeight: 11,
  },
});
