import Ionicons from '@expo/vector-icons/Ionicons';
import { StyleSheet, Text, View } from 'react-native';
import { fonts } from '../../constants/theme';

interface WeatherPillProps {
  temperatureC: number;
}

export default function WeatherPill({ temperatureC }: WeatherPillProps) {
  return (
    <View
      style={styles.pill}
      accessibilityLabel={`Configured weather ${temperatureC} degrees Celsius`}
    >
      <Ionicons name="cloud" size={20} color="#FFFFFF" />
      <Text allowFontScaling={false} style={styles.temperature}>
        {temperatureC}{'\u00B0'}
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  pill: {
    width: 78,
    height: 40,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 5,
    borderRadius: 20,
    backgroundColor: '#1D4ED8',
  },
  temperature: {
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 15,
  },
});