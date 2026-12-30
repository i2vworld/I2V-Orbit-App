import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import ScreenHeader from '../../components/common/ScreenHeader';
import { KYC_URL } from '../../config/environment';
import { fonts } from '../../constants/theme';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { openKycLink } from '../../utils/kycLink';

type Props = NativeStackScreenProps<AppStackParamList, 'KycLink'>;

export default function KycLinkScreen({ navigation }: Props) {
  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <ScreenHeader title="KYC Link" onBack={() => navigation.goBack()} />
      <View style={styles.content}>
        <View style={styles.card}>
          <Text style={styles.title}>KYC verification</Text>
          <Text style={styles.copy}>
            Open the I2V KYC page to complete or update your KYC details.
          </Text>
          <Text style={styles.url} selectable>
            {KYC_URL}
          </Text>
          <Pressable
            onPress={() => {
              void openKycLink();
            }}
            accessibilityRole="link"
            accessibilityLabel="Open KYC Link"
            testID="open-kyc-link-button"
            style={({ pressed }) => [styles.button, pressed ? styles.buttonPressed : null]}
          >
            <Text style={styles.buttonText}>Open KYC Link</Text>
          </Pressable>
        </View>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F3F5F8' },
  content: { padding: 18 },
  card: { padding: 18, borderRadius: 14, borderWidth: 1, borderColor: '#E2E8F0', backgroundColor: '#FFFFFF', gap: 12 },
  title: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 17 },
  copy: { color: '#64748B', fontFamily: fonts.regular, fontSize: 12.5, lineHeight: 18 },
  url: { color: '#1D4ED8', fontFamily: fonts.regular, fontSize: 12, lineHeight: 17 },
  button: { minHeight: 44, alignItems: 'center', justifyContent: 'center', borderRadius: 8, backgroundColor: '#D71920' },
  buttonPressed: { backgroundColor: '#D71920' },
  buttonText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 13 },
});
