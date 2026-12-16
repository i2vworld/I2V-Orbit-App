import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { ActivityIndicator, Pressable, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import ScreenHeader from '../../components/common/ScreenHeader';
import { APP_VERSION } from '../../constants/appInfo';
import { API_BASE_URL } from '../../config/environment';
import { fonts } from '../../constants/theme';
import { useAuth } from '../../hooks/useAuth';
import type { AppStackParamList } from '../../navigation/AppNavigator';

type Props = NativeStackScreenProps<AppStackParamList, 'Utilities'>;

export default function UtilitiesScreen({ navigation }: Props) {
  const { session, permissions, permissionLoading, refreshPermissions } = useAuth();
  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <ScreenHeader title="Utilities" onBack={() => navigation.goBack()} />
      <View style={styles.content}>
        <View style={styles.card}>
          <Text style={styles.title}>GroundOps utility information</Text>
          <Row label="API endpoint" value={API_BASE_URL} />
          <Row label="App version" value={APP_VERSION} />
          <Row label="Account" value={session?.username || '—'} />
          <Row label="Role" value={session?.role || '—'} />
          <Row
            label="Permissions"
            value={`${permissions?.grantedCount ?? 0} granted / ${permissions?.activeFeatures ?? 0} active`}
          />
          <Pressable
            onPress={() => void refreshPermissions()}
            disabled={permissionLoading}
            style={styles.button}
          >
            {permissionLoading ? (
              <ActivityIndicator size="small" color="#FFFFFF" />
            ) : (
              <Text style={styles.buttonText}>Refresh Permissions</Text>
            )}
          </Pressable>
          <Text style={styles.note}>
            No dedicated Utilities FeatureId exists in the live catalog; this
            authenticated utility screen is local read-only diagnostics.
          </Text>
        </View>
      </View>
    </SafeAreaView>
  );
}

function Row({ label, value }: { label: string; value: string }) {
  return (
    <View style={styles.row}>
      <Text style={styles.label}>{label}</Text>
      <Text style={styles.value} numberOfLines={2}>{value}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F5F6F7' },
  content: { padding: 18 },
  card: {
    padding: 18,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#E3E5E8',
    backgroundColor: '#FFFFFF',
    gap: 11,
  },
  title: { color: '#17191C', fontFamily: fonts.bold, fontSize: 17, marginBottom: 4 },
  row: { flexDirection: 'row', gap: 12 },
  label: { width: 92, color: '#8A9098', fontFamily: fonts.regular, fontSize: 11 },
  value: { flex: 1, color: '#24282D', fontFamily: fonts.regular, fontSize: 12 },
  button: {
    minHeight: 44,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 8,
    backgroundColor: '#E00000',
    marginTop: 6,
  },
  buttonText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 13 },
  note: { color: '#8A8F96', fontFamily: fonts.regular, fontSize: 11, lineHeight: 16 },
});