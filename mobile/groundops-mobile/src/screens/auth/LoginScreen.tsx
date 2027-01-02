import Ionicons from '@expo/vector-icons/Ionicons';
import MaterialCommunityIcons from '@expo/vector-icons/MaterialCommunityIcons';
import { LinearGradient } from 'expo-linear-gradient';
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
import { APP_VERSION, COPYRIGHT_TEXT } from '../../constants/appInfo';
import { fonts } from '../../constants/theme';
import { useAuth } from '../../hooks/useAuth';
import { ApiError } from '../../services/api/apiClient';
import { getLoginErrorMessage } from '../../utils/errors';
import { openKycLink } from '../../utils/kycLink';

const LOGO_SOURCE = require('../../assets/images/i2v-logo.png');
const HERO_SOURCE = require('../../assets/images/login-field-hero.jpg');

const FEATURES = [
  { icon: 'people-outline', label: 'Manage Workforce' },
  { icon: 'stats-chart-outline', label: 'Track Performance' },
  { icon: 'location-outline', label: 'Drive Field Operations' },
] as const;

/**
 * I2V Orbit sign-in — matches the website login page:
 * field hero photo with a soft white overlay, I2V | Orbit brand lockup,
 * "Welcome to Orbit." heading, capability highlights and a white sign-in card.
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
    <View style={styles.screen}>
      <Image source={HERO_SOURCE} style={StyleSheet.absoluteFill} resizeMode="cover" />
      <LinearGradient
        colors={[
          'rgba(247,249,252,0.62)',
          'rgba(247,249,252,0.86)',
          'rgba(247,249,252,0.97)',
        ]}
        locations={[0, 0.45, 0.86]}
        style={StyleSheet.absoluteFill}
      />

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

            <View style={styles.brandRow}>
              <Image
                testID="i2v-logo"
                source={LOGO_SOURCE}
                style={styles.brandLogo}
                resizeMode="contain"
                accessibilityLabel="I2V"
              />
              <View style={styles.brandDivider} />
              <View style={styles.wordmarkRow} accessibilityLabel="Orbit">
                <Text allowFontScaling={false} style={styles.wordmark}>
                  Orb
                </Text>
                <View style={styles.wordmarkIWrap}>
                  <View style={styles.wordmarkIDot} />
                  <Text allowFontScaling={false} style={styles.wordmark}>
                    ı
                  </Text>
                </View>
                <Text allowFontScaling={false} style={styles.wordmark}>
                  t
                </Text>
              </View>
            </View>

            <Text allowFontScaling={false} style={styles.welcomeTitle}>
              Welcome to
            </Text>
            <Text allowFontScaling={false} style={[styles.welcomeTitle, styles.welcomeAccent]}>
              Orbit.
            </Text>
            <Text allowFontScaling={false} style={styles.welcomeCopy}>
              Sign in to access your field operations dashboard and manage your workforce
              efficiently.
            </Text>

            <View style={styles.featuresRow}>
              {FEATURES.map((feature, index) => (
                <View key={feature.label} style={styles.feature}>
                  {index > 0 ? <View style={styles.featureDivider} /> : null}
                  <View style={styles.featureIcon}>
                    <Ionicons name={feature.icon} size={17} color="#E31837" />
                  </View>
                  <Text allowFontScaling={false} style={styles.featureLabel}>
                    {feature.label}
                  </Text>
                </View>
              ))}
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

            <View style={styles.footer}>
              <Text allowFontScaling={false} style={styles.footerText}>
                Version {APP_VERSION}
              </Text>
              <Text allowFontScaling={false} style={styles.footerText}>
                {COPYRIGHT_TEXT}
              </Text>
            </View>
          </ScrollView>
        </KeyboardAvoidingView>
      </SafeAreaView>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    backgroundColor: '#E9EEF3',
  },
  safeArea: {
    flex: 1,
  },
  flex: {
    flex: 1,
  },
  content: {
    flexGrow: 1,
    paddingHorizontal: 18,
    paddingTop: 8,
    paddingBottom: 22,
  },
  topBar: {
    minHeight: 34,
    flexDirection: 'row',
    justifyContent: 'flex-end',
    alignItems: 'center',
    marginBottom: 4,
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
  brandRow: {
    flexDirection: 'row',
    alignItems: 'center',
    marginTop: 4,
    marginBottom: 20,
  },
  brandLogo: {
    width: 58,
    height: 44,
  },
  brandDivider: {
    width: 1.5,
    height: 34,
    marginHorizontal: 12,
    backgroundColor: 'rgba(23,25,31,0.26)',
  },
  wordmarkRow: {
    flexDirection: 'row',
    alignItems: 'flex-end',
  },
  wordmark: {
    color: '#17191F',
    fontFamily: fonts.bold,
    fontSize: 27,
    letterSpacing: -1.2,
    lineHeight: 31,
  },
  wordmarkIWrap: {
    alignItems: 'center',
    justifyContent: 'flex-end',
    position: 'relative',
  },
  wordmarkIDot: {
    position: 'absolute',
    top: 3.5,
    width: 4.5,
    height: 4.5,
    borderRadius: 2.5,
    backgroundColor: '#E31837',
  },
  welcomeTitle: {
    color: '#17191F',
    fontFamily: fonts.bold,
    fontSize: 33,
    letterSpacing: -1.6,
    lineHeight: 37,
  },
  welcomeAccent: {
    color: '#E31837',
  },
  welcomeCopy: {
    marginTop: 10,
    maxWidth: 460,
    color: '#343B48',
    fontFamily: fonts.regular,
    fontSize: 13.5,
    lineHeight: 20.5,
  },
  featuresRow: {
    flexDirection: 'row',
    alignItems: 'stretch',
    marginTop: 18,
    marginHorizontal: -4,
  },
  feature: {
    flex: 1,
    alignItems: 'center',
    gap: 6,
    paddingHorizontal: 6,
    position: 'relative',
  },
  featureDivider: {
    position: 'absolute',
    left: 0,
    top: 2,
    bottom: 2,
    width: 1,
    backgroundColor: 'rgba(23,25,31,0.15)',
  },
  featureIcon: {
    width: 30,
    height: 30,
    borderRadius: 9,
    alignItems: 'center',
    justifyContent: 'center',
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.72)',
    backgroundColor: 'rgba(252,235,238,0.82)',
  },
  featureLabel: {
    color: '#252B35',
    fontFamily: fonts.bold,
    fontSize: 10.5,
    lineHeight: 13,
    textAlign: 'center',
  },
  card: {
    marginTop: 20,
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
  footer: {
    marginTop: 16,
    alignItems: 'center',
    gap: 2,
  },
  footerText: {
    color: '#7B8494',
    fontFamily: fonts.regular,
    fontSize: 11,
    lineHeight: 15,
    textAlign: 'center',
  },
});
