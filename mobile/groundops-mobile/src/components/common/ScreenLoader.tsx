import { ActivityIndicator, StyleSheet, View } from 'react-native';
import { colors } from '../../constants/theme';

export default function ScreenLoader() {
  return (
    <View style={styles.container}>
      <ActivityIndicator size="small" color={colors.red} />
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: colors.background,
    alignItems: 'center',
    justifyContent: 'center',
  },
});
