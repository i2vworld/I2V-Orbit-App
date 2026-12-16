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
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import ActivityHeader from '../../components/activities/ActivityHeader';
import FormField from '../../components/forms/FormField';
import { fonts } from '../../constants/theme';
import { useToast } from '../../contexts/ToastContext';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import { createActivity } from '../../services/api/workspaceService';

type Props = NativeStackScreenProps<AppStackParamList, 'ActivityForm'>;

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'The activity could not be saved.';
}

export default function AddActivityScreen({ navigation, route }: Props) {
  const { categoryId, categoryCode, categoryName, itemId, itemCode, itemName } = route.params;
  const { showSuccess, showError } = useToast();
  const [farmerName, setFarmerName] = useState('');
  const [farmerMobile, setFarmerMobile] = useState('');
  const [crop, setCrop] = useState('');
  const [brand, setBrand] = useState('');
  const [remarks, setRemarks] = useState('');
  const [saving, setSaving] = useState(false);

  const save = async () => {
    if (saving) {
      return;
    }
    if (!farmerName.trim()) {
      showError('Farmer name is required.', 'Activity not saved');
      return;
    }
    setSaving(true);
    try {
      const result = await createActivity({
        activityType: itemName,
        categoryId,
        categoryCode,
        categoryName,
        itemId,
        itemCode,
        itemName,
        farmerName: farmerName.trim(),
        farmerMobile: farmerMobile.trim(),
        crop: crop.trim(),
        brand: brand.trim(),
        remarks: remarks.trim(),
      });
      showSuccess(result.message || 'Activity saved successfully.');
      navigation.popToTop();
    } catch (error) {
      showError(messageFor(error), 'Activity not saved');
    } finally {
      setSaving(false);
    }
  };

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <ActivityHeader title={itemName} subtitle={categoryName} onBack={() => navigation.goBack()} />
      <KeyboardAvoidingView
        style={styles.flex}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      >
        <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
          <View style={styles.selectionCard}>
            <Text allowFontScaling={false} style={styles.selectionLabel}>
              SELECTED ACTIVITY
            </Text>
            <Text allowFontScaling={false} style={styles.selectionName}>
              {itemName}
            </Text>
            <Text allowFontScaling={false} style={styles.selectionCategory}>
              {categoryName}
            </Text>
          </View>

          <Text allowFontScaling={false} style={styles.heading}>
            Activity details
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
            label="Remarks"
            value={remarks}
            onChangeText={setRemarks}
            placeholder="Add remarks"
            multiline
            style={styles.multiline}
          />

          <Pressable
            onPress={() => {
              void save();
            }}
            disabled={saving}
            accessibilityRole="button"
            accessibilityLabel="Save activity"
            testID="save-activity-button"
            style={[styles.save, saving ? styles.saveDisabled : null]}
          >
            {saving ? (
              <ActivityIndicator size="small" color="#FFFFFF" />
            ) : (
              <Text style={styles.saveText}>Save activity</Text>
            )}
          </Pressable>
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F5F6F7' },
  flex: { flex: 1 },
  content: { padding: 16, gap: 13, paddingBottom: 30 },
  selectionCard: {
    padding: 14,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#E2E3E6',
    backgroundColor: '#FFFFFF',
  },
  selectionLabel: {
    color: '#8A8F96',
    fontFamily: fonts.bold,
    fontSize: 9.5,
    letterSpacing: 0.8,
  },
  selectionName: {
    marginTop: 4,
    color: '#17191C',
    fontFamily: fonts.bold,
    fontSize: 17,
  },
  selectionCategory: {
    marginTop: 2,
    color: '#6E737A',
    fontFamily: fonts.regular,
    fontSize: 12.5,
  },
  heading: { color: '#17191C', fontFamily: fonts.bold, fontSize: 18 },
  multiline: { minHeight: 84, textAlignVertical: 'top' },
  save: {
    minHeight: 48,
    marginTop: 5,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 10,
    backgroundColor: '#D90000',
  },
  saveDisabled: { opacity: 0.65 },
  saveText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 14 },
});