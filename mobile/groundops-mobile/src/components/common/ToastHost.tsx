import Ionicons from '@expo/vector-icons/Ionicons';
import { useEffect, useRef } from 'react';
import {
  Animated,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useToast } from '../../contexts/ToastContext';
import { fonts } from '../../constants/theme';

const VISIBLE_MS = 3000;

export default function ToastHost() {
  const { toast, clearToast } = useToast();
  const insets = useSafeAreaInsets();
  const opacity = useRef(new Animated.Value(0)).current;
  const translateY = useRef(new Animated.Value(18)).current;
  const hideTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    if (!toast) {
      return undefined;
    }
    if (hideTimer.current) {
      clearTimeout(hideTimer.current);
    }
    opacity.setValue(0);
    translateY.setValue(18);
    Animated.parallel([
      Animated.timing(opacity, {
        toValue: 1,
        duration: 180,
        useNativeDriver: true,
      }),
      Animated.timing(translateY, {
        toValue: 0,
        duration: 220,
        useNativeDriver: true,
      }),
    ]).start();

    hideTimer.current = setTimeout(() => {
      Animated.parallel([
        Animated.timing(opacity, {
          toValue: 0,
          duration: 180,
          useNativeDriver: true,
        }),
        Animated.timing(translateY, {
          toValue: 12,
          duration: 180,
          useNativeDriver: true,
        }),
      ]).start(({ finished }) => {
        if (finished) {
          clearToast();
        }
      });
    }, VISIBLE_MS);

    return () => {
      if (hideTimer.current) {
        clearTimeout(hideTimer.current);
        hideTimer.current = null;
      }
    };
  }, [clearToast, opacity, toast, translateY]);

  if (!toast) {
    return null;
  }

  const success = toast.kind === 'success';
  return (
    <View
      pointerEvents="none"
      style={[
        styles.host,
        { bottom: insets.bottom + 70 },
      ]}
    >
      <Animated.View
        style={[
          styles.toast,
          { opacity, transform: [{ translateY }] },
        ]}
        testID="global-toast"
        accessibilityRole="alert"
      >
        <View
          style={[
            styles.icon,
            success ? styles.successIcon : styles.errorIcon,
          ]}
        >
          <Ionicons
            name={success ? 'checkmark' : 'close'}
            size={19}
            color={success ? '#151515' : '#8E1821'}
          />
        </View>
        <View style={styles.copy}>
          <Text allowFontScaling={false} style={styles.title}>
            {toast.title}
          </Text>
          <Text allowFontScaling={false} style={styles.message}>
            {toast.message}
          </Text>
        </View>
      </Animated.View>
    </View>
  );
}

const styles = StyleSheet.create({
  host: {
    position: 'absolute',
    left: 12,
    right: 12,
    zIndex: 2000,
  },
  toast: {
    minHeight: 92,
    paddingHorizontal: 16,
    paddingVertical: 15,
    borderRadius: 12,
    backgroundColor: '#000000',
    flexDirection: 'row',
    alignItems: 'center',
    gap: 13,
    shadowColor: '#000000',
    shadowOffset: { width: 0, height: 8 },
    shadowOpacity: 0.24,
    shadowRadius: 16,
    elevation: 12,
  },
  icon: {
    width: 30,
    height: 30,
    borderRadius: 15,
    alignItems: 'center',
    justifyContent: 'center',
  },
  successIcon: {
    backgroundColor: '#BFC1C3',
  },
  errorIcon: {
    backgroundColor: '#F2C2C6',
  },
  copy: {
    flex: 1,
    minWidth: 0,
  },
  title: {
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 21,
    lineHeight: 25,
  },
  message: {
    marginTop: 6,
    color: '#D7D7D8',
    fontFamily: fonts.regular,
    fontSize: 15,
    lineHeight: 20,
  },
});
