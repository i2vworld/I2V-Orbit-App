import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import ScreenHeader from '../../components/common/ScreenHeader';
import { TAMBOLA_URL } from '../../config/environment';
import { fonts } from '../../constants/theme';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { openTambolaLink } from '../../utils/tambolaLink';

type Props = NativeStackScreenProps<AppStackParamList, 'Tambola'>;

export default function TambolaScreen({ navigation }: Props) {
  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <ScreenHeader title="Tambola" onBack={() => navigation.goBack()} />
      <View style={styles.content}>
        <View style={styles.card}>
          <Text style={styles.title}>Tambola</Text>
          <Text style={styles.copy}>
            Open the Tambola web app to join or manage a Tambola game.
          </Text>
          <Text style={styles.url} selectable>
            {TAMBOLA_URL}
          </Text>
          <Pressable
            onPress={() => {
              void openTambolaLink();
            }}
            accessibilityRole="link"
            accessibilityLabel="Open Tambola"
            testID="open-tambola-link-button"
            style={({ pressed }) => [styles.button, pressed ? styles.buttonPressed : null]}
          >
            <Text style={styles.buttonText}>Open Tambola</Text>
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
  url: { color: '#1E5FA8', fontFamily: fonts.regular, fontSize: 12, lineHeight: 17 },
  button: { minHeight: 44, alignItems: 'center', justifyContent: 'center', borderRadius: 8, backgroundColor: '#D71920' },
  buttonPressed: { backgroundColor: '#B3141A' },
  buttonText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 13 },
});
