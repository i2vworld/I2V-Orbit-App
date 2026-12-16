import { useEffect, useRef } from 'react';
import { Animated, Easing, Platform, StyleSheet, Text, View } from 'react-native';
import { fonts } from '../../constants/theme';
import {
  PROCESSING_OVERLAY_SUBTITLE,
  PROCESSING_OVERLAY_TITLE,
} from '../../services/capture/photoCaptureService';

interface PhotoProcessingOverlayProps {
  testID?: string;
}

export default function PhotoProcessingOverlay({ testID }: PhotoProcessingOverlayProps) {
  const spin = useRef(new Animated.Value(0)).current;

  useEffect(() => {
    const loop = Animated.loop(
      Animated.timing(spin, {
        toValue: 1,
        duration: 900,
        easing: Easing.linear,
        useNativeDriver: Platform.OS !== 'web',
      }),
    );
    loop.start();
    return () => loop.stop();
  }, [spin]);

  const rotate = spin.interpolate({
    inputRange: [0, 1],
    outputRange: ['0deg', '360deg'],
  });

  return (
    <View
      testID={testID}
      accessibilityRole="progressbar"
      accessibilityLabel={`${PROCESSING_OVERLAY_TITLE} ${PROCESSING_OVERLAY_SUBTITLE}`}
      style={styles.overlay}
    >
      <Animated.View
        testID={testID ? `${testID}-spinner` : undefined}
        style={[styles.spinner, { transform: [{ rotate }] }]}
      />
      <Text allowFontScaling={false} style={styles.title}>
        {PROCESSING_OVERLAY_TITLE}
      </Text>
      <Text allowFontScaling={false} style={styles.subtitle}>
        {PROCESSING_OVERLAY_SUBTITLE}
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  overlay: {
    position: 'absolute',
    top: 0,
    right: 0,
    bottom: 0,
    left: 0,
    borderRadius: 12,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: 'rgba(112,112,112,0.86)',
  },
  spinner: {
    width: 32,
    height: 32,
    borderRadius: 16,
    borderWidth: 2.6,
    borderColor: 'rgba(255,255,255,0.24)',
    borderTopColor: '#FFFFFF',
    borderRightColor: '#FFFFFF',
    borderBottomColor: '#FFFFFF',
  },
  title: {
    marginTop: 13,
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 15.5,
    lineHeight: 20,
    textAlign: 'center',
  },
  subtitle: {
    marginTop: 4,
    color: 'rgba(255,255,255,0.86)',
    fontFamily: fonts.regular,
    fontSize: 12.5,
    lineHeight: 17,
    textAlign: 'center',
  },
});
