import Ionicons from '@expo/vector-icons/Ionicons';
import { Pressable, StyleSheet } from 'react-native';

interface ProfileButtonProps {
  onPress: () => void;
}

export default function ProfileButton({ onPress }: ProfileButtonProps) {
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel="Open profile"
      testID="open-profile-drawer"
      style={({ pressed }) => [styles.button, pressed ? styles.pressed : null]}
    >
      <Ionicons name="person-outline" size={20} color="#0F172A" />
    </Pressable>
  );
}

const styles = StyleSheet.create({
  button: {
    width: 36,
    height: 37.5,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 10,
    backgroundColor: '#F3F5F8',
  },
  pressed: {
    backgroundColor: '#E2E8F0',
  },
});