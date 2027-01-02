import { LinearGradient } from 'expo-linear-gradient';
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
const CORNER_SOURCE = require('../../assets/images/loading-corner.png');
const ACCENT_SOURCE = require('../../assets/images/loading-orbit-accent.png');

const LOGO_RATIO = 370 / 276;
const CORNER_RATIO = 470 / 560;
const ACCENT_RATIO = 260 / 440;

interface LoadingScreenProps {
  message?: string;
  testID?: string;
}

/**
 * I2V Orbit loading screen — faithful port of the website workspace loader:
 * white canvas, pink/red orbit corner artwork, I2V mark + red "Orbit" wordmark
 * with orbit accent, tagline, "Loading your workspace..." with wide pink
 * progress bar and the "Powered by I2V" footer.
 */
export default function LoadingScreen({
  message = 'Loading your workspace...',
  testID,
}: LoadingScreenProps) {
  const { width, height } = useWindowDimensions();
  const progress = useRef(new Animated.Value(0)).current;
  const fade = useRef(new Animated.Value(0)).current;

  useEffect(() => {
    Animated.timing(fade, {
      toValue: 1,
      duration: 320,
      easing: Easing.out(Easing.quad),
      useNativeDriver: true,
    }).start();

    const loop = Animated.loop(
      Animated.timing(progress, {
        toValue: 1,
        duration: 1550,
        easing: Easing.bezier(0.45, 0.05, 0.55, 0.95),
        useNativeDriver: true,
      }),
    );
    progress.setValue(0);
    loop.start();
    return () => {
      loop.stop();
    };
  }, [fade, progress]);

  const wordSize = width <= 360 ? 48 : 54;
  const wordWidth = Math.ceil(wordSize * 2.65);
  const markHeight = wordSize * 1.52;
  const markWidth = markHeight * LOGO_RATIO;
  const accentWidth = wordSize * 4.4;
  const accentHeight = accentWidth * ACCENT_RATIO;
  const cornerWidth = Math.min(Math.max(width * 0.29, 160), 520);
  const cornerHeight = cornerWidth * CORNER_RATIO;
  const progressWidth = Math.min(Math.max(width * 0.7, 260), 620, width - 44);
  const progressHeight = width < 560 ? 11 : 12;
  const fillWidth = progressWidth * 0.44;
  const footerLineWidth = Math.min(Math.max(width * 0.1, 28), 140);
  const footerBottom = Math.min(Math.max(height * 0.075, 34), 84);

  const translateX = progress.interpolate({
    inputRange: [0, 1],
    outputRange: [-fillWidth, progressWidth],
  });

  return (
    <View
      style={styles.screen}
      testID={testID}
      accessibilityRole="progressbar"
      accessibilityLabel="Loading I2V Orbit"
    >
      {/* Corner orbit artwork (top-left + rotated bottom-right) */}
      <View pointerEvents="none" style={StyleSheet.absoluteFill}>
        <Image
          source={CORNER_SOURCE}
          style={[styles.corner, { width: cornerWidth, height: cornerHeight }]}
          resizeMode="contain"
        />
        <Image
          source={CORNER_SOURCE}
          style={[
            styles.cornerBottom,
            { width: cornerWidth, height: cornerHeight, transform: [{ rotate: '180deg' }] },
          ]}
          resizeMode="contain"
        />
      </View>

      <Animated.View style={[styles.main, { opacity: fade }]}>
        <View
          style={[
            styles.lockup,
            {
              paddingTop: wordSize * 0.03,
              paddingBottom: wordSize * 0.18,
              paddingLeft: wordSize * 0.06,
              paddingRight: wordSize * 0.42,
            },
          ]}
        >
          <Image
            source={LOGO_SOURCE}
            style={{ width: markWidth, height: markHeight }}
            resizeMode="contain"
            accessibilityLabel="I2V"
          />
          <View style={[styles.orbitWord, { marginLeft: wordSize * 0.015, width: wordWidth }]}>
            <Image
              source={ACCENT_SOURCE}
              pointerEvents="none"
              style={[
                styles.accent,
                {
                  width: accentWidth,
                  height: accentHeight,
                  top: -wordSize * 0.82,
                  left: -wordSize * 0.62,
                },
              ]}
              resizeMode="contain"
            />
            <Text
              allowFontScaling={false}
              numberOfLines={1}
              style={[
                styles.wordmark,
                {
                  width: wordWidth,
                  fontSize: wordSize,
                  lineHeight: Math.round(wordSize * 1.05),
                  letterSpacing: -wordSize * 0.055,
                },
              ]}
            >
              Orbit
            </Text>
          </View>
        </View>

        <Text allowFontScaling={false} style={styles.tagline} numberOfLines={1}>
          One Platform. Complete Operations.
        </Text>

        <View style={styles.progressGroup}>
          <Text
            allowFontScaling={false}
            style={[styles.loadingText, { maxWidth: width - 28 }]}
            numberOfLines={1}
            adjustsFontSizeToFit
          >
            {message}
          </Text>
          <LinearGradient
            colors={['#F7C9D0', '#FBDFE4', '#FDF0F2']}
            locations={[0, 0.52, 1]}
            start={{ x: 0, y: 0.5 }}
            end={{ x: 1, y: 0.5 }}
            style={[
              styles.progressTrack,
              { width: progressWidth, height: progressHeight, borderRadius: progressHeight / 2 },
            ]}
          >
            <Animated.View
              style={[
                styles.progressFillWrap,
                {
                  width: fillWidth,
                  height: progressHeight,
                  borderRadius: progressHeight / 2,
                  transform: [{ translateX }],
                },
              ]}
            >
              <LinearGradient
                colors={['#C4000F', '#E31837', '#FF4255']}
                locations={[0, 0.45, 1]}
                start={{ x: 0, y: 0.5 }}
                end={{ x: 1, y: 0.5 }}
                style={[
                  styles.progressFill,
                  { borderRadius: progressHeight / 2 },
                ]}
              />
            </Animated.View>
          </LinearGradient>
        </View>
      </Animated.View>

      <View pointerEvents="none" style={[styles.footer, { bottom: footerBottom }]}>
        <LinearGradient
          colors={['rgba(36,36,36,0)', 'rgba(36,36,36,0.24)']}
          start={{ x: 0, y: 0.5 }}
          end={{ x: 1, y: 0.5 }}
          style={{ width: footerLineWidth, height: 1 }}
        />
        <View style={styles.footerTextRow}>
          <Text allowFontScaling={false} numberOfLines={1} style={styles.footerText}>
            Powered by
          </Text>
          <Text
            allowFontScaling={false}
            numberOfLines={1}
            style={[styles.footerText, styles.footerBrand]}
          >
            I2V
          </Text>
        </View>
        <LinearGradient
          colors={['rgba(36,36,36,0.24)', 'rgba(36,36,36,0)']}
          start={{ x: 0, y: 0.5 }}
          end={{ x: 1, y: 0.5 }}
          style={{ width: footerLineWidth, height: 1 }}
        />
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
  },
  corner: {
    position: 'absolute',
    top: 0,
    left: 0,
  },
  cornerBottom: {
    position: 'absolute',
    right: 0,
    bottom: 0,
  },
  main: {
    zIndex: 1,
    width: '100%',
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 20,
    paddingVertical: 28,
  },
  lockup: {
    flexDirection: 'row',
    alignItems: 'flex-end',
    justifyContent: 'center',
  },
  orbitWord: {
    position: 'relative',
    justifyContent: 'flex-end',
    flexShrink: 0,
  },
  accent: {
    position: 'absolute',
    zIndex: 1,
  },
  wordmark: {
    zIndex: 2,
    flexShrink: 0,
    color: '#E31837',
    fontFamily: fonts.bold,
    includeFontPadding: false,
  },
  tagline: {
    marginTop: 14,
    color: '#626262',
    fontFamily: fonts.regular,
    fontSize: 13,
    letterSpacing: 0.13,
    lineHeight: 19,
    textAlign: 'center',
  },
  progressGroup: {
    marginTop: 32,
    alignItems: 'center',
    gap: 16,
  },
  loadingText: {
    color: '#626262',
    fontFamily: fonts.regular,
    fontSize: 21,
    letterSpacing: -0.32,
    lineHeight: 28,
    textAlign: 'center',
  },
  progressTrack: {
    overflow: 'hidden',
    justifyContent: 'center',
  },
  progressFillWrap: {
    position: 'absolute',
    left: 0,
    top: 0,
    overflow: 'hidden',
    shadowColor: '#E31837',
    shadowOffset: { width: 0, height: 0 },
    shadowOpacity: 0.22,
    shadowRadius: 8,
    elevation: 3,
  },
  progressFill: {
    flex: 1,
  },
  footer: {
    position: 'absolute',
    left: 0,
    right: 0,
    zIndex: 1,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 12,
    paddingHorizontal: 24,
  },
  footerTextRow: {
    flexDirection: 'row',
    alignItems: 'center',
    flexShrink: 0,
  },
  footerText: {
    color: '#626262',
    fontFamily: fonts.regular,
    fontSize: 12,
    letterSpacing: 0.06,
    lineHeight: 17,
    flexShrink: 0,
  },
  footerBrand: {
    marginLeft: 3,
    paddingRight: 1,
    minWidth: 26,
    color: '#E31837',
    fontFamily: fonts.bold,
    letterSpacing: 0.12,
  },
});
