import { Image, StyleSheet, View } from 'react-native';
import { WEATHER } from '../../config/environment';
import CloudSyncButton from './CloudSyncButton';
import ProfileButton from './ProfileButton';
import WeatherPill from './WeatherPill';

const LOGO_SOURCE = require('../../assets/images/i2v-logo.png');

interface DashboardHeaderProps {
  onCloudPress: () => void;
  onProfilePress: () => void;
}

export default function DashboardHeader({
  onCloudPress,
  onProfilePress,
}: DashboardHeaderProps) {
  return (
    <View style={styles.header}>
      <Image
        testID="dashboard-logo"
        source={LOGO_SOURCE}
        resizeMode="stretch"
        accessibilityLabel="I2V"
        style={styles.logo}
      />
      <View style={styles.actions}>
        <CloudSyncButton onPress={onCloudPress} />
        <WeatherPill temperatureC={WEATHER.temperatureC} />
        <ProfileButton onPress={onProfilePress} />
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  header: {
    minHeight: 60,
    paddingLeft: 54,
    paddingRight: 17,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    backgroundColor: '#FFFFFF',
  },
  logo: {
    width: 52.5,
    height: 40.5,
    marginBottom: 14,
  },
  actions: {
    top: 5,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
  },
});