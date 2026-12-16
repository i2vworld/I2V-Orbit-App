import Ionicons from '@expo/vector-icons/Ionicons';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { fonts } from '../../constants/theme';

interface PhotoFailureOverlayProps {
  message: string;
  onRetry: () => void;
  onRemove: () => void;
  retryLabel?: string;
  testIDPrefix: string;
}

export default function PhotoFailureOverlay({
  message,
  onRetry,
  onRemove,
  retryLabel = 'Retry',
  testIDPrefix,
}: PhotoFailureOverlayProps) {
  return (
    <View
      testID={`${testIDPrefix}-error`}
      accessibilityRole="alert"
      style={styles.overlay}
    >
      <Ionicons name="alert-circle-outline" size={22} color="#FFFFFF" />
      <Text allowFontScaling={false} numberOfLines={4} ellipsizeMode="tail" style={styles.message}>
        {message}
      </Text>
      <View style={styles.actions}>
        <Pressable
          onPress={onRetry}
          accessibilityRole="button"
          accessibilityLabel={retryLabel}
          testID={`${testIDPrefix}-retry`}
          style={({ pressed }) => [styles.retryButton, pressed ? styles.pressed : null]}
        >
          <Text allowFontScaling={false} style={styles.retryText}>{retryLabel}</Text>
        </Pressable>
        <Pressable
          onPress={onRemove}
          accessibilityRole="button"
          accessibilityLabel="Remove photo"
          testID={`${testIDPrefix}-remove`}
          style={({ pressed }) => [styles.removeButton, pressed ? styles.pressed : null]}
        >
          <Text allowFontScaling={false} style={styles.removeText}>Remove</Text>
        </Pressable>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  overlay: {
    position: 'absolute',
    top: 0,
    right: 0,
    bottom: 0,
    left: 0,
    borderRadius: 12,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 11,
    backgroundColor: 'rgba(20,25,33,0.88)',
  },
  message: {
    marginTop: 6,
    color: '#FFFFFF',
    fontFamily: fonts.regular,
    fontSize: 11.5,
    lineHeight: 15,
    textAlign: 'center',
  },
  actions: {
    marginTop: 9,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  retryButton: {
    paddingHorizontal: 13,
    paddingVertical: 6,
    borderRadius: 15,
    backgroundColor: '#FFFFFF',
  },
  retryText: {
    color: '#171B22',
    fontFamily: fonts.bold,
    fontSize: 11.5,
  },
  removeButton: {
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: 15,
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.6)',
  },
  removeText: {
    color: '#FFFFFF',
    fontFamily: fonts.regular,
    fontSize: 11.5,
  },
  pressed: {
    opacity: 0.75,
  },
});
