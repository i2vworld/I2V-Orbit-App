import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import Ionicons from '@expo/vector-icons/Ionicons';
import { StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import ScreenHeader from '../../components/common/ScreenHeader';
import { WEATHER } from '../../config/environment';
import { fonts } from '../../constants/theme';
import type { AppStackParamList } from '../../navigation/AppNavigator';

type Props = NativeStackScreenProps<AppStackParamList, 'WeatherDetails'>;

export default function WeatherDetailsScreen({ navigation }: Props) {
  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <ScreenHeader title="Weather Details" onBack={() => navigation.goBack()} />
      <View style={styles.content}>
        <View style={styles.card}>
          <View style={styles.iconCircle}>
            <Ionicons name="sunny" size={44} color="#D97706" />
          </View>
          <Text style={styles.temperature}>{WEATHER.temperatureC}°</Text>
          <Text style={styles.condition}>Sunny · configured display</Text>
          <Text style={styles.copy}>
            The restored GroundOps backend has no live weather provider. This
            value is the configured mobile display value and is not presented as
            a live reading.
          </Text>
        </View>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F3F5F8' },
  content: { padding: 18 },
  card: {
    alignItems: 'center',
    padding: 24,
    borderRadius: 16,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
    gap: 8,
  },
  iconCircle: {
    width: 86,
    height: 86,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 43,
    backgroundColor: '#FEF3C7',
  },
  temperature: { marginTop: 8, color: '#0F172A', fontFamily: fonts.bold, fontSize: 42 },
  condition: { color: '#475569', fontFamily: fonts.regular, fontSize: 14 },
  copy: {
    marginTop: 12,
    color: '#94A3B8',
    fontFamily: fonts.regular,
    fontSize: 12,
    lineHeight: 18,
    textAlign: 'center',
  },
});