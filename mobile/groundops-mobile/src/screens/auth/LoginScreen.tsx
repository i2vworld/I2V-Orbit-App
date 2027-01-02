import Ionicons from '@expo/vector-icons/Ionicons';
import MaterialCommunityIcons from '@expo/vector-icons/MaterialCommunityIcons';
import { useRef, useState, type ComponentRef } from 'react';
import {
  ActivityIndicator,
  Image,
  KeyboardAvoidingView,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { fonts } from '../../constants/theme';
import { useAuth } from '../../hooks/useAuth';
import { ApiError } from '../../services/api/apiClient';
import { getLoginErrorMessage } from '../../utils/errors';
import { openKycLink } from '../../utils/kycLink';

const LOGO_SOURCE = require('../../assets/images/i2v-logo.png');

/**
 * I2V Orbit sign-in — centered I2V logo with the username/password sign-in card.
 */
export default function LoginScreen() {
  const { signIn } = useAuth();
  const passwordInputRef = useRef<ComponentRef<typeof TextInput>>(null);
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [passwordVisible, setPasswordVisible] = useState(false);
  const [focusedField, setFocusedField] = useState<'username' | 'password' | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleLogin = async () => {
    if (submitting) {
      return;
    }
    setError(null);
    if (!username.trim()) {
      setError('Enter your username.');
      return;
    }
    if (!password) {
      setError('Enter your password.');
      return;
    }
    setSubmitting(true);
    try {
      await signIn(username, password);
    } catch (loginError) {
      if (loginError instanceof ApiError && loginError.status === 401) {
        setPassword('');
        passwordInputRef.current?.focus();
      }
      setError(getLoginErrorMessage(loginError));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'bottom', 'left', 'right']}>
      <KeyboardAvoidingView
        style={styles.flex}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      >
        <ScrollView
          contentContainerStyle={styles.content}
          keyboardShouldPersistTaps="handled"
          showsVerticalScrollIndicator={false}
        >
          <View style={styles.topBar}>
            <Pressable
              testID="kyc-button"
              onPress={() => {
                void openKycLink();
              }}
              accessibilityRole="button"
              accessibilityLabel="KYC"
              accessibilityHint="Opens the I2V KYC page"
              style={({ pressed }) => [styles.kycPill, pressed ? styles.kycPillPressed : null]}
            >
              <Text allowFontScaling={false} style={styles.kycText}>
                KYC
              </Text>
            </Pressable>
          </View>

          <View style={styles.logoWrap}>
            <Image
              testID="i2v-logo"
              source={LOGO_SOURCE}
              style={styles.logo}
              resizeMode="contain"
              accessibilityLabel="I2V Orbit"
            />
          </View>

          <View style={styles.card}>
            {error ? (
              <View style={styles.alert} accessibilityRole="alert" testID="login-error">
                <Ionicons name="alert-circle-outline" size={17} color="#DC3545" />
                <Text allowFontScaling={false} style={styles.alertText}>
                  {error}
                </Text>
              </View>
            ) : null}

            <Text allowFontScaling={false} style={styles.label}>
              Username <Text style={styles.required}>*</Text>
            </Text>
            <View
              style={[
                styles.inputWrap,
                focusedField === 'username' ? styles.inputWrapFocused : null,
                error ? styles.inputWrapError : null,
              ]}
            >
              <Ionicons name="person-outline" size={18} color="#6B7280" />
              <TextInput
                testID="username-input"
                value={username}
                onChangeText={(value) => {
                  setUsername(value);
                  if (error) {
                    setError(null);
                  }
                }}
                onFocus={() => setFocusedField('username')}
                onBlur={() => setFocusedField(null)}
                placeholder="Enter your username"
                placeholderTextColor="#8B93A1"
                style={styles.input}
                autoCapitalize="none"
                autoCorrect={false}
                spellCheck={false}
                autoComplete="username"
                textContentType="username"
                returnKeyType="next"
                editable={!submitting}
                selectionColor="#E31837"
                allowFontScaling={false}
                onSubmitEditing={() => passwordInputRef.current?.focus()}
                accessibilityLabel="Username"
              />
            </View>

            <Text allowFontScaling={false} style={[styles.label, styles.labelSpaced]}>
              Password <Text style={styles.required}>*</Text>
            </Text>
            <View
              style={[
                styles.inputWrap,
                focusedField === 'password' ? styles.inputWrapFocused : null,
                error ? styles.inputWrapError : null,
              ]}
            >
              <MaterialCommunityIcons name="lock-outline" size={18} color="#6B7280" />
              <TextInput
                testID="password-input"
                ref={passwordInputRef}
                value={password}
                onChangeText={(value) => {
                  setPassword(value);
                  if (error) {
                    setError(null);
                  }
                }}
                onFocus={() => setFocusedField('password')}
                onBlur={() => setFocusedField(null)}
                placeholder="Enter your password"
                placeholderTextColor="#8B93A1"
                style={styles.input}
                secureTextEntry={!passwordVisible}
                autoCapitalize="none"
                autoCorrect={false}
                spellCheck={false}
                autoComplete="current-password"
                textContentType="password"
                returnKeyType="go"
                editable={!submitting}
                selectionColor="#E31837"
                allowFontScaling={false}
                onSubmitEditing={() => {
                  void handleLogin();
                }}
                accessibilityLabel="Password"
              />
              <Pressable
                testID="password-toggle"
                onPress={() => setPasswordVisible((visible) => !visible)}
                hitSlop={8}
                accessibilityRole="button"
                accessibilityLabel={passwordVisible ? 'Hide password' : 'Show password'}
                style={({ pressed }) => [styles.eyeButton, pressed ? styles.eyeButtonPressed : null]}
              >
                <Ionicons
                  name={passwordVisible ? 'eye-off-outline' : 'eye-outline'}
                  size={19}
                  color="#5B6472"
                />
              </Pressable>
            </View>

            <Pressable
              testID="login-button"
              onPress={() => {
                void handleLogin();
              }}
              disabled={submitting}
              accessibilityRole="button"
              accessibilityLabel="Sign in"
              accessibilityState={{ disabled: submitting, busy: submitting }}
              style={({ pressed }) => [
                styles.submitButton,
                pressed && !submitting ? styles.submitPressed : null,
                submitting ? styles.submitDisabled : null,
              ]}
            >
              {submitting ? (
                <>
                  <ActivityIndicator size="small" color="#FFFFFF" />
                  <Text allowFontScaling={false} style={styles.submitText}>
                    Signing in…
                  </Text>
                </>
              ) : (
                <>
                  <Text allowFontScaling={false} style={styles.submitText}>
                    Sign in
                  </Text>
                  <Ionicons name="arrow-forward" size={17} color="#FFFFFF" />
                </>
              )}
            </Pressable>
          </View>
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: {
    flex: 1,
    backgroundColor: '#F4F6FA',
  },
  flex: {
    flex: 1,
  },
  content: {
    flexGrow: 1,
    paddingHorizontal: 20,
    paddingTop: 8,
    paddingBottom: 28,
  },
  topBar: {
    minHeight: 34,
    flexDirection: 'row',
    justifyContent: 'flex-end',
    alignItems: 'center',
  },
  kycPill: {
    paddingHorizontal: 14,
    paddingVertical: 7,
    borderRadius: 10,
    backgroundColor: '#0F172A',
  },
  kycPillPressed: {
    opacity: 0.78,
  },
  kycText: {
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 12.5,
    letterSpacing: 0.3,
  },
  logoWrap: {
    alignItems: 'center',
    justifyContent: 'center',
    marginTop: 26,
    marginBottom: 30,
  },
  logo: {
    width: 156,
    height: 116,
  },
  card: {
    width: '100%',
    maxWidth: 460,
    alignSelf: 'center',
    paddingHorizontal: 20,
    paddingTop: 22,
    paddingBottom: 22,
    borderRadius: 18,
    borderWidth: 1,
    borderColor: 'rgba(229,231,235,0.95)',
    backgroundColor: '#FFFFFF',
    shadowColor: '#17191F',
    shadowOffset: { width: 0, height: 14 },
    shadowOpacity: 0.1,
    shadowRadius: 22,
    elevation: 5,
  },
  alert: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: 8,
    marginBottom: 14,
    paddingHorizontal: 12,
    paddingVertical: 10,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: 'rgba(220,53,69,0.24)',
    backgroundColor: '#FEF3F4',
  },
  alertText: {
    flex: 1,
    color: '#B4232D',
    fontFamily: fonts.regular,
    fontSize: 12.5,
    lineHeight: 17.5,
  },
  label: {
    marginBottom: 6,
    color: '#20242C',
    fontFamily: fonts.bold,
    fontSize: 12.5,
  },
  labelSpaced: {
    marginTop: 14,
  },
  required: {
    color: '#E31837',
  },
  inputWrap: {
    height: 48,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    paddingHorizontal: 13,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: '#D5D9E2',
    backgroundColor: '#FFFFFF',
  },
  inputWrapFocused: {
    borderColor: '#E31837',
  },
  inputWrapError: {
    borderColor: '#DC3545',
  },
  input: {
    flex: 1,
    height: '100%',
    paddingVertical: 0,
    color: '#17191F',
    fontFamily: fonts.regular,
    fontSize: 14,
  },
  eyeButton: {
    width: 32,
    height: 32,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 8,
  },
  eyeButtonPressed: {
    backgroundColor: '#F3F4F7',
  },
  submitButton: {
    marginTop: 20,
    height: 50,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    borderRadius: 8,
    backgroundColor: '#E31837',
    shadowColor: '#E31837',
    shadowOffset: { width: 0, height: 8 },
    shadowOpacity: 0.2,
    shadowRadius: 14,
    elevation: 5,
  },
  submitPressed: {
    backgroundColor: '#B5122B',
  },
  submitDisabled: {
    opacity: 0.72,
  },
  submitText: {
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 14.5,
  },
});
