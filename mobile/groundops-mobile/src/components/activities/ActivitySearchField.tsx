import Ionicons from '@expo/vector-icons/Ionicons';
import { StyleSheet, TextInput, View } from 'react-native';
import { fonts } from '../../constants/theme';

interface ActivitySearchFieldProps {
  value: string;
  onChangeText: (value: string) => void;
  variant: 'outlined' | 'filled';
}

export default function ActivitySearchField({
  value,
  onChangeText,
  variant,
}: ActivitySearchFieldProps) {
  return (
    <View style={[styles.container, variant === 'filled' ? styles.filled : styles.outlined]}>
      <Ionicons name="search-outline" size={22} color="#303033" />
      <TextInput
        allowFontScaling={false}
        value={value}
        onChangeText={onChangeText}
        placeholder="Search activity"
        placeholderTextColor="#626266"
        style={styles.input}
        returnKeyType="search"
        autoCorrect={false}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    height: 50.5,
    marginHorizontal: 13,
    paddingHorizontal: 14,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 15,
    borderRadius: 13,
  },
  outlined: {
    borderWidth: 1.5,
    borderColor: '#68676A',
    backgroundColor: 'transparent',
  },
  filled: {
    backgroundColor: '#F5F5F5',
  },
  input: {
    flex: 1,
    color: '#171719',
    fontFamily: fonts.regular,
    fontSize: 16,
    paddingVertical: 0,
  },
});