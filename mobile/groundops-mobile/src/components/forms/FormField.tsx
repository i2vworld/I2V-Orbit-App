import { StyleSheet, Text, TextInput, View, type TextInputProps } from 'react-native';
import { fonts } from '../../constants/theme';

interface FormFieldProps extends TextInputProps {
  label: string;
  required?: boolean;
}

export default function FormField({ label, required, style, ...props }: FormFieldProps) {
  return (
    <View style={styles.wrapper}>
      <Text allowFontScaling={false} style={styles.label}>
        {label}
        {required ? <Text style={styles.required}> *</Text> : null}
      </Text>
      <TextInput
        {...props}
        allowFontScaling={false}
        placeholderTextColor="#94A3B8"
        style={[styles.input, style]}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  wrapper: { gap: 6 },
  label: { color: '#1E293B', fontFamily: fonts.bold, fontSize: 12 },
  required: { color: '#D71920' },
  input: {
    minHeight: 46,
    paddingHorizontal: 13,
    paddingVertical: 10,
    borderRadius: 9,
    borderWidth: 1,
    borderColor: '#CBD5E1',
    backgroundColor: '#FFFFFF',
    color: '#0F172A',
    fontFamily: fonts.regular,
    fontSize: 13.5,
  },
});