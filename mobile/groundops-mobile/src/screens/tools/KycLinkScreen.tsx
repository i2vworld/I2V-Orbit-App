import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { Alert, Linking, Pressable, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import ScreenHeader from '../../components/common/ScreenHeader';
import { fonts } from '../../constants/theme';
import type { AppStackParamList } from '../../navigation/AppNavigator';

type Props = NativeStackScreenProps<AppStackParamList, 'KycLink'>;

const KYC_URL = process.env.EXPO_PUBLIC_KYC_URL?.trim() || '';

export default function KycLinkScreen({ navigation }: Props) {
  const open = async () => {
    if (!KYC_URL) {
      return;
    }
    try {
      const supported = await Linking.canOpenURL(KYC_URL);
      if (!supported) {
        Alert.alert('KYC Link', 'The configured KYC link cannot be opened on this device.');
        return;
      }
      await Linking.openURL(KYC_URL);
    } catch {
      Alert.alert('KYC Link', 'The KYC link could not be opened.');
    }
  };

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <ScreenHeader title="KYC Link" onBack={() => navigation.goBack()} />
      <View style={styles.content}>
        <View style={styles.card}>
          <Text style={styles.title}>KYC verification</Text>
          <Text style={styles.copy}>
            {KYC_URL
              ? 'Open the configured KYC link for this deployment.'
              : 'No KYC URL is configured for this local build. No fake KYC status or link is shown.'}
          </Text>
          {KYC_URL ? (
            <Pressable onPress={() => void open()} style={styles.button}>
              <Text style={styles.buttonText}>Open KYC Link</Text>
            </Pressable>
          ) : null}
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
  button: { minHeight: 44, alignItems: 'center', justifyContent: 'center', borderRadius: 8, backgroundColor: '#E00000' },
  buttonText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 13 },
});