import { LinearGradient } from 'expo-linear-gradient';
import { Pressable, StyleSheet, Text } from 'react-native';
import { fonts } from '../../constants/theme';

export default function AddActivityButton({ onPress }: { onPress: () => void }) {
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel="Add activity"
      testID="add-activity-button"
      style={({ pressed }) => [styles.button, pressed ? styles.pressed : null]}
    >
      <LinearGradient
        colors={['#7A0000', '#FE0000']}
        start={{ x: 0, y: 0 }}
        end={{ x: 1, y: 0 }}
        style={styles.gradient}
      >
        <Text allowFontScaling={false} style={styles.label}>
          Add activity
        </Text>
      </LinearGradient>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  button: {
    alignSelf: 'center',
    width: 172,
    height: 51,
    marginTop: 49.5,
    borderRadius: 12,
    overflow: 'hidden',
  },
  pressed: { opacity: 0.88 },
  gradient: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
  },
  label: {
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 14.5,
  },
});