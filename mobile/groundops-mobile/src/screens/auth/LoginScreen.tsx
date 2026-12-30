import Ionicons from '@expo/vector-icons/Ionicons';
import MaterialCommunityIcons from '@expo/vector-icons/MaterialCommunityIcons';
import { useRef, useState, type ComponentRef } from 'react';
import {
  ActivityIndicator,
  Image,
  Pressable,
  StyleSheet,
  Text,
  TextInput,
  View,
  useWindowDimensions,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { APP_VERSION, COPYRIGHT_TEXT } from '../../constants/appInfo';
import { createLoginLayout } from '../../constants/loginLayout';
import { colors, fonts } from '../../constants/theme';
import { useAuth } from '../../hooks/useAuth';
import { ApiError } from '../../services/api/apiClient';
import { getLoginErrorMessage } from '../../utils/errors';
import { openKycLink } from '../../utils/kycLink';

const LOGO_SOURCE = require('../../assets/images/i2v-logo.png');

export default function LoginScreen() {
  const { signIn } = useAuth();
  const insets = useSafeAreaInsets();
  const { width, height } = useWindowDimensions();
  const layout = createLoginLayout(width, height, insets.top, insets.bottom);

  const passwordInputRef = useRef<ComponentRef<typeof TextInput>>(null);

  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [passwordVisible, setPasswordVisible] = useState(false);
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
            top: layout.kycTop,
            right: layout.kycRight,
            width: layout.kycWidth,
            height: layout.kycHeight,
            borderRadius: layout.kycRadius,
          },
        ]}
      >
        <Text allowFontScaling={false} style={styles.kycText}>
          KYC
        </Text>
      </Pressable>

      <Image
        testID="i2v-logo"
        source={LOGO_SOURCE}
        accessibilityRole="image"
        accessibilityLabel="I2V"
        resizeMode="contain"
        style={{
          position: 'absolute',
          top: layout.logoTop,
          left: (width - layout.logoWidth) / 2,
          width: layout.logoWidth,
          height: layout.logoHeight,
        }}
      />

      <View
        testID="username-field"
        style={[
          styles.field,
          {
            top: layout.usernameTop,
            left: layout.fieldLeft,
            width: layout.fieldWidth,
            height: layout.usernameHeight,
          },
        ]}
      >
        <View
          style={[
            styles.fieldContent,
            { height: layout.fieldContentHeight, paddingHorizontal: layout.fieldPadding },
          ]}
        >
          <View
            style={{
              width: layout.iconSize,
              height: layout.fieldContentHeight,
              alignItems: 'center',
              justifyContent: 'center',
            }}
          >
            <Ionicons
              name="person-circle-outline"
              size={layout.iconSize}
              color={colors.icon}
              style={{
                transform: [
                  { translateX: -layout.scaleX * 6 },
                  { translateY: -layout.scaleX * 4 },
                ],
              }}
            />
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
            placeholder="Username"
            placeholderTextColor={colors.placeholder}
            style={[styles.input, { marginLeft: layout.fieldTextMargin }]}
            autoCapitalize="none"
            autoCorrect={false}
            spellCheck={false}
            autoComplete="username"
            textContentType="username"
            importantForAutofill="yes"
            returnKeyType="next"
            editable={!submitting}
            selectionColor={colors.red}
            allowFontScaling={false}
            onSubmitEditing={() => passwordInputRef.current?.focus()}
            accessibilityLabel="Username"
          />
        </View>
      </View>

      <View
        testID="username-underline"
        style={{
          position: 'absolute',
          top: layout.usernameUnderlineTop,
          left: layout.fieldLeft,
          width: layout.fieldWidth,
          height: layout.lineWidth,
          backgroundColor: colors.underline,
        }}
      />

      <View
        testID="password-field"
        style={[
          styles.field,
          {
            top: layout.passwordTop,
            left: layout.fieldLeft,
            width: layout.fieldWidth,
            height: layout.passwordHeight,
          },
        ]}
      >
        <View
          style={[
            styles.fieldContent,
            { height: layout.fieldContentHeight, paddingHorizontal: layout.fieldPadding },
          ]}
        >
          <View
            style={{
              width: layout.iconSize,
              height: layout.fieldContentHeight,
              alignItems: 'center',
              justifyContent: 'center',
            }}
          >
            <MaterialCommunityIcons
              name="shield-half-full"
              size={layout.shieldSize}
              color={colors.icon}
              style={{
                transform: [
                  { translateX: -layout.scaleX * 6 },
                  { translateY: layout.scaleX * 2 },
                ],
              }}
            />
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
            placeholder="Password"
            placeholderTextColor={colors.placeholder}
            style={[
              styles.input,
              {
                marginLeft: layout.fieldTextMargin,
                marginTop: layout.scaleX * 3,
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
            selectionColor={colors.red}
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
            style={[
              styles.eyeButton,
              {
                width: layout.eyeSize,
                height: layout.fieldContentHeight,
                alignItems: 'center',
                justifyContent: 'center',
              },
            ]}
          >
            <Ionicons
              name={passwordVisible ? 'eye-outline' : 'eye-off-outline'}
              size={layout.eyeSize}
              color={colors.icon}
              style={{ transform: [{ translateX: layout.scaleX * 3 }] }}
            />
          </Pressable>
        </View>
      </View>

      <View
        testID="password-underline"
        style={{
          position: 'absolute',
          top: layout.passwordUnderlineTop,
          left: layout.fieldLeft,
          width: layout.fieldWidth,
          height: layout.lineWidth,
          backgroundColor: colors.underline,
        }}
      />

      {error ? (
        <Text
          testID="login-error"
          accessibilityLiveRegion="polite"
          allowFontScaling={false}
          numberOfLines={2}
          style={[
            styles.errorText,
            {
              top: layout.errorTop,
              left: layout.fieldLeft,
              width: layout.fieldWidth,
            },
          ]}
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
          styles.loginButton,
          {
            top: layout.buttonTop,
            left: layout.buttonLeft,
            width: layout.buttonWidth,
            height: layout.buttonHeight,
            borderRadius: layout.buttonRadius,
            backgroundColor:
              pressed && !submitting ? colors.redPressed : colors.red,
          },
        ]}
      >
        {submitting ? (
          <ActivityIndicator size="small" color={colors.white} />
        ) : (
          <Text allowFontScaling={false} style={styles.loginText}>
            Login
          </Text>
        )}
      </Pressable>

      <View style={[styles.footer, { bottom: layout.footerBottom }]}>
        <Text
          testID="version-text"
          allowFontScaling={false}
          style={[styles.footerText, styles.versionText, { marginBottom: layout.footerGap }]}
        >
          Version {APP_VERSION}
        </Text>
        <Text
          testID="copyright-text"
          allowFontScaling={false}
          style={[styles.footerText, styles.copyrightText]}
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
    backgroundColor: colors.background,
  },
  kycButton: {
    position: 'absolute',
    backgroundColor: colors.black,
    borderWidth: 1,
    borderColor: colors.kycBorder,
    alignItems: 'center',
    justifyContent: 'center',
  },
  kycButtonPressed: {
    opacity: 0.75,
  },
  kycText: {
    color: colors.white,
    fontFamily: fonts.bold,
    fontSize: 14,
    letterSpacing: 0.3,
    includeFontPadding: false,
  },
  field: {
    position: 'absolute',
  },
  fieldContent: {
    flexDirection: 'row',
    alignItems: 'center',
  },
  input: {
    flex: 1,
    paddingVertical: 0,
    paddingHorizontal: 0,
    margin: 0,
    fontFamily: fonts.regular,
    fontSize: 18,
    lineHeight: 22,
    color: colors.text,
    includeFontPadding: false,
  },
  eyeButton: {
    marginLeft: 8,
    padding: 0,
  },
  errorText: {
    position: 'absolute',
    textAlign: 'center',
    fontFamily: fonts.regular,
    fontSize: 12,
    lineHeight: 15,
    color: colors.error,
    includeFontPadding: false,
  },
  loginButton: {
    position: 'absolute',
    alignItems: 'center',
    justifyContent: 'center',
  },
  loginText: {
    color: colors.white,
    fontFamily: fonts.bold,
    fontSize: 13,
    includeFontPadding: false,
  },
  footer: {
    position: 'absolute',
    left: 0,
    right: 0,
    alignItems: 'center',
    paddingHorizontal: 16,
  },
  footerText: {
    textAlign: 'center',
    fontFamily: fonts.regular,
    fontSize: 11,
    lineHeight: 14,
    color: colors.versionText,
    includeFontPadding: false,
  },
  versionText: {
    fontSize: 12,
  },
  copyrightText: {
    color: colors.copyrightText,
    fontSize: 10.7,
  },
});
