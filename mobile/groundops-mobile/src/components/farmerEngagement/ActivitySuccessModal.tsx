import { useEffect, useRef } from 'react';
import {
  Animated,
  Easing,
  Modal,
  Platform,
  StyleSheet,
  Text,
  View,
  useWindowDimensions,
} from 'react-native';
import { fonts } from '../../constants/theme';

interface ActivitySuccessModalProps {
  visible: boolean;
  onComplete: () => void;
}

const NATIVE_DRIVER = Platform.OS !== 'web';

export default function ActivitySuccessModal({
  visible,
  onComplete,
}: ActivitySuccessModalProps) {
  const { width: windowWidth } = useWindowDimensions();
  const cardWidth = Math.min(Math.max(windowWidth * 0.789, 250), 360);
  const overlayOpacity = useRef(new Animated.Value(0)).current;
  const cardOpacity = useRef(new Animated.Value(0)).current;
  const cardScale = useRef(new Animated.Value(0.94)).current;
  const outerScale = useRef(new Animated.Value(0.8615)).current;
  const innerScale = useRef(new Animated.Value(0.538)).current;
  const checkOpacity = useRef(new Animated.Value(0)).current;
  const checkScale = useRef(new Animated.Value(0.4)).current;
  const onCompleteRef = useRef(onComplete);

  useEffect(() => {
    onCompleteRef.current = onComplete;
  }, [onComplete]);

  useEffect(() => {
    if (!visible) {
      return;
    }
    overlayOpacity.setValue(0);
    cardOpacity.setValue(0);
    cardScale.setValue(0.94);
    outerScale.setValue(0.8615);
    innerScale.setValue(0.538);
    checkOpacity.setValue(0);
    checkScale.setValue(0.4);
    let cancelled = false;

    const animation = Animated.sequence([
      Animated.parallel([
        Animated.timing(overlayOpacity, {
          toValue: 1,
          duration: 220,
          easing: Easing.out(Easing.quad),
          useNativeDriver: NATIVE_DRIVER,
        }),
        Animated.timing(cardOpacity, {
          toValue: 1,
          duration: 220,
          easing: Easing.out(Easing.quad),
          useNativeDriver: NATIVE_DRIVER,
        }),
        Animated.timing(cardScale, {
          toValue: 1,
          duration: 220,
          easing: Easing.out(Easing.cubic),
          useNativeDriver: NATIVE_DRIVER,
        }),
      ]),
      Animated.delay(650),
      Animated.parallel([
        Animated.timing(outerScale, {
          toValue: 1,
          duration: 420,
          easing: Easing.out(Easing.cubic),
          useNativeDriver: NATIVE_DRIVER,
        }),
        Animated.timing(innerScale, {
          toValue: 1,
          duration: 420,
          easing: Easing.out(Easing.cubic),
          useNativeDriver: NATIVE_DRIVER,
        }),
      ]),
      Animated.parallel([
        Animated.timing(checkOpacity, {
          toValue: 1,
          duration: 180,
          easing: Easing.out(Easing.quad),
          useNativeDriver: NATIVE_DRIVER,
        }),
        Animated.spring(checkScale, {
          toValue: 1,
          friction: 6,
          tension: 90,
          useNativeDriver: NATIVE_DRIVER,
        }),
      ]),
      Animated.delay(1200),
    ]);

    animation.start(({ finished }) => {
      if (finished && !cancelled) {
        onCompleteRef.current();
      }
    });

    return () => {
      cancelled = true;
      animation.stop();
    };
  }, [
    visible,
    overlayOpacity,
    cardOpacity,
    cardScale,
    outerScale,
    innerScale,
    checkOpacity,
    checkScale,
  ]);

  if (!visible) {
    return null;
  }

  return (
    <Modal
      visible
      transparent
      animationType="none"
      statusBarTranslucent
      onRequestClose={() => {}}
    >
      <View style={styles.overlay}>
        <Animated.View
          testID="activity-success-modal"
          accessibilityViewIsModal
          style={[
            styles.card,
            {
              width: cardWidth,
              opacity: cardOpacity,
              transform: [{ scale: cardScale }],
            },
          ]}
        >
          <View style={styles.ringWrap}>
            <Animated.View
              style={[
                styles.outerRing,
                { transform: [{ scale: outerScale }] },
              ]}
            />
            <Animated.View
              style={[
                styles.innerCircle,
                { transform: [{ scale: innerScale }] },
              ]}
            />
            <Animated.View
              testID="activity-success-check"
              pointerEvents="none"
              style={[
                styles.checkWrap,
                {
                  opacity: checkOpacity,
                  transform: [{ scale: checkScale }],
                },
              ]}
            >
              <View style={[styles.checkBar, styles.checkShort]} />
              <View style={[styles.checkBar, styles.checkLong]} />
            </Animated.View>
          </View>
          <Text allowFontScaling={false} style={styles.message}>
            Activity saved and sent successfully
          </Text>
        </Animated.View>
      </View>
    </Modal>
  );
}

const styles = StyleSheet.create({
  overlay: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: 'rgba(0,0,0,0.55)',
  },
  card: {
    height: 318,
    paddingHorizontal: 21,
    borderRadius: 22,
    backgroundColor: '#FFFFFF',
    alignItems: 'center',
    shadowColor: '#000000',
    shadowOffset: { width: 0, height: 14 },
    shadowOpacity: 0.2,
    shadowRadius: 26,
    elevation: 18,
  },
  ringWrap: {
    marginTop: 42,
    width: 138.4,
    height: 138.4,
    alignItems: 'center',
    justifyContent: 'center',
  },
  outerRing: {
    position: 'absolute',
    width: 138.4,
    height: 138.4,
    borderRadius: 69.2,
    backgroundColor: '#C8F1DF',
  },
  innerCircle: {
    position: 'absolute',
    width: 126.7,
    height: 126.7,
    borderRadius: 63.35,
    backgroundColor: '#2CDA93',
  },
  checkWrap: {
    position: 'absolute',
    width: 126.7,
    height: 126.7,
    alignItems: 'center',
    justifyContent: 'center',
  },
  checkBar: {
    position: 'absolute',
    width: 9.6,
    height: 29,
    borderRadius: 4.8,
    backgroundColor: '#FFFFFF',
  },
  checkShort: {
    left: 38.4,
    top: 62.4,
    transform: [{ rotate: '-47deg' }],
  },
  checkLong: {
    left: 67.9,
    top: 36.8,
    height: 57,
    transform: [{ rotate: '47deg' }],
  },
  message: {
    alignSelf: 'stretch',
    marginTop: 49,
    color: '#111827',
    fontFamily: fonts.bold,
    fontSize: 18.5,
    lineHeight: 24.5,
    textAlign: 'left',
  },
});
