import Ionicons from '@expo/vector-icons/Ionicons';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { fonts } from '../../constants/theme';

interface ActivitySelectCardProps {
  label: string;
  onPress: () => void;
  variant: 'category' | 'item';
  testID?: string;
}

export default function ActivitySelectCard({
  label,
  onPress,
  variant,
  testID,
}: ActivitySelectCardProps) {
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel={label}
      testID={testID}
      style={({ pressed }) => [
        styles.card,
        variant === 'category' ? styles.categoryCard : styles.itemCard,
        pressed ? styles.pressed : null,
      ]}
    >
      <Text allowFontScaling={false} style={styles.label}>
        {label}
      </Text>
      <View style={styles.chevron}>
        <Ionicons name="chevron-forward" size={22} color="#94A3B8" />
      </View>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  card: {
    minHeight: 85,
    paddingVertical: 18,
    flexDirection: 'row',
    alignItems: 'center',
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#CBD5E1',
    backgroundColor: '#FFFFFF',
    shadowColor: '#000000',
    shadowOffset: { width: 0, height: 3 },
    shadowOpacity: 0.07,
    shadowRadius: 6,
    elevation: 2,
  },
  categoryCard: {
    marginHorizontal: 9.5,
    paddingLeft: 23.5,
    paddingRight: 12,
    marginBottom: 13,
  },
  itemCard: {
    minHeight: 75,
    marginHorizontal: 14,
    paddingLeft: 19.2,
    paddingRight: 12,
    paddingVertical: 24,
    marginBottom: 10,
  },
  pressed: { backgroundColor: '#FDECEC' },
  label: {
    flex: 1,
    color: '#0F172A',
    fontFamily: fonts.bold,
    fontSize: 22,
    lineHeight: 25.5,
  },
  chevron: {
    width: 24,
    alignItems: 'flex-end',
    justifyContent: 'center',
  },
});