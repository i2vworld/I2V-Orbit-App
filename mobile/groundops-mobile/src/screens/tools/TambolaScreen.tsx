import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import ScreenHeader from '../../components/common/ScreenHeader';
import { fonts } from '../../constants/theme';
import type { AppStackParamList } from '../../navigation/AppNavigator';

type Props = NativeStackScreenProps<AppStackParamList, 'Tambola'>;

export default function TambolaScreen({ navigation }: Props) {
  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <ScreenHeader title="Tambola" onBack={() => navigation.goBack()} />
      <View style={styles.content}>
        <View style={styles.card}>
          <Text style={styles.title}>Tambola module unavailable locally</Text>
          <Text style={styles.copy}>
            The Tambola feature (FT0099) is granted for this account, but the
            restored backend does not expose a Tambola API or data store. This
            screen intentionally does not fabricate a game or records.
          </Text>
        </View>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F5F6F7' },
  content: { padding: 18 },
  card: { padding: 18, borderRadius: 14, borderWidth: 1, borderColor: '#E3E5E8', backgroundColor: '#FFFFFF', gap: 12 },
  title: { color: '#17191C', fontFamily: fonts.bold, fontSize: 17 },
  copy: { color: '#69727D', fontFamily: fonts.regular, fontSize: 12.5, lineHeight: 18 },
});