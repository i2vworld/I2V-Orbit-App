import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useState } from 'react';
import {
  ActivityIndicator,
  KeyboardAvoidingView,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { FeatureGate } from '../../components/auth/FeatureGuard';
import WorkspaceHeader from '../../components/common/WorkspaceHeader';
import FormField from '../../components/forms/FormField';
import { fonts } from '../../constants/theme';
import { useToast } from '../../contexts/ToastContext';
import { useAuth } from '../../hooks/useAuth';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import {
  OFFLINE_SAVED_MESSAGE,
  OfflineStorageError,
  createDemoResilient,
} from '../../services/offline/offlineMutations';

type Props = NativeStackScreenProps<AppStackParamList, 'AddDemo'>;

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  if (error instanceof OfflineStorageError) {
    return error.message;
  }
  return 'The demo could not be saved.';
}

function todayIso(): string {
  return new Date().toISOString().slice(0, 10);
}

export default function AddDemoScreen({ navigation, route }: Props) {
  const { source } = route.params;
  const { session } = useAuth();
  const { showSuccess, showError } = useToast();
  const [farmerName, setFarmerName] = useState('');
  const [farmerMobile, setFarmerMobile] = useState('');
  const [crop, setCrop] = useState('');
  const [brand, setBrand] = useState('');
  const [acres, setAcres] = useState('');
  const [demoDate, setDemoDate] = useState(todayIso());
  const [saving, setSaving] = useState(false);

  const save = async () => {
    if (saving) {
      return;
    }
    if (!farmerName.trim() || !crop.trim()) {
      showError('Farmer name and crop are required.', 'Demo not saved');
      return;
    }
    setSaving(true);
    try {
      const result = await createDemoResilient(session?.username ?? '', {
        source,
        farmerName: farmerName.trim(),
        farmerMobile: farmerMobile.trim(),
        crop: crop.trim(),
        brand: brand.trim(),
        acres: acres.trim(),
        demoDate: demoDate.trim(),
        remarks: '',
      });
      if (result.queued) {
        showSuccess(result.message || OFFLINE_SAVED_MESSAGE);
      } else {
        showSuccess(result.message || 'Demo saved successfully.');
      }
      navigation.goBack();
    } catch (error) {
      showError(messageFor(error), 'Demo not saved');
    } finally {
      setSaving(false);
    }
  };

  const featureId = source === 'CP' ? 'FT0029' : 'FT0030';
  const title = source === 'CP' ? 'Add CP Demo' : 'Add Seed Demo';

  return (
    <FeatureGate featureId={featureId}>
      <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
        <WorkspaceHeader title={title} onBack={() => navigation.goBack()} />
        <KeyboardAvoidingView
          style={styles.flex}
          behavior={Platform.OS === 'ios' ? 'padding' : undefined}
        >
          <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
            <Text allowFontScaling={false} style={styles.heading}>
              Demo details
            </Text>
            <Text allowFontScaling={false} style={styles.caption}>
              Save a new {source === 'CP' ? 'CP' : 'seed'} demo for this account.
            </Text>
            <FormField
              label="Farmer name"
              required
              value={farmerName}
              onChangeText={setFarmerName}
              placeholder="Enter farmer name"
            />
            <FormField
              label="Farmer mobile"
              value={farmerMobile}
              onChangeText={setFarmerMobile}
              keyboardType="phone-pad"
              placeholder="Enter mobile number"
            />
            <FormField
              label="Crop"
              required
              value={crop}
              onChangeText={setCrop}
              placeholder="Enter crop"
            />
            <FormField
              label="Brand"
              value={brand}
              onChangeText={setBrand}
              placeholder="Enter brand"
            />
            <FormField
              label="Acres"
              value={acres}
              onChangeText={setAcres}
              keyboardType="decimal-pad"
              placeholder="Enter acres"
            />
            <FormField
              label="Demo date"
              value={demoDate}
              onChangeText={setDemoDate}
              placeholder="YYYY-MM-DD"
              keyboardType="numbers-and-punctuation"
            />
            <Pressable
              onPress={() => {
                void save();
              }}
              disabled={saving}
              accessibilityRole="button"
              accessibilityLabel="Save demo"
              style={[styles.save, saving ? styles.saveDisabled : null]}
            >
              {saving ? (
                <ActivityIndicator size="small" color="#FFFFFF" />
              ) : (
                <Text style={styles.saveText}>Save demo</Text>
              )}
            </Pressable>
          </ScrollView>
        </KeyboardAvoidingView>
      </SafeAreaView>
    </FeatureGate>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F3F5F8' },
  flex: { flex: 1 },
  content: { padding: 16, gap: 13, paddingBottom: 30 },
  heading: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 18 },
  caption: { marginTop: -6, color: '#64748B', fontFamily: fonts.regular, fontSize: 12.5 },
  save: {
    minHeight: 48,
    marginTop: 5,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 10,
    backgroundColor: '#D71920',
  },
  saveDisabled: { opacity: 0.65 },
  saveText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 14 },
});