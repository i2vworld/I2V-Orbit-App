import Ionicons from '@expo/vector-icons/Ionicons';
import { Pressable, StyleSheet } from 'react-native';

interface CloudSyncButtonProps {
  onPress: () => void;
}

export default function CloudSyncButton({ onPress }: CloudSyncButtonProps) {
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel="Cloud upload unavailable"
      style={({ pressed }) => [styles.button, pressed ? styles.pressed : null]}
    >
      <Ionicons name="cloud-upload-outline" size={22} color="#101010" />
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
    backgroundColor: '#F3F4F8',
  },
  pressed: {
    backgroundColor: '#E7E8EC',
  },
});