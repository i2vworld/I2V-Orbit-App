import { Image, Pressable, StyleSheet, Text, View, type ImageSourcePropType } from 'react-native';
import { fonts } from '../../constants/theme';
import type { FeatureDefinition } from '../../features/featureRegistry';

interface DashboardFeatureGridProps {
  features: FeatureDefinition[];
  onPress: (feature: FeatureDefinition) => void;
}

const FEATURE_ICONS: Record<string, ImageSourcePropType> = {
  FT0029: require('../../assets/images/feature-cp-demo.png'),
  FT0030: require('../../assets/images/feature-seed-demo.png'),
  FT0031: require('../../assets/images/feature-expenses.png'),
  FT0032: require('../../assets/images/feature-leaves.png'),
};

export default function DashboardFeatureGrid({
  features,
  onPress,
}: DashboardFeatureGridProps) {
  if (features.length === 0) {
    return null;
  }

  return (
    <View style={styles.card} testID="dashboard-feature-grid">
      {features.map((feature) => (
        <Pressable
          key={feature.featureId}
          onPress={() => onPress(feature)}
          accessibilityRole="button"
          accessibilityLabel={feature.label}
          testID={`feature-${feature.featureId}`}
          style={({ pressed }) => [styles.tile, pressed ? styles.pressed : null]}
        >
          <View style={styles.iconBox}>
            <Image
              source={FEATURE_ICONS[feature.featureId]}
              resizeMode="contain"
              style={styles.icon}
            />
          </View>
          <Text allowFontScaling={false} style={styles.label}>
            {feature.label}
          </Text>
        </Pressable>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  card: {
    minHeight: 126,
    marginHorizontal: 12.5,
    marginBottom: 16,
    paddingTop: 24,
    paddingBottom: 17,
    paddingHorizontal: 10,
    flexDirection: 'row',
    borderRadius: 18,
    borderWidth: 1,
    borderColor: '#E5E6E8',
    backgroundColor: '#FFFFFF',
    shadowColor: '#000000',
    shadowOffset: { width: 0, height: 4 },
    shadowOpacity: 0.04,
    shadowRadius: 10,
    elevation: 1,
  },
  tile: {
    flex: 1,
    alignItems: 'center',
    borderRadius: 12,
  },
  pressed: { backgroundColor: '#F7F7F8' },
  iconBox: {
    width: 53,
    height: 53,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 15,
    borderWidth: 1,
    borderColor: '#E5E6E8',
    backgroundColor: '#F2F3F5',
    overflow: 'hidden',
  },
  icon: {
    width: 49,
    height: 49,
  },
  label: {
    marginTop: 7.2,
    color: '#181A1D',
    fontFamily: fonts.bold,
    fontSize: 12.5,
    lineHeight: 19,
    textAlign: 'center',
  },
});