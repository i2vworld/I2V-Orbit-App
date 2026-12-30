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
  submitLeaveResilient,
} from '../../services/offline/offlineMutations';

type Props = NativeStackScreenProps<AppStackParamList, 'AddLeave'>;

const PURPOSES = ['Casual Leave', 'Sick Leave', 'Earned Leave', 'Other'];

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  if (error instanceof OfflineStorageError) {
    return error.message;
  }
  return 'The leave request could not be submitted.';
}

function todayIso(): string {
  return new Date().toISOString().slice(0, 10);
}

export default function AddLeaveScreen({ navigation }: Props) {
  const { session } = useAuth();
  const { showSuccess, showError } = useToast();
  const [purpose, setPurpose] = useState(PURPOSES[0]);
  const [fromDate, setFromDate] = useState(todayIso());
  const [toDate, setToDate] = useState(todayIso());
  const [remarks, setRemarks] = useState('');
  const [saving, setSaving] = useState(false);

  const save = async () => {
    if (saving) {
      return;
    }
    if (!fromDate.trim() || !toDate.trim()) {
      showError('Start and end dates are required.', 'Leave not submitted');
      return;
    }
    setSaving(true);
    try {
      const result = await submitLeaveResilient(session?.username ?? '', {
        fromDate: fromDate.trim(),
        toDate: toDate.trim(),
        purpose,
        remarks: remarks.trim(),
      });
      if (result.queued) {
        showSuccess(result.message || OFFLINE_SAVED_MESSAGE);
      } else {
        showSuccess(result.message || 'Leave request submitted successfully.');
      }
      navigation.goBack();
    } catch (error) {
      showError(messageFor(error), 'Leave not submitted');
    } finally {
      setSaving(false);
    }
  };

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <WorkspaceHeader title="New Leave Request" onBack={() => navigation.goBack()} />
      <KeyboardAvoidingView
        style={styles.flex}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      >
        <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
          <Text allowFontScaling={false} style={styles.heading}>
            Leave details
          </Text>
          <Text allowFontScaling={false} style={styles.caption}>
            Submit a leave request for this account.
          </Text>
          <Text allowFontScaling={false} style={styles.label}>
            Leave purpose <Text style={styles.required}>*</Text>
          </Text>
          <View style={styles.chips}>
            {PURPOSES.map((item) => {
              const selected = item === purpose;
              return (
                <Pressable
                  key={item}
                  onPress={() => setPurpose(item)}
                  accessibilityRole="button"
                  accessibilityLabel={item}
                  style={[styles.chip, selected ? styles.chipSelected : null]}
                >
                  <Text
                    allowFontScaling={false}
                    style={[styles.chipText, selected ? styles.chipTextSelected : null]}
                  >
                    {item}
                  </Text>
                </Pressable>
              );
            })}
          </View>
          <FormField
            label="From date"
            required
            value={fromDate}
            onChangeText={setFromDate}
            placeholder="YYYY-MM-DD"
            keyboardType="numbers-and-punctuation"
          />
          <FormField
            label="To date"
            required
            value={toDate}
            onChangeText={setToDate}
            placeholder="YYYY-MM-DD"
            keyboardType="numbers-and-punctuation"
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
            accessibilityLabel="Submit leave request"
            style={[styles.save, saving ? styles.saveDisabled : null]}
          >
            {saving ? (
              <ActivityIndicator size="small" color="#FFFFFF" />
            ) : (
              <Text style={styles.saveText}>Submit leave request</Text>
            )}
          </Pressable>
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F3F5F8' },
  flex: { flex: 1 },
  content: { padding: 16, gap: 13, paddingBottom: 30 },
  heading: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 18 },
  caption: { marginTop: -6, color: '#64748B', fontFamily: fonts.regular, fontSize: 12.5 },
  label: { color: '#1E293B', fontFamily: fonts.bold, fontSize: 12 },
  required: { color: '#D71920' },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  chip: {
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 18,
    borderWidth: 1,
    borderColor: '#CBD5E1',
    backgroundColor: '#FFFFFF',
  },
  chipSelected: { borderColor: '#D71920', backgroundColor: '#FDECEC' },
  chipText: { color: '#475569', fontFamily: fonts.regular, fontSize: 12 },
  chipTextSelected: { color: '#D71920', fontFamily: fonts.bold },
  multiline: { minHeight: 84, textAlignVertical: 'top' },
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