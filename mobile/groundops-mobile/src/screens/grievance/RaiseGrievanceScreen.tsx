import Ionicons from '@expo/vector-icons/Ionicons';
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
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import { createGrievance } from '../../services/api/grievanceService';
import type { GrievancePriority } from '../../types/grievance.types';

type Props = NativeStackScreenProps<AppStackParamList, 'RaiseGrievance'>;

const CATEGORIES = [
  'Attendance',
  'Expenses',
  'Salary / Payment',
  'Travel',
  'IT / App Issue',
  'Other',
] as const;

const PRIORITIES: { value: GrievancePriority; label: string }[] = [
  { value: 'LOW', label: 'Low' },
  { value: 'MEDIUM', label: 'Medium' },
  { value: 'HIGH', label: 'High' },
];

const MAX_SUBJECT = 200;
const MIN_DESCRIPTION = 10;
const MAX_DESCRIPTION = 4000;

interface FormErrors {
  category?: string;
  subject?: string;
  description?: string;
}

function messageFor(error: unknown, fallback: string): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return fallback;
}

export default function RaiseGrievanceScreen({ navigation }: Props) {
  const { showSuccess, showError } = useToast();
  const [category, setCategory] = useState<string | null>(null);
  const [priority, setPriority] = useState<GrievancePriority>('MEDIUM');
  const [subject, setSubject] = useState('');
  const [description, setDescription] = useState('');
  const [errors, setErrors] = useState<FormErrors>({});
  const [saving, setSaving] = useState(false);

  const clearError = (key: keyof FormErrors) => {
    setErrors((current) => {
      if (!current[key]) {
        return current;
      }
      return { ...current, [key]: undefined };
    });
  };

  const submit = async () => {
    if (saving) {
      return;
    }
    const trimmedSubject = subject.trim();
    const trimmedDescription = description.trim();
    const nextErrors: FormErrors = {};
    if (!category) {
      nextErrors.category = 'Select a category.';
    }
    if (!trimmedSubject) {
      nextErrors.subject = 'Subject is required.';
    } else if (trimmedSubject.length > MAX_SUBJECT) {
      nextErrors.subject = `Subject must be ${MAX_SUBJECT} characters or fewer.`;
    }
    if (!trimmedDescription) {
      nextErrors.description = 'Description is required.';
    } else if (trimmedDescription.length < MIN_DESCRIPTION) {
      nextErrors.description = `Description must be at least ${MIN_DESCRIPTION} characters.`;
    } else if (trimmedDescription.length > MAX_DESCRIPTION) {
      nextErrors.description = `Description must be ${MAX_DESCRIPTION} characters or fewer.`;
    }
    setErrors(nextErrors);
    const firstError =
      nextErrors.category ?? nextErrors.subject ?? nextErrors.description ?? null;
    if (!category || firstError) {
      showError(firstError ?? 'Select a category.', 'Grievance not submitted');
      return;
    }

    setSaving(true);
    try {
      const result = await createGrievance({
        category,
        subject: trimmedSubject,
        description: trimmedDescription,
        priority,
      });
      showSuccess(result.message || 'Grievance submitted successfully.');
      navigation.goBack();
    } catch (submitError) {
      showError(
        messageFor(submitError, 'The grievance could not be submitted. Please try again.'),
        'Grievance not submitted',
      );
    } finally {
      setSaving(false);
    }
  };

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <WorkspaceHeader
        title="Raise Grievance"
        onBack={() => {
          if (!saving) {
            navigation.goBack();
          }
        }}
      />
      <KeyboardAvoidingView
        style={styles.flex}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      >
        <ScrollView
          contentContainerStyle={styles.content}
          keyboardShouldPersistTaps="handled"
          showsVerticalScrollIndicator={false}
        >
          <Text allowFontScaling={false} style={styles.heading}>
            Report an issue
          </Text>
          <Text allowFontScaling={false} style={styles.caption}>
            Share the details below. Your grievance will be reviewed by the admin team.
          </Text>

          <View style={styles.fieldGroup}>
            <Text allowFontScaling={false} style={styles.label}>
              Category <Text style={styles.required}>*</Text>
            </Text>
            <View style={styles.chips}>
              {CATEGORIES.map((item) => {
                const selected = category === item;
                return (
                  <Pressable
                    key={item}
                    onPress={() => {
                      setCategory(item);
                      clearError('category');
                    }}
                    disabled={saving}
                    accessibilityRole="button"
                    accessibilityLabel={`Category ${item}`}
                    accessibilityState={{ selected, disabled: saving }}
                    testID={`grievance-category-${item.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`}
                    style={({ pressed }) => [
                      styles.chip,
                      selected ? styles.chipSelected : null,
                      pressed && !saving ? styles.chipPressed : null,
                      saving ? styles.disabled : null,
                    ]}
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
            {errors.category ? (
              <Text
                allowFontScaling={false}
                style={styles.fieldError}
                accessibilityRole="alert"
              >
                {errors.category}
              </Text>
            ) : null}
          </View>

          <View style={styles.fieldGroup}>
            <Text allowFontScaling={false} style={styles.label}>
              Priority
            </Text>
            <View style={styles.chips}>
              {PRIORITIES.map((item) => {
                const selected = priority === item.value;
                return (
                  <Pressable
                    key={item.value}
                    onPress={() => setPriority(item.value)}
                    disabled={saving}
                    accessibilityRole="button"
                    accessibilityLabel={`${item.label} priority`}
                    accessibilityState={{ selected, disabled: saving }}
                    testID={`grievance-priority-${item.value.toLowerCase()}`}
                    style={({ pressed }) => [
                      styles.chip,
                      styles.priorityChip,
                      selected ? styles.chipSelected : null,
                      pressed && !saving ? styles.chipPressed : null,
                      saving ? styles.disabled : null,
                    ]}
                  >
                    <Text
                      allowFontScaling={false}
                      style={[styles.chipText, selected ? styles.chipTextSelected : null]}
                    >
                      {item.label}
                    </Text>
                  </Pressable>
                );
              })}
            </View>
          </View>

          <View style={styles.fieldGroup}>
            <FormField
              label="Subject"
              required
              value={subject}
              onChangeText={(value) => {
                setSubject(value);
                clearError('subject');
              }}
              placeholder="Brief summary of the issue"
              maxLength={MAX_SUBJECT}
              editable={!saving}
              returnKeyType="next"
              style={errors.subject ? styles.inputError : undefined}
              testID="grievance-subject-input"
            />
            <View style={styles.fieldMeta}>
              <Text
                allowFontScaling={false}
                style={errors.subject ? styles.fieldError : styles.hint}
                numberOfLines={2}
              >
                {errors.subject ?? ''}
              </Text>
              <Text allowFontScaling={false} style={styles.counter}>
                {subject.length}/{MAX_SUBJECT}
              </Text>
            </View>
          </View>

          <View style={styles.fieldGroup}>
            <FormField
              label="Description"
              required
              value={description}
              onChangeText={(value) => {
                setDescription(value);
                clearError('description');
              }}
              placeholder="Describe what happened and what help you need"
              multiline
              maxLength={MAX_DESCRIPTION}
              editable={!saving}
              textAlignVertical="top"
              style={[styles.multiline, errors.description ? styles.inputError : undefined]}
              testID="grievance-description-input"
            />
            <View style={styles.fieldMeta}>
              <Text
                allowFontScaling={false}
                style={errors.description ? styles.fieldError : styles.hint}
                numberOfLines={2}
              >
                {errors.description ?? `At least ${MIN_DESCRIPTION} characters`}
              </Text>
              <Text allowFontScaling={false} style={styles.counter}>
                {description.length}/{MAX_DESCRIPTION}
              </Text>
            </View>
          </View>

          <Pressable
            onPress={() => {
              void submit();
            }}
            disabled={saving}
            accessibilityRole="button"
            accessibilityLabel="Submit grievance"
            accessibilityState={{ disabled: saving, busy: saving }}
            testID="submit-grievance-button"
            style={({ pressed }) => [
              styles.submitButton,
              pressed && !saving ? styles.submitButtonPressed : null,
              saving ? styles.submitButtonDisabled : null,
            ]}
          >
            {saving ? (
              <View style={styles.submitContent}>
                <ActivityIndicator size="small" color="#FFFFFF" />
                <Text allowFontScaling={false} style={styles.submitText}>
                  Submitting...
                </Text>
              </View>
            ) : (
              <View style={styles.submitContent}>
                <Ionicons name="send-outline" size={16} color="#FFFFFF" />
                <Text allowFontScaling={false} style={styles.submitText}>
                  Submit Grievance
                </Text>
              </View>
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
  content: { padding: 16, gap: 14, paddingBottom: 34 },
  heading: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 18 },
  caption: { marginTop: -7, color: '#64748B', fontFamily: fonts.regular, fontSize: 12.5, lineHeight: 17 },
  fieldGroup: { gap: 7 },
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
  priorityChip: { minWidth: 78, alignItems: 'center' },
  chipSelected: { borderColor: '#D71920', backgroundColor: '#FDECEC' },
  chipPressed: { opacity: 0.82 },
  chipText: { color: '#475569', fontFamily: fonts.regular, fontSize: 12 },
  chipTextSelected: { color: '#D71920', fontFamily: fonts.bold },
  disabled: { opacity: 0.62 },
  inputError: { borderColor: '#D71920' },
  multiline: { minHeight: 132, paddingTop: 10, textAlignVertical: 'top' },
  fieldMeta: { flexDirection: 'row', alignItems: 'flex-start', justifyContent: 'space-between', gap: 10 },
  hint: { flex: 1, color: '#94A3B8', fontFamily: fonts.regular, fontSize: 11 },
  fieldError: { flex: 1, color: '#B3141A', fontFamily: fonts.regular, fontSize: 11, lineHeight: 15 },
  counter: { color: '#94A3B8', fontFamily: fonts.regular, fontSize: 11 },
  submitButton: {
    minHeight: 50,
    marginTop: 6,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 11,
    backgroundColor: '#D71920',
    shadowColor: '#D71920',
    shadowOffset: { width: 0, height: 4 },
    shadowOpacity: 0.22,
    shadowRadius: 8,
    elevation: 3,
  },
  submitButtonPressed: { backgroundColor: '#D71920' },
  submitButtonDisabled: { opacity: 0.68 },
  submitContent: { flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 8 },
  submitText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 14.5 },
});
