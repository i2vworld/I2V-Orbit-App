import MaterialCommunityIcons from '@expo/vector-icons/MaterialCommunityIcons';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { fonts } from '../../constants/theme';

interface LeavesCardProps {
  onPress: () => void;
}

export default function LeavesCard({ onPress }: LeavesCardProps) {
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel="Open leaves"
      testID="leaves-card"
      style={({ pressed }) => [styles.card, pressed ? styles.pressed : null]}
    >
      <View style={styles.iconBox}>
        <MaterialCommunityIcons
          name="calendar-account-outline"
          size={26}
          color="#161719"
        />
      </View>
      <Text allowFontScaling={false} style={styles.label}>
        Leaves
      </Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  card: {
    minHeight: 124,
    marginHorizontal: 14,
    marginBottom: 12,
    alignItems: 'flex-end',
    justifyContent: 'center',
    paddingRight: 72,
    borderRadius: 16,
    borderWidth: 1,
    borderColor: '#E5E6E8',
    backgroundColor: '#FFFFFF',
    shadowColor: '#000000',
    shadowOffset: { width: 0, height: 4 },
    shadowOpacity: 0.06,
    shadowRadius: 12,
    elevation: 2,
  },
  pressed: {
    backgroundColor: '#FAFAFA',
  },
  iconBox: {
    width: 48,
    height: 48,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 12,
    backgroundColor: '#F4F4F6',
  },
  label: {
    marginTop: 10,
    color: '#131416',
    fontFamily: fonts.bold,
    fontSize: 12.5,
  },
});
