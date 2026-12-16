import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useState } from 'react';
import {
  ActivityIndicator,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import ScreenHeader from '../../components/common/ScreenHeader';
import { fonts } from '../../constants/theme';
import { useToast } from '../../contexts/ToastContext';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import { changePassword } from '../../services/api/userService';

type Props = NativeStackScreenProps<AppStackParamList, 'ChangePassword'>;

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'Password could not be changed.';
}

export default function ChangePasswordScreen({ navigation }: Props) {
  const { showSuccess, showError } = useToast();
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = async () => {
    if (submitting) return;
    setError(null);
    if (!currentPassword || !newPassword) {
      setError('Enter your current and new password.');
      return;
    }
    if (newPassword.length < 6) {
      setError('New password must be at least 6 characters.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('New password and confirmation do not match.');
      return;
    }
    setSubmitting(true);
    try {
      await changePassword(currentPassword, newPassword);
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
      showSuccess('Password changed successfully.');
    } catch (changeError) {
      const message = messageFor(changeError);
      setError(message);
      showError(message, 'Unable to change password');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <ScreenHeader title="Change Password" onBack={() => navigation.goBack()} />
      <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
        <Text style={styles.intro}>
          Enter your current password and choose a new password. Passwords are never stored on the device.
        </Text>
        <Field label="Current password" value={currentPassword} onChange={setCurrentPassword} />
        <Field label="New password" value={newPassword} onChange={setNewPassword} />
        <Field label="Confirm new password" value={confirmPassword} onChange={setConfirmPassword} />
        {error ? <Text style={styles.error}>{error}</Text> : null}
        <Pressable
          onPress={() => void submit()}
          disabled={submitting}
          style={({ pressed }) => [
            styles.submit,
            pressed && !submitting ? styles.submitPressed : null,
            submitting ? styles.disabled : null,
          ]}
        >
          {submitting ? (
            <ActivityIndicator size="small" color="#FFFFFF" />
          ) : (
            <Text style={styles.submitText}>Update Password</Text>
          )}
        </Pressable>
      </ScrollView>
    </SafeAreaView>
  );
}

function Field({
  label,
  value,
  onChange,
}: {
  label: string;
  value: string;
  onChange: (value: string) => void;
}) {
  return (
    <View style={styles.field}>
      <Text style={styles.label}>{label}</Text>
      <TextInput
        value={value}
        onChangeText={onChange}
        secureTextEntry
        autoCapitalize="none"
        autoCorrect={false}
        style={styles.input}
        placeholder="••••••••"
        placeholderTextColor="#A0A5AC"
      />
    </View>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F5F6F7' },
  content: { padding: 18, gap: 16 },
  intro: {
    color: '#69727D',
    fontFamily: fonts.regular,
    fontSize: 12.5,
    lineHeight: 18,
  },
  field: { gap: 6 },
  label: { color: '#33383E', fontFamily: fonts.bold, fontSize: 12 },
  input: {
    minHeight: 44,
    paddingHorizontal: 12,
    borderWidth: 1,
    borderColor: '#DDE1E5',
    borderRadius: 8,
    backgroundColor: '#FFFFFF',
    color: '#17191C',
    fontFamily: fonts.regular,
    fontSize: 14,
  },
  error: { color: '#B4232E', fontFamily: fonts.regular, fontSize: 12.5 },
  submit: {
    minHeight: 46,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 8,
    backgroundColor: '#E00000',
  },
  submitPressed: { backgroundColor: '#C90000' },
  disabled: { opacity: 0.6 },
  submitText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 14 },
});