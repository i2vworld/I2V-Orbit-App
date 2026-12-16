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
        placeholderTextColor="#9AA0A7"
        style={[styles.input, style]}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  wrapper: { gap: 6 },
  label: { color: '#30343A', fontFamily: fonts.bold, fontSize: 12 },
  required: { color: '#D92D20' },
  input: {
    minHeight: 46,
    paddingHorizontal: 13,
    paddingVertical: 10,
    borderRadius: 9,
    borderWidth: 1,
    borderColor: '#D9DCE0',
    backgroundColor: '#FFFFFF',
    color: '#17191C',
    fontFamily: fonts.regular,
    fontSize: 13.5,
  },
});