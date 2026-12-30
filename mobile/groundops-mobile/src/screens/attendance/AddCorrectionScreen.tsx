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
import { localTodayIso, parseIsoDate } from '../../components/expenses/expenseFormat';
import FormField from '../../components/forms/FormField';
import { fonts } from '../../constants/theme';
import { useToast } from '../../contexts/ToastContext';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import { submitCorrection } from '../../services/api/correctionService';

type Props = NativeStackScreenProps<AppStackParamList, 'AddCorrection'>;

const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;
const MIN_PROBLEM_LENGTH = 3;
const MAX_PROBLEM_LENGTH = 1000;

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'The correction request could not be submitted.';
}

function validateDate(value: string): string | null {
  const trimmed = value.trim();
  if (!trimmed) {
    return 'Enter the correction date as YYYY-MM-DD.';
  }
  if (!DATE_PATTERN.test(trimmed) || !parseIsoDate(trimmed)) {
    return 'Enter a valid correction date as YYYY-MM-DD.';
  }
  if (trimmed > localTodayIso()) {
    return 'Correction date cannot be in the future.';
  }
  return null;
}

function validateProblem(value: string): string | null {
  const trimmed = value.trim();
  if (!trimmed) {
    return 'Describe the problem that needs to be corrected.';
  }
  if (trimmed.length < MIN_PROBLEM_LENGTH) {
    return `Problem must be at least ${MIN_PROBLEM_LENGTH} characters.`;
  }
  if (trimmed.length > MAX_PROBLEM_LENGTH) {
    return `Problem must be ${MAX_PROBLEM_LENGTH} characters or fewer.`;
  }
  return null;
}

export default function AddCorrectionScreen({ navigation }: Props) {
  const { showSuccess, showError } = useToast();
  const [date, setDate] = useState(() => localTodayIso());
  const [problem, setProblem] = useState('');
  const [dateError, setDateError] = useState<string | null>(null);
  const [problemError, setProblemError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const submit = async () => {
    if (submitting) {
      return;
    }
    const nextDateError = validateDate(date);
    const nextProblemError = validateProblem(problem);
    setDateError(nextDateError);
    setProblemError(nextProblemError);
    if (nextDateError || nextProblemError) {
      showError(
        nextDateError ?? nextProblemError ?? 'Check the form and try again.',
        'Correction not submitted',
      );
      return;
    }

    setSubmitting(true);
    try {
      const result = await submitCorrection({
        date: date.trim(),
        problem: problem.trim(),
      });
      showSuccess(result.message || 'Attendance correction request submitted successfully.');
      navigation.goBack();
    } catch (error) {
      showError(messageFor(error), 'Correction not submitted');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <WorkspaceHeader title="New Correction" onBack={() => navigation.goBack()} />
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
            Correction details
          </Text>
          <Text allowFontScaling={false} style={styles.caption}>
            Request a correction for an attendance day that was recorded incorrectly or not
            recorded at all.
          </Text>

          <View style={styles.card}>
            <View>
              <FormField
                label="Correction date"
                required
                value={date}
                onChangeText={(value) => {
                  setDate(value);
                  if (dateError) {
                    setDateError(null);
                  }
                }}
                placeholder="YYYY-MM-DD"
                autoCapitalize="none"
                autoCorrect={false}
                keyboardType="numbers-and-punctuation"
                maxLength={10}
                returnKeyType="next"
                testID="correction-date-input"
                style={dateError ? styles.inputError : undefined}
              />
              <Text
                allowFontScaling={false}
                style={dateError ? styles.fieldError : styles.helper}
              >
                {dateError ??
                  'Format: YYYY-MM-DD (for example, 2026-12-30). Future dates are not allowed.'}
              </Text>
            </View>

            <View>
              <FormField
                label="Problem / Reason"
                required
                value={problem}
                onChangeText={(value) => {
                  setProblem(value);
                  if (problemError) {
                    setProblemError(null);
                  }
                }}
                placeholder="Describe what needs to be corrected (e.g. forgot to punch out)"
                multiline
                maxLength={MAX_PROBLEM_LENGTH}
                testID="correction-problem-input"
                style={[styles.multiline, problemError ? styles.inputError : undefined]}
              />
              <View style={styles.problemMeta}>
                <Text
                  allowFontScaling={false}
                  style={[styles.helper, problemError ? styles.fieldError : null]}
                >
                  {problemError ?? `Minimum ${MIN_PROBLEM_LENGTH} characters.`}
                </Text>
                <Text allowFontScaling={false} style={styles.counter}>
                  {problem.length}/{MAX_PROBLEM_LENGTH}
                </Text>
              </View>
            </View>
          </View>

          <View style={styles.noteBox}>
            <Ionicons name="information-circle-outline" size={17} color="#475569" />
            <Text allowFontScaling={false} style={styles.noteText}>
              Your request will be sent to the attendance team for review.
            </Text>
          </View>

          <Pressable
            onPress={() => {
              void submit();
            }}
            disabled={submitting}
            accessibilityRole="button"
            accessibilityLabel="Submit correction request"
            accessibilityState={{ disabled: submitting }}
            testID="submit-correction-button"
            style={({ pressed }) => [
              styles.submit,
              pressed && !submitting ? styles.submitPressed : null,
              submitting ? styles.submitDisabled : null,
            ]}
          >
            {submitting ? (
              <ActivityIndicator size="small" color="#FFFFFF" />
            ) : (
              <>
                <Ionicons name="send-outline" size={16} color="#FFFFFF" />
                <Text allowFontScaling={false} style={styles.submitText}>
                  Submit Correction
                </Text>
              </>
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
  content: {
    width: '100%',
    maxWidth: 600,
    alignSelf: 'center',
    padding: 16,
    gap: 14,
    paddingBottom: 34,
  },
  heading: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 18 },
  caption: {
    marginTop: -6,
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 12.5,
    lineHeight: 18,
  },
  card: {
    padding: 14,
    gap: 16,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  inputError: { borderColor: '#D71920' },
  multiline: {
    minHeight: 112,
    textAlignVertical: 'top',
    paddingTop: 11,
  },
  helper: {
    marginTop: 5,
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 11,
    lineHeight: 15.5,
  },
  fieldError: {
    flex: 1,
    marginTop: 5,
    color: '#B3141A',
    fontFamily: fonts.regular,
    fontSize: 11,
    lineHeight: 15.5,
  },
  problemMeta: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    justifyContent: 'space-between',
    gap: 10,
  },
  counter: {
    marginTop: 5,
    color: '#94A3B8',
    fontFamily: fonts.regular,
    fontSize: 11,
    lineHeight: 15.5,
  },
  noteBox: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    paddingHorizontal: 12,
    paddingVertical: 11,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  noteText: {
    flex: 1,
    color: '#475569',
    fontFamily: fonts.regular,
    fontSize: 12,
    lineHeight: 17,
  },
  submit: {
    minHeight: 50,
    marginTop: 2,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    borderRadius: 11,
    backgroundColor: '#D71920',
  },
  submitPressed: { backgroundColor: '#D71920' },
  submitDisabled: { opacity: 0.65 },
  submitText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 14.5 },
});
