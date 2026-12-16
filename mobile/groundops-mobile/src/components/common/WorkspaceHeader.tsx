import Ionicons from '@expo/vector-icons/Ionicons';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { fonts } from '../../constants/theme';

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
        style={styles.back}
      >
        <Ionicons name="arrow-back" size={20} color="#FFFFFF" />
      </Pressable>
      <Text allowFontScaling={false} style={styles.title}>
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
    backgroundColor: '#111214',
  },
  back: {
    width: 36,
    height: 36,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 18,
    backgroundColor: '#26282C',
  },
  title: {
    flex: 1,
    textAlign: 'center',
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 17,
  },
  right: { width: 36, alignItems: 'flex-end' },
});