import { useEffect, useRef } from 'react';
import {
  Animated,
  Easing,
  Image,
  StyleSheet,
  Text,
  View,
  useWindowDimensions,
} from 'react-native';
import { fonts } from '../../constants/theme';

const LOGO_SOURCE = require('../../assets/images/i2v-logo.png');

interface LoadingScreenProps {
  message?: string;
}

/**
 * I2V Orbit loading screen — mirrors the website workspace loader:
 * white canvas, soft red orbit corner accents, I2V + Orbit lockup,
 * tagline, indeterminate progress bar and "Powered by I2V" footer.
 */
export default function LoadingScreen({
  message = 'Loading your workspace...',
}: LoadingScreenProps) {
  const { width } = useWindowDimensions();
  const progress = useRef(new Animated.Value(0)).current;
  const fade = useRef(new Animated.Value(0)).current;

  useEffect(() => {
    Animated.timing(fade, {
      toValue: 1,
      duration: 420,
      easing: Easing.out(Easing.quad),
      useNativeDriver: true,
    }).start();

    Animated.loop(
      Animated.timing(progress, {
        toValue: 1,
        duration: 1350,
        easing: Easing.inOut(Easing.ease),
        useNativeDriver: true,
      }),
    ).start();
    progress.setValue(0);
    return () => {
      progress.stopAnimation();
    };
  }, [fade, progress]);

  const barWidth = 212;
  const fillWidth = 78;
  const translateX = progress.interpolate({
    inputRange: [0, 1],
    outputRange: [-fillWidth, barWidth],
  });
  const cornerSize = Math.min(Math.max(width * 0.62, 190), 420);

  return (
    <View style={styles.screen} accessibilityRole="progressbar" accessibilityLabel="Loading I2V Orbit">
      {/* Corner orbit accents */}
      <View pointerEvents="none" style={[styles.corner, { top: -cornerSize * 0.36, left: -cornerSize * 0.36 }]}>
        <View
          style={[
            styles.cornerCircle,
            {
              width: cornerSize,
              height: cornerSize,
              borderRadius: cornerSize / 2,
              borderWidth: Math.max(cornerSize * 0.085, 14),
              borderColor: 'rgba(227,24,55,0.055)',
            },
          ]}
        />
        <View
          style={[
            styles.cornerRing,
            {
              width: cornerSize * 1.18,
              height: cornerSize * 1.18,
              borderRadius: cornerSize * 0.59,
              borderWidth: 1,
              borderColor: 'rgba(227,24,55,0.10)',
              top: -cornerSize * 0.09,
              left: -cornerSize * 0.09,
            },
          ]}
        />
        <View
          style={[
            styles.cornerRing,
            {
              width: cornerSize * 0.86,
              height: cornerSize * 0.86,
              borderRadius: cornerSize * 0.43,
              borderWidth: 1,
              borderColor: 'rgba(240,120,135,0.22)',
              top: cornerSize * 0.07,
              left: cornerSize * 0.07,
            },
          ]}
        />
      </View>
      <View
        pointerEvents="none"
        style={[styles.cornerBottom, { bottom: -cornerSize * 0.36, right: -cornerSize * 0.36 }]}
      >
        <View
          style={[
            styles.cornerCircle,
            {
              width: cornerSize,
              height: cornerSize,
              borderRadius: cornerSize / 2,
              borderWidth: Math.max(cornerSize * 0.085, 14),
              borderColor: 'rgba(227,24,55,0.05)',
            },
          ]}
        />
        <View
          style={[
            styles.cornerRing,
            {
              width: cornerSize * 1.14,
              height: cornerSize * 1.14,
              borderRadius: cornerSize * 0.57,
              borderWidth: 1,
              borderColor: 'rgba(240,120,135,0.20)',
              top: -cornerSize * 0.07,
              left: -cornerSize * 0.07,
            },
          ]}
        />
      </View>

      <Animated.View style={[styles.main, { opacity: fade }]}>
        <View style={styles.lockup}>
          <Image source={LOGO_SOURCE} style={styles.logo} resizeMode="contain" accessibilityLabel="I2V" />
          <View style={styles.orbitWrap}>
            <View style={styles.orbitRing} pointerEvents="none" />
            <View style={styles.orbitDot} pointerEvents="none" />
            <Text allowFontScaling={false} style={styles.orbitWord} numberOfLines={1}>
              Orbit
            </Text>
          </View>
        </View>

        <Text allowFontScaling={false} style={styles.tagline} numberOfLines={1} adjustsFontSizeToFit>
          One Platform. Complete Operations.
        </Text>

        <View style={styles.progressGroup}>
          <Text allowFontScaling={false} style={styles.loadingText}>
            {message}
          </Text>
          <View style={[styles.progressTrack, { width: barWidth }]}>
            <Animated.View
              style={[
                styles.progressFill,
                { width: fillWidth, transform: [{ translateX }] },
              ]}
            />
          </View>
        </View>
      </Animated.View>

      <View style={styles.footer} pointerEvents="none">
        <View style={styles.footerLine} />
        <Text allowFontScaling={false} style={styles.footerText}>
          Powered by
        </Text>
        <Text allowFontScaling={false} style={[styles.footerText, styles.footerBrand]}>
          I2V
        </Text>
        <View style={styles.footerLine} />
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    backgroundColor: '#FFFFFF',
    overflow: 'hidden',
    alignItems: 'center',
    justifyContent: 'center',
    minHeight: 200,
  },
  corner: {
    position: 'absolute',
    zIndex: 0,
  },
  cornerBottom: {
    position: 'absolute',
    zIndex: 0,
  },
  cornerCircle: {
    position: 'absolute',
    top: 0,
    left: 0,
  },
  cornerRing: {
    position: 'absolute',
  },
  main: {
    zIndex: 1,
    width: '100%',
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 24,
    paddingTop: 24,
  },
  lockup: {
    flexDirection: 'row',
    alignItems: 'flex-end',
    justifyContent: 'center',
  },
  logo: {
    width: 100,
    height: 74,
  },
  orbitWrap: {
    marginLeft: 4,
    marginBottom: 8,
    paddingHorizontal: 12,
    paddingVertical: 6,
    alignItems: 'center',
    justifyContent: 'center',
  },
  orbitRing: {
    position: 'absolute',
    top: 6,
    bottom: 4,
    left: -8,
    right: -8,
    borderRadius: 40,
    borderWidth: 2.6,
    borderColor: 'rgba(227,24,55,0.82)',
    transform: [{ rotate: '-12deg' }],
  },
  orbitDot: {
    position: 'absolute',
    top: 1,
    right: 6,
    width: 8,
    height: 8,
    borderRadius: 4,
    backgroundColor: '#E31837',
  },
  orbitWord: {
    color: '#242424',
    fontFamily: fonts.bold,
    fontSize: 33,
    letterSpacing: -1.4,
    lineHeight: 39,
  },
  tagline: {
    marginTop: 18,
    color: '#626262',
    fontFamily: fonts.bold,
    fontSize: 11.5,
    letterSpacing: 0.8,
    textTransform: 'uppercase',
    textAlign: 'center',
  },
  progressGroup: {
    marginTop: 46,
    alignItems: 'center',
  },
  loadingText: {
    color: '#626262',
    fontFamily: fonts.regular,
    fontSize: 13.5,
  },
  progressTrack: {
    marginTop: 12,
    height: 4,
    borderRadius: 2,
    backgroundColor: '#FCE8EB',
    overflow: 'hidden',
  },
  progressFill: {
    height: 4,
    borderRadius: 2,
    backgroundColor: '#E31837',
  },
  footer: {
    position: 'absolute',
    left: 0,
    right: 0,
    bottom: 30,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 12,
  },
  footerLine: {
    width: 36,
    height: 1,
    backgroundColor: '#E5E7EB',
  },
  footerText: {
    color: '#626262',
    fontFamily: fonts.regular,
    fontSize: 12.5,
  },
  footerBrand: {
    color: '#242424',
    fontFamily: fonts.bold,
  },
  footerSpacer: {
    height: 46,
  },
});
