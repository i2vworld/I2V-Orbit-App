import Ionicons from '@expo/vector-icons/Ionicons';
import MaterialCommunityIcons from '@expo/vector-icons/MaterialCommunityIcons';
import { LinearGradient } from 'expo-linear-gradient';
import { useRef, useState, type ComponentRef } from 'react';
import {
  ActivityIndicator,
  Alert,
  Image,
  Pressable,
  StyleSheet,
  Text,
  TextInput,
  View,
  useWindowDimensions,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { API_BASE_URL } from '../../config/environment';
import { APP_VERSION, COPYRIGHT_TEXT } from '../../constants/appInfo';
import { fonts } from '../../constants/theme';
import { useAuth } from '../../hooks/useAuth';
import { ApiError } from '../../services/api/apiClient';
import { getLoginErrorMessage } from '../../utils/errors';
import { openKycLink } from '../../utils/kycLink';

const LOGO_SOURCE = require('../../assets/images/i2v-logo.png');

// Layout reference tuned to the approved login design (360 x 780 dp).
const REF_WIDTH = 360;
const REF_USABLE_HEIGHT = 720;

const PALETTE = {
  background: '#FFFFFF',
  icon: '#2B2B2B',
  placeholder: '#8C8C8C',
  underline: '#7F7F7F',
  text: '#1A1A1A',
  error: '#C40000',
  version: '#B0B0B0',
  copyright: '#222222',
};

export default function LoginScreen() {
  const { signIn } = useAuth();
  const insets = useSafeAreaInsets();
  const { width, height } = useWindowDimensions();

  const sx = width / REF_WIDTH;
  const usableHeight = Math.max(height - insets.top - insets.bottom, 1);
  const sy = usableHeight / REF_USABLE_HEIGHT;

  const passwordInputRef = useRef<ComponentRef<typeof TextInput>>(null);

  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [passwordVisible, setPasswordVisible] = useState(false);
  const [focusedField, setFocusedField] = useState<'username' | 'password' | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Vertical positions (relative to the safe content top).
  const underlineSpacing = 60.5 * sy;
  const rowHeight = Math.min(44 * sx, underlineSpacing * 0.84);
  const logoTop = insets.top + 128 * sy;
  const logoWidth = 108 * sx;
  const logoHeight = logoWidth * (276 / 370);
  const usernameUnderlineTop = insets.top + 303 * sy;
  const passwordUnderlineTop = insets.top + 363.5 * sy;
  const buttonTop = insets.top + 412 * sy;
  const buttonHeight = 46 * sx;
  const buttonRadius = 10 * sx;

  // Horizontal positions.
  const fieldLeft = 15 * sx;
  const fieldWidth = width - fieldLeft * 2;
  const iconSize = 24 * sx;
  const iconGap = 8 * sx;
  const lineThickness = Math.max(1, 1.15 * sx);

  const kycTop = insets.top + 8 * sx;
  const kycRight = 10 * sx;
  const kycWidth = 50 * sx;
  const kycHeight = 30 * sx;
  const kycRadius = 8 * sx;

  const footerBottom = insets.bottom + 16 * sx;
  const switchSize = 49 * sx;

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
      <Pressable
        testID="kyc-button"
        onPress={() => {
          void openKycLink();
        }}
        accessibilityRole="button"
        accessibilityLabel="KYC"
        accessibilityHint="Opens the I2V KYC page"
        style={({ pressed }) => [
          styles.kycButton,
          pressed ? styles.kycButtonPressed : null,
          {
            top: kycTop,
            right: kycRight,
            width: kycWidth,
            height: kycHeight,
            borderRadius: kycRadius,
          },
        ]}
      >
        <Text allowFontScaling={false} style={[styles.kycText, { fontSize: 14 * sx }]}>
          KYC
        </Text>
      </Pressable>

      <Image
        testID="i2v-logo"
        source={LOGO_SOURCE}
        accessibilityRole="image"
        accessibilityLabel="I2V Orbit"
        resizeMode="contain"
        style={{
          position: 'absolute',
          top: logoTop,
          left: (width - logoWidth) / 2,
          width: logoWidth,
          height: logoHeight,
        }}
      />

      {/* Username row */}
      <View
        testID="username-field"
        style={{
          position: 'absolute',
          top: usernameUnderlineTop - rowHeight,
          left: fieldLeft,
          width: fieldWidth,
          height: rowHeight,
          flexDirection: 'row',
          alignItems: 'center',
          paddingLeft: 10 * sx,
          paddingRight: 10 * sx,
        }}
      >
        <View style={{ width: iconSize, height: rowHeight, alignItems: 'center', justifyContent: 'center' }}>
          <Ionicons name="person-circle-outline" size={iconSize} color={PALETTE.icon} />
        </View>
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
          placeholder="Username"
          placeholderTextColor={PALETTE.placeholder}
          style={[
            styles.input,
            {
              marginLeft: iconGap,
              fontSize: 18 * sx,
              lineHeight: 22 * sx,
              color: PALETTE.text,
            },
          ]}
          autoCapitalize="none"
          autoCorrect={false}
          spellCheck={false}
          autoComplete="username"
          textContentType="username"
          importantForAutofill="yes"
          returnKeyType="next"
          editable={!submitting}
          selectionColor="#E31837"
          allowFontScaling={false}
          onSubmitEditing={() => passwordInputRef.current?.focus()}
          accessibilityLabel="Username"
        />
      </View>
      <View
        testID="username-underline"
        style={{
          position: 'absolute',
          top: usernameUnderlineTop,
          left: fieldLeft,
          width: fieldWidth,
          height: lineThickness,
          backgroundColor: focusedField === 'username' ? '#4A4A4A' : PALETTE.underline,
        }}
      />

      {/* Password row */}
      <View
        testID="password-field"
        style={{
          position: 'absolute',
          top: passwordUnderlineTop - rowHeight,
          left: fieldLeft,
          width: fieldWidth,
          height: rowHeight,
          flexDirection: 'row',
          alignItems: 'center',
          paddingLeft: 10 * sx,
          paddingRight: 10 * sx,
        }}
      >
        <View style={{ width: iconSize, height: rowHeight, alignItems: 'center', justifyContent: 'center' }}>
          <MaterialCommunityIcons name="shield-half-full" size={iconSize} color={PALETTE.icon} />
        </View>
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
          placeholder="Password"
          placeholderTextColor={PALETTE.placeholder}
          style={[
            styles.input,
            {
              marginLeft: iconGap,
              fontSize: 18 * sx,
              lineHeight: 22 * sx,
              color: PALETTE.text,
            },
          ]}
          secureTextEntry={!passwordVisible}
          autoCapitalize="none"
          autoCorrect={false}
          spellCheck={false}
          autoComplete="current-password"
          textContentType="password"
          importantForAutofill="yes"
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
          hitSlop={10}
          accessibilityRole="button"
          accessibilityLabel={passwordVisible ? 'Hide password' : 'Show password'}
          style={{
            width: iconSize,
            height: rowHeight,
            alignItems: 'center',
            justifyContent: 'center',
            marginLeft: 8 * sx,
          }}
        >
          <Ionicons
            name={passwordVisible ? 'eye-outline' : 'eye-off-outline'}
            size={iconSize}
            color={PALETTE.icon}
          />
        </Pressable>
      </View>
      <View
        testID="password-underline"
        style={{
          position: 'absolute',
          top: passwordUnderlineTop,
          left: fieldLeft,
          width: fieldWidth,
          height: lineThickness,
          backgroundColor: focusedField === 'password' ? '#4A4A4A' : PALETTE.underline,
        }}
      />

      {error ? (
        <Text
          testID="login-error"
          accessibilityLiveRegion="polite"
          allowFontScaling={false}
          numberOfLines={2}
          style={{
            position: 'absolute',
            top: passwordUnderlineTop + 7 * sx,
            left: fieldLeft,
            width: fieldWidth,
            textAlign: 'center',
            fontFamily: fonts.regular,
            fontSize: 12 * sx,
            lineHeight: 15 * sx,
            color: PALETTE.error,
          }}
        >
          {error}
        </Text>
      ) : null}

      <Pressable
        testID="login-button"
        onPress={() => {
          void handleLogin();
        }}
        disabled={submitting}
        accessibilityRole="button"
        accessibilityLabel="Login"
        accessibilityState={{ disabled: submitting, busy: submitting }}
        style={({ pressed }) => [
          {
            position: 'absolute',
            top: buttonTop,
            left: 14 * sx,
            width: width - 28 * sx,
            height: buttonHeight,
            borderRadius: buttonRadius,
            opacity: submitting ? 0.85 : pressed ? 0.88 : 1,
          },
        ]}
      >
        <LinearGradient
          colors={['#7E0000', '#C20000', '#F40000', '#FF0000']}
          locations={[0, 0.35, 0.75, 1]}
          start={{ x: 0, y: 0.5 }}
          end={{ x: 1, y: 0.5 }}
          style={{
            flex: 1,
            borderRadius: buttonRadius,
            alignItems: 'center',
            justifyContent: 'center',
          }}
        >
          {submitting ? (
            <ActivityIndicator size="small" color="#FFFFFF" />
          ) : (
            <Text allowFontScaling={false} style={[styles.loginText, { fontSize: 16 * sx }]}>
              Login
            </Text>
          )}
        </LinearGradient>
      </Pressable>

      {/* Bottom-left round switch button (shows connected server) */}
      <Pressable
        testID="server-switch-button"
        onPress={() => {
          Alert.alert('Server', API_BASE_URL, [{ text: 'OK' }]);
        }}
        accessibilityRole="button"
        accessibilityLabel="Server information"
        style={({ pressed }) => [
          {
            position: 'absolute',
            left: 16 * sx,
            bottom: insets.bottom + 8 * sx,
            width: switchSize,
            height: switchSize,
            borderRadius: switchSize / 2,
            backgroundColor: '#0A0A0A',
            alignItems: 'center',
            justifyContent: 'center',
            opacity: pressed ? 0.8 : 1,
          },
        ]}
      >
        <Ionicons name="swap-horizontal" size={24 * sx} color="#FFFFFF" />
      </Pressable>

      <View style={[styles.footer, { bottom: footerBottom }]}>
        <Text
          testID="version-text"
          allowFontScaling={false}
          style={[styles.versionText, { fontSize: 12.5 * sx, marginBottom: 5 * sx }]}
        >
          Version {APP_VERSION}
        </Text>
        <Text
          testID="copyright-text"
          allowFontScaling={false}
          style={[styles.copyrightText, { fontSize: 10.8 * sx }]}
        >
          {COPYRIGHT_TEXT}
        </Text>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    backgroundColor: PALETTE.background,
  },
  kycButton: {
    position: 'absolute',
    backgroundColor: '#000000',
    alignItems: 'center',
    justifyContent: 'center',
  },
  kycButtonPressed: {
    opacity: 0.78,
  },
  kycText: {
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    letterSpacing: 0.3,
    includeFontPadding: false,
  },
  input: {
    flex: 1,
    paddingVertical: 0,
    paddingHorizontal: 0,
    margin: 0,
    fontFamily: fonts.regular,
    includeFontPadding: false,
  },
  loginText: {
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    includeFontPadding: false,
  },
  footer: {
    position: 'absolute',
    left: 0,
    right: 0,
    alignItems: 'center',
    paddingHorizontal: 16,
  },
  versionText: {
    textAlign: 'center',
    fontFamily: fonts.regular,
    color: PALETTE.version,
    includeFontPadding: false,
  },
  copyrightText: {
    textAlign: 'center',
    fontFamily: fonts.regular,
    color: PALETTE.copyright,
    includeFontPadding: false,
  },
});
