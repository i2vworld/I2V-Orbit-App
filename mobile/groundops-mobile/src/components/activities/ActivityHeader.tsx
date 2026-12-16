import Ionicons from '@expo/vector-icons/Ionicons';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { fonts } from '../../constants/theme';

interface ActivityHeaderProps {
  title: string;
  subtitle?: string;
  onBack: () => void;
  centered?: boolean;
  compact?: boolean;
}

function compactTitleSize(title: string): number {
  const length = title.trim().length;
  if (length > 34) return 15;
  if (length > 30) return 17;
  return 19;
}

export default function ActivityHeader({ title, subtitle, onBack, centered = false, compact = false }: ActivityHeaderProps) {
  const titleSize = compact ? compactTitleSize(title) : 22;
  return (
    <View style={[styles.header, compact ? styles.headerCompact : null, centered ? styles.headerCentered : null]}>
      <Pressable
        onPress={onBack}
        accessibilityRole="button"
        accessibilityLabel="Back"
        style={[styles.back, centered ? styles.backAbsolute : null]}
      >
        <Ionicons name="chevron-back" size={26} color="#FFFFFF" />
      </Pressable>
      <View style={[styles.titleBlock, !centered && subtitle ? styles.titleBlockWithSubtitle : null, centered ? styles.titleBlockCentered : null]}>
        <Text
          allowFontScaling={false}
          style={[
            styles.title,
            compact ? styles.titleCompact : null,
            compact ? { fontSize: titleSize, lineHeight: titleSize + 4 } : null,
          ]}
          numberOfLines={compact ? 1 : undefined}
          adjustsFontSizeToFit={compact}
          minimumFontScale={0.8}
        >
          {title}
        </Text>
        {subtitle ? (
          <Text allowFontScaling={false} style={[styles.subtitle, compact ? styles.subtitleCompact : null]} numberOfLines={1}>
            {subtitle}
          </Text>
        ) : null}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  header: {
    minHeight: 64.5,
    paddingTop: 6.4,
    paddingLeft: 15,
    paddingRight: 18,
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: '#000000',
  },
  back: {
    width: 26,
    height: 40,
    alignItems: 'flex-start',
    justifyContent: 'center',
  },
  titleBlock: {
    flex: 1,
    minWidth: 0,
    marginLeft: 34,
    justifyContent: 'center',
  },
  titleBlockWithSubtitle: {
    marginLeft: 37.2,
  },
  headerCompact: {
    minHeight: 60,
    paddingTop: 4,
  },
  titleCompact: {
    fontSize: 19,
    lineHeight: 23,
  },
  subtitleCompact: {
    color: '#B8B8B8',
    fontSize: 15,
    lineHeight: 18,
  },
  headerCentered: {
    justifyContent: 'center',
  },
  backAbsolute: {
    position: 'absolute',
    left: 15,
    top: 0,
    bottom: 0,
  },
  titleBlockCentered: {
    marginLeft: 0,
    paddingHorizontal: 34,
    alignItems: 'center',
  },
  title: {
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 22,
    lineHeight: 26,
  },
  subtitle: {
    marginTop: 0,
    color: '#FFFFFF',
    fontFamily: fonts.regular,
    fontSize: 16,
    lineHeight: 18,
  },
});