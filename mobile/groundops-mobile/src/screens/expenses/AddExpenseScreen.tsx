import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useCallback, useEffect, useMemo, useState } from 'react';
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
import { createExpense, getExpenseOptions } from '../../services/api/workspaceService';
import type { ExpenseTypeOption } from '../../types/workspace.types';

type Props = NativeStackScreenProps<AppStackParamList, 'AddExpense'>;

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'The expense could not be submitted.';
}

function todayIso(): string {
  return new Date().toISOString().slice(0, 10);
}

export default function AddExpenseScreen({ navigation, route }: Props) {
  const { showSuccess, showError } = useToast();
  const activityId = route.params?.activityId?.trim() || '';
  const activityName = route.params?.activityName?.trim() || '';
  const activityCategory = route.params?.activityCategory?.trim() || '';
  const [options, setOptions] = useState<ExpenseTypeOption[] | null>(null);
  const [optionsLoading, setOptionsLoading] = useState(true);
  const [optionsError, setOptionsError] = useState<string | null>(null);
  const [expenseTypeId, setExpenseTypeId] = useState('');
  const [expenseSubTypeId, setExpenseSubTypeId] = useState('');
  const [amount, setAmount] = useState('');
  const [expenseDate, setExpenseDate] = useState(todayIso());
  const [remarks, setRemarks] = useState('');
  const [saving, setSaving] = useState(false);

  const loadOptions = useCallback(async () => {
    setOptionsLoading(true);
    setOptionsError(null);
    try {
      setOptions(await getExpenseOptions());
    } catch (error) {
      setOptionsError(messageFor(error));
    } finally {
      setOptionsLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadOptions();
  }, [loadOptions]);

  useEffect(() => {
    if (!options || options.length === 0) {
      setExpenseTypeId('');
      setExpenseSubTypeId('');
      return;
    }
    const type = options.find((item) => item.id === expenseTypeId) ?? options[0];
    if (type.id !== expenseTypeId) {
      setExpenseTypeId(type.id);
    }
    if (!type.subTypes.some((item) => item.id === expenseSubTypeId)) {
      setExpenseSubTypeId(type.subTypes[0]?.id ?? '');
    }
  }, [expenseSubTypeId, expenseTypeId, options]);

  const selectedType = useMemo(
    () => options?.find((type) => type.id === expenseTypeId) ?? null,
    [expenseTypeId, options],
  );
  const selectedSubType = useMemo(
    () => selectedType?.subTypes.find((subType) => subType.id === expenseSubTypeId) ?? null,
    [expenseSubTypeId, selectedType],
  );

  const selectType = (type: ExpenseTypeOption) => {
    setExpenseTypeId(type.id);
    setExpenseSubTypeId(type.subTypes[0]?.id ?? '');
  };

  const save = async () => {
    if (saving) {
      return;
    }
    if (!selectedType || !selectedSubType) {
      showError('Select an expense type and sub type.', 'Expense not submitted');
      return;
    }
    if (!Number(amount) || Number(amount) <= 0) {
      showError('Enter an amount greater than zero.', 'Expense not submitted');
      return;
    }
    setSaving(true);
    try {
      const result = await createExpense({
        expenseType: selectedType.name,
        expenseTypeId: selectedType.id,
        expenseSubTypeId: selectedSubType.id,
        activityId: activityId || undefined,
        amount: amount.trim(),
        expenseDate: expenseDate.trim(),
        remarks: remarks.trim(),
      });
      showSuccess(result.message || 'Expense submitted successfully.');
      navigation.goBack();
    } catch (error) {
      showError(messageFor(error), 'Expense not submitted');
    } finally {
      setSaving(false);
    }
  };

  const canSubmit = !saving && !optionsLoading && !!selectedType && !!selectedSubType;

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <WorkspaceHeader title="Add Expense" onBack={() => navigation.goBack()} />
      <KeyboardAvoidingView
        style={styles.flex}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      >
        <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
          <Text allowFontScaling={false} style={styles.heading}>
            Expense details
          </Text>
          <Text allowFontScaling={false} style={styles.caption}>
            Submit a claim for this account.
          </Text>

          {activityId ? (
            <View style={styles.activityCard} testID="linked-activity-card">
              <Text allowFontScaling={false} style={styles.activityLabel}>
                LINKED ACTIVITY
              </Text>
              <Text allowFontScaling={false} style={styles.activityName}>
                {activityName || 'Completed activity'}
              </Text>
              {activityCategory ? (
                <Text allowFontScaling={false} style={styles.activityCategory}>
                  {activityCategory}
                </Text>
              ) : null}
            </View>
          ) : null}

          {optionsLoading ? (
            <View style={styles.optionsState}>
              <ActivityIndicator size="small" color="#D90000" />
              <Text allowFontScaling={false} style={styles.optionsStateText}>
                Loading expense categories...
              </Text>
            </View>
          ) : optionsError ? (
            <View style={styles.optionsError}>
              <Text allowFontScaling={false} style={styles.optionsErrorText}>
                {optionsError}
              </Text>
              <Pressable
                onPress={() => { void loadOptions(); }}
                accessibilityRole="button"
                accessibilityLabel="Retry expense categories"
                style={styles.retry}
              >
                <Text allowFontScaling={false} style={styles.retryText}>Retry</Text>
              </Pressable>
            </View>
          ) : (
            <>
              <Text allowFontScaling={false} style={styles.label}>
                Expense type <Text style={styles.required}>*</Text>
              </Text>
              <View style={styles.chips}>
                {(options ?? []).map((type) => {
                  const selected = type.id === expenseTypeId;
                  return (
                    <Pressable
                      key={type.id}
                      onPress={() => selectType(type)}
                      accessibilityRole="button"
                      accessibilityLabel={type.name}
                      testID={`expense-type-${type.id}`}
                      style={[styles.chip, selected ? styles.chipSelected : null]}
                    >
                      <Text
                        allowFontScaling={false}
                        style={[styles.chipText, selected ? styles.chipTextSelected : null]}
                      >
                        {type.name}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text allowFontScaling={false} style={styles.label}>
                Expense sub type <Text style={styles.required}>*</Text>
              </Text>
              <View style={styles.chips}>
                {(selectedType?.subTypes ?? []).map((subType) => {
                  const selected = subType.id === expenseSubTypeId;
                  return (
                    <Pressable
                      key={subType.id}
                      onPress={() => setExpenseSubTypeId(subType.id)}
                      accessibilityRole="button"
                      accessibilityLabel={subType.name}
                      testID={`expense-subtype-${subType.id}`}
                      style={[styles.chip, selected ? styles.chipSelected : null]}
                    >
                      <Text
                        allowFontScaling={false}
                        style={[styles.chipText, selected ? styles.chipTextSelected : null]}
                      >
                        {subType.name}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>
            </>
          )}

          <FormField
            label="Amount"
            required
            value={amount}
            onChangeText={setAmount}
            keyboardType="decimal-pad"
            placeholder="Enter amount"
          />
          <FormField
            label="Expense date"
            value={expenseDate}
            onChangeText={setExpenseDate}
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
            disabled={!canSubmit}
            accessibilityRole="button"
            accessibilityLabel="Submit expense"
            testID="submit-expense-button"
            style={[styles.save, !canSubmit ? styles.saveDisabled : null]}
          >
            {saving ? (
              <ActivityIndicator size="small" color="#FFFFFF" />
            ) : (
              <Text allowFontScaling={false} style={styles.saveText}>Submit expense</Text>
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
  heading: { color: '#17191C', fontFamily: fonts.bold, fontSize: 18 },
  caption: { marginTop: -6, color: '#747A81', fontFamily: fonts.regular, fontSize: 12.5 },
  activityCard: {
    padding: 13,
    borderRadius: 11,
    borderWidth: 1,
    borderColor: '#E2E3E6',
    backgroundColor: '#FFFFFF',
  },
  activityLabel: {
    color: '#8A8F96',
    fontFamily: fonts.bold,
    fontSize: 9.5,
    letterSpacing: 0.7,
  },
  activityName: {
    marginTop: 4,
    color: '#17191C',
    fontFamily: fonts.bold,
    fontSize: 15,
  },
  activityCategory: {
    marginTop: 2,
    color: '#6E737A',
    fontFamily: fonts.regular,
    fontSize: 12,
  },
  optionsState: {
    minHeight: 42,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  optionsStateText: { color: '#6E737A', fontFamily: fonts.regular, fontSize: 12.5 },
  optionsError: {
    padding: 10,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#F0B8BD',
    backgroundColor: '#FDECEE',
  },
  optionsErrorText: { flex: 1, color: '#B4232E', fontFamily: fonts.regular, fontSize: 11.5 },
  retry: { paddingHorizontal: 10, paddingVertical: 6, borderRadius: 6, backgroundColor: '#FFFFFF' },
  retryText: { color: '#B4232E', fontFamily: fonts.bold, fontSize: 11 },
  label: { color: '#30343A', fontFamily: fonts.bold, fontSize: 12 },
  required: { color: '#D92D20' },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  chip: {
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 18,
    borderWidth: 1,
    borderColor: '#D9DCE0',
    backgroundColor: '#FFFFFF',
  },
  chipSelected: { borderColor: '#D90000', backgroundColor: '#FDECEC' },
  chipText: { color: '#4B5057', fontFamily: fonts.regular, fontSize: 12 },
  chipTextSelected: { color: '#B00000', fontFamily: fonts.bold },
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
