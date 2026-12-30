import Ionicons from '@expo/vector-icons/Ionicons';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { colors, fonts } from '../../constants/theme';

interface WorkspaceHeaderProps {
  title: string;
  onBack: () => void;
  right?: React.ReactNode;
}

export default function WorkspaceHeader({ title, onBack, right }: WorkspaceHeaderProps) {
  return (
    <View style={styles.header}>
      <Pressable
        onPress={onBack}
        accessibilityRole="button"
        accessibilityLabel="Back"
        style={({ pressed }) => [styles.back, pressed ? styles.backPressed : null]}
      >
        <Ionicons name="arrow-back" size={20} color={colors.white} />
      </Pressable>
      <Text allowFontScaling={false} style={styles.title} numberOfLines={1}>
        {title}
      </Text>
      <View style={styles.right}>{right}</View>
    </View>
  );
}

const styles = StyleSheet.create({
  header: {
    minHeight: 58,
    paddingHorizontal: 14,
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: colors.header,
  },
  back: {
    width: 36,
    height: 36,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 18,
    backgroundColor: colors.headerSoft,
  },
  backPressed: {
    backgroundColor: colors.headerPressed,
  },
  title: {
    flex: 1,
    textAlign: 'center',
    color: colors.white,
    fontFamily: fonts.bold,
    fontSize: 17,
  },
  right: { width: 36, alignItems: 'flex-end' },
});
