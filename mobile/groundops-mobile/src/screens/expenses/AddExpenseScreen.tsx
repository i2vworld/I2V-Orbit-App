import Ionicons from '@expo/vector-icons/Ionicons';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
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
import BillPhotoViewer from '../../components/expenses/BillPhotoViewer';
import ExpenseBillsPicker from '../../components/expenses/ExpenseBillsPicker';
import ExpenseItemCard from '../../components/expenses/ExpenseItemCard';
import {
  collectExpenseProofs,
  expenseStatusKind,
  formatActivitySummary,
  formatAmountInput,
  formatDisplayDate,
  formatPlainAmount,
  formatRupees,
  localTodayIso,
  parsePositiveAmount,
  validateExpenseDate,
} from '../../components/expenses/expenseFormat';
import {
  pickBillPhoto,
  type BillPhotoSource,
} from '../../components/expenses/expensePhotoPicker';
import FormField from '../../components/forms/FormField';
import { fonts } from '../../constants/theme';
import { useToast } from '../../contexts/ToastContext';
import { useAuth } from '../../hooks/useAuth';
import type { ExpenseStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import {
  DEFAULT_EXPENSE_SETTINGS,
  getExpenseDetail,
  getExpenseSettings,
} from '../../services/api/expenseService';
import { getExpenseOptions } from '../../services/api/workspaceService';
import {
  OFFLINE_SAVED_MESSAGE,
  submitExpenseClaimResilient,
} from '../../services/offline/offlineMutations';
import {
  MAX_EXPENSE_ITEMS,
  type ExpenseClaimItemInput,
  type ExpenseDetail,
  type ExpenseItemDraft,
  type ExpenseSettings,
  type LocalBillPhoto,
} from '../../types/expense.types';
import type { ExpenseTypeOption } from '../../types/workspace.types';

type Props = NativeStackScreenProps<ExpenseStackParamList, 'AddExpense'>;

interface LinkedActivity {
  id: string;
  name: string;
  category: string;
}

interface LockedInfo {
  title: string;
  message: string;
}

function messageFor(error: unknown, fallback: string): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return fallback;
}

function buildLockedInfo(detail: ExpenseDetail): LockedInfo {
  const kind = expenseStatusKind(detail.status, detail.statusLabel);
  const endsOn = formatDisplayDate(detail.editWindowEndsOn);
  if (kind === 'pending' && endsOn) {
    return {
      title: 'Editing window closed',
      message: `Editing window closed on ${endsOn}.`,
    };
  }
  if (kind === 'approved') {
    return {
      title: 'Expense already approved',
      message: 'Approved expenses can no longer be edited.',
    };
  }
  if (kind === 'rejected') {
    return {
      title: 'Expense already rejected',
      message: 'Rejected expenses can no longer be edited.',
    };
  }
  return {
    title: 'Editing unavailable',
    message: endsOn
      ? `Editing window closed on ${endsOn}.`
      : 'This expense can no longer be edited.',
  };
}

export default function AddExpenseScreen({ navigation, route }: Props) {
  const { showSuccess, showError } = useToast();
  const { session } = useAuth();
  const token = session?.accessToken ?? null;

  const activityIdParam = route.params?.activityId?.trim() || '';
  const activityNameParam = route.params?.activityName?.trim() || '';
  const activityCategoryParam = route.params?.activityCategory?.trim() || '';
  const expenseId = route.params?.expenseId?.trim() || '';
  const isEdit = expenseId.length > 0;

  const [options, setOptions] = useState<ExpenseTypeOption[] | null>(null);
  const [optionsLoading, setOptionsLoading] = useState(true);
  const [optionsError, setOptionsError] = useState<string | null>(null);

  const [settings, setSettings] = useState<ExpenseSettings | null>(null);
  const [settingsLoading, setSettingsLoading] = useState(true);
  const [settingsSettled, setSettingsSettled] = useState(false);
  const [settingsFailed, setSettingsFailed] = useState(false);

  const [editDetail, setEditDetail] = useState<ExpenseDetail | null>(null);
  const [editLoading, setEditLoading] = useState(isEdit);
  const [editError, setEditError] = useState<string | null>(null);

  const [items, setItems] = useState<ExpenseItemDraft[]>([
    { key: 'item-1', expenseTypeId: '', expenseSubTypeId: '', amount: '' },
  ]);
  const [expenseDate, setExpenseDate] = useState(localTodayIso());
  const [remarks, setRemarks] = useState('');
  const [existingProofs, setExistingProofs] = useState<string[]>([]);
  const [newPhotos, setNewPhotos] = useState<LocalBillPhoto[]>([]);
  const [pickingSource, setPickingSource] = useState<BillPhotoSource | null>(null);
  const [viewer, setViewer] = useState<{ proofs: string[]; index: number } | null>(null);
  const [saving, setSaving] = useState(false);

  const itemSeqRef = useRef(1);
  const pickLockRef = useRef(false);
  const submitLockRef = useRef(false);

  const nextItemKey = () => {
    itemSeqRef.current += 1;
    return `item-${itemSeqRef.current}`;
  };

  const loadOptions = useCallback(async () => {
    setOptionsLoading(true);
    setOptionsError(null);
    try {
      setOptions(await getExpenseOptions());
    } catch (error) {
      setOptionsError(messageFor(error, 'Expense categories could not be loaded.'));
    } finally {
      setOptionsLoading(false);
    }
  }, []);

  const loadSettings = useCallback(async () => {
    setSettingsLoading(true);
    try {
      setSettings(await getExpenseSettings());
      setSettingsFailed(false);
    } catch {
      setSettingsFailed(true);
    } finally {
      setSettingsLoading(false);
      setSettingsSettled(true);
    }
  }, []);

  const applyEditDetail = useCallback((detail: ExpenseDetail) => {
    setEditDetail(detail);
    const detailItems = Array.isArray(detail.items) ? detail.items : [];
    const sourceItems = detailItems.length > 0
      ? detailItems
      : [
          {
            expenseTypeId: '',
            expenseType: detail.expenseType ?? '',
            expenseSubTypeId: '',
            expenseSubType: '',
            amount: Number(detail.amount) || 0,
            proofs: [],
          },
        ];
    const drafts: ExpenseItemDraft[] = sourceItems.map((item) => {
      itemSeqRef.current += 1;
      return {
        key: `item-${itemSeqRef.current}`,
        expenseTypeId: (item.expenseTypeId ?? '').trim(),
        expenseSubTypeId: (item.expenseSubTypeId ?? '').trim(),
        amount: formatAmountInput(item.amount),
      };
    });
    setItems(drafts.length > 0 ? drafts : [
      { key: 'item-1', expenseTypeId: '', expenseSubTypeId: '', amount: '' },
    ]);
    setExpenseDate((detail.claimedOn ?? '').trim() || localTodayIso());
    setRemarks(detail.remarks ?? '');
    setExistingProofs(collectExpenseProofs(detail));
    setNewPhotos([]);
  }, []);

  const loadEditDetail = useCallback(async () => {
    if (!expenseId) {
      setEditLoading(false);
      return;
    }
    setEditLoading(true);
    setEditError(null);
    try {
      const detail = await getExpenseDetail(expenseId);
      applyEditDetail(detail);
    } catch (error) {
      setEditError(messageFor(error, 'The expense could not be loaded.'));
    } finally {
      setEditLoading(false);
    }
  }, [applyEditDetail, expenseId]);

  useEffect(() => {
    void loadOptions();
    void loadSettings();
    if (isEdit) {
      void loadEditDetail();
    }
  }, [isEdit, loadEditDetail, loadOptions, loadSettings]);

  // Create mode: default the first item to the first available type/sub type for convenience.
  useEffect(() => {
    if (isEdit || !options || options.length === 0) {
      return;
    }
    setItems((prev) => {
      if (prev.length === 0) {
        return prev;
      }
      const first = prev[0];
      if (first.expenseTypeId || first.expenseSubTypeId) {
        return prev;
      }
      const preferred = options.find((type) => type.subTypes.length > 0) ?? options[0];
      const next = [...prev];
      next[0] = {
        ...first,
        expenseTypeId: preferred.id,
        expenseSubTypeId: preferred.subTypes[0]?.id ?? '',
      };
      return next;
    });
  }, [isEdit, options]);

  const effectiveSettings = settings ?? DEFAULT_EXPENSE_SETTINGS;
  const addWindowDays = effectiveSettings.addWindowDays;
  const editWindowDays = effectiveSettings.editWindowDays;
  const maxBillPhotos = effectiveSettings.maxBillPhotos;
  const billRequiredFrom = effectiveSettings.billRequiredFrom;
  const optionList = options ?? [];

  const addWindowHint =
    addWindowDays === 0
      ? 'Expense date must be today'
      : `Expense date must be within the last ${addWindowDays} ${addWindowDays === 1 ? 'day' : 'days'}`;
  const editWindowHint =
    editWindowDays === 0
      ? 'not editable after submission'
      : `editable for ${editWindowDays} ${editWindowDays === 1 ? 'day' : 'days'}`;
  const windowHint = `${addWindowHint} · ${editWindowHint}`;
  const dateHelper =
    addWindowDays === 0
      ? "Format YYYY-MM-DD. Only today's date is allowed."
      : `Format YYYY-MM-DD. Allowed within the last ${addWindowDays} ${addWindowDays === 1 ? 'day' : 'days'}.`;

  const linkedActivity = useMemo<LinkedActivity | null>(() => {
    if (isEdit) {
      const activity = editDetail?.activity;
      if (!activity) {
        return null;
      }
      return {
        id: (activity.activityLocalId ?? '').trim(),
        name: (activity.activityName ?? '').trim() || 'Completed activity',
        category:
          formatActivitySummary(activity) || (activity.activityType ?? '').trim(),
      };
    }
    if (!activityIdParam) {
      return null;
    }
    return {
      id: activityIdParam,
      name: activityNameParam || 'Completed activity',
      category: activityCategoryParam,
    };
  }, [activityCategoryParam, activityIdParam, activityNameParam, editDetail, isEdit]);

  const totalAmount = useMemo(
    () =>
      Math.round(
        items.reduce((sum, item) => sum + (parsePositiveAmount(item.amount) ?? 0), 0) * 100,
      ) / 100,
    [items],
  );

  const combinedProofs = useMemo(
    () => [...existingProofs, ...newPhotos.map((photo) => photo.uri)],
    [existingProofs, newPhotos],
  );

  const handleChangeItem = useCallback(
    (key: string, patch: Partial<Omit<ExpenseItemDraft, 'key'>>) => {
      setItems((prev) => prev.map((item) => (item.key === key ? { ...item, ...patch } : item)));
    },
    [],
  );

  const handleRemoveItem = useCallback((key: string) => {
    setItems((prev) => (prev.length <= 1 ? prev : prev.filter((item) => item.key !== key)));
  }, []);

  const handleAddItem = () => {
    if (saving || items.length >= MAX_EXPENSE_ITEMS) {
      return;
    }
    const key = nextItemKey();
    setItems((prev) =>
      prev.length >= MAX_EXPENSE_ITEMS
        ? prev
        : [...prev, { key, expenseTypeId: '', expenseSubTypeId: '', amount: '' }],
    );
  };

  const handlePickPhoto = async (source: BillPhotoSource) => {
    if (saving || pickLockRef.current) {
      return;
    }
    const countBefore = existingProofs.length + newPhotos.length;
    if (countBefore >= maxBillPhotos) {
      showError(
        `You can attach up to ${maxBillPhotos} bill ${maxBillPhotos === 1 ? 'photo' : 'photos'}.`,
        'Photo limit reached',
      );
      return;
    }
    pickLockRef.current = true;
    setPickingSource(source);
    try {
      const result = await pickBillPhoto(source);
      if (result.status === 'picked') {
        setNewPhotos((prev) =>
          existingProofs.length + prev.length >= maxBillPhotos
            ? prev
            : [...prev, result.photo],
        );
      } else if (result.status === 'error') {
        showError(result.message, 'Photo not added');
      }
    } finally {
      pickLockRef.current = false;
      setPickingSource(null);
    }
  };

  const buildClaimItems = (): { items: ExpenseClaimItemInput[]; error: string | null } => {
    if (items.length === 0) {
      return { items: [], error: 'Add at least one expense item.' };
    }
    const optionMap = new Map(optionList.map((type) => [type.id, type]));
    const payload: ExpenseClaimItemInput[] = [];
    for (let index = 0; index < items.length; index += 1) {
      const item = items[index];
      const label = items.length > 1 ? ` for item ${index + 1}` : '';
      if (!item.expenseTypeId) {
        return { items: [], error: `Select an expense type${label}.` };
      }
      const type = optionMap.get(item.expenseTypeId);
      if (!type) {
        return { items: [], error: `Select a valid expense type${label}.` };
      }
      if (!item.expenseSubTypeId) {
        return { items: [], error: `Select an expense sub type${label}.` };
      }
      if (!type.subTypes.some((subType) => subType.id === item.expenseSubTypeId)) {
        return { items: [], error: `Select a valid expense sub type${label}.` };
      }
      const amount = parsePositiveAmount(item.amount);
      if (amount === null) {
        return {
          items: [],
          error: `Enter a valid amount greater than zero with up to 2 decimals${label}.`,
        };
      }
      payload.push({
        expenseTypeId: type.id,
        expenseSubTypeId: item.expenseSubTypeId,
        amount,
      });
    }
    return { items: payload, error: null };
  };

  const save = async () => {
    if (saving || submitLockRef.current) {
      return;
    }
    const errorTitle = isEdit ? 'Expense not updated' : 'Expense not submitted';
    if (isEdit && editDetail && !editDetail.canEdit) {
      showError('This expense can no longer be edited.', errorTitle);
      return;
    }
    const built = buildClaimItems();
    if (built.error) {
      showError(built.error, errorTitle);
      return;
    }
    const dateError = validateExpenseDate(expenseDate, addWindowDays);
    if (dateError) {
      showError(dateError, errorTitle);
      return;
    }
    const total = Math.round(built.items.reduce((sum, item) => sum + item.amount, 0) * 100) / 100;
    if (total <= 0) {
      showError('Enter an amount greater than zero.', errorTitle);
      return;
    }
    const billCount = existingProofs.length + newPhotos.length;
    if (billCount > maxBillPhotos) {
      showError(
        `You can attach up to ${maxBillPhotos} bill ${maxBillPhotos === 1 ? 'photo' : 'photos'}.`,
        errorTitle,
      );
      return;
    }
    if (total >= billRequiredFrom && billCount === 0) {
      showError(
        `Attach a bill photo for expenses of ₹${formatPlainAmount(billRequiredFrom)} or more.`,
        errorTitle,
      );
      return;
    }

    submitLockRef.current = true;
    setSaving(true);
    try {
      const result = await submitExpenseClaimResilient(
        session?.username ?? '',
        {
          expenseId: isEdit ? expenseId : undefined,
          items: built.items,
          expenseDate: expenseDate.trim(),
          remarks: remarks.trim(),
          activityId: linkedActivity?.id || undefined,
          keepProofs: isEdit ? existingProofs : undefined,
        },
        newPhotos,
      );
      if (result.queued) {
        showSuccess(result.message || OFFLINE_SAVED_MESSAGE);
      } else {
        showSuccess(
          result.message || (isEdit ? 'Expense updated successfully.' : 'Expense submitted successfully.'),
        );
      }
      navigation.goBack();
    } catch (error) {
      showError(messageFor(error, 'The expense could not be submitted.'), errorTitle);
    } finally {
      submitLockRef.current = false;
      setSaving(false);
    }
  };

  const bootError = optionsError ?? (isEdit ? editError : null);
  const bootLoading =
    !bootError && (optionsLoading || (isEdit && editLoading) || !settingsSettled);
  const lockedInfo = isEdit && editDetail && !editDetail.canEdit ? buildLockedInfo(editDetail) : null;

  const retryInitial = () => {
    void loadOptions();
    if (settingsFailed || !settings) {
      void loadSettings();
    }
    if (isEdit && (editError || !editDetail)) {
      void loadEditDetail();
    }
  };

  const headerTitle = isEdit ? 'Edit Expense' : 'Add Expense';
  const submitLabel = isEdit ? 'Update expense' : 'Submit expense';

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <WorkspaceHeader title={headerTitle} onBack={() => navigation.goBack()} />

      {bootLoading ? (
        <View style={styles.stateWrap}>
          <ActivityIndicator size="small" color="#D71920" />
          <Text allowFontScaling={false} style={styles.stateMessage}>
            Loading expense form...
          </Text>
        </View>
      ) : bootError ? (
        <View style={styles.stateWrap}>
          <View style={styles.errorIcon}>
            <Ionicons name="alert-circle-outline" size={28} color="#B3141A" />
          </View>
          <Text allowFontScaling={false} style={styles.stateTitle}>
            Unable to load expense
          </Text>
          <Text allowFontScaling={false} style={styles.stateMessage}>
            {bootError}
          </Text>
          <Pressable
            onPress={retryInitial}
            accessibilityRole="button"
            accessibilityLabel="Retry loading expense form"
            testID="retry-expense-form"
            style={({ pressed }) => [styles.stateButton, pressed ? styles.stateButtonPressed : null]}
          >
            <Text allowFontScaling={false} style={styles.stateButtonText}>
              Retry
            </Text>
          </Pressable>
        </View>
      ) : lockedInfo ? (
        <View style={styles.stateWrap} testID="expense-edit-locked">
          <View style={styles.lockedIcon}>
            <Ionicons name="lock-closed-outline" size={28} color="#B3141A" />
          </View>
          <Text allowFontScaling={false} style={styles.stateTitle}>
            {lockedInfo.title}
          </Text>
          <Text allowFontScaling={false} style={styles.stateMessage}>
            {lockedInfo.message}
          </Text>
          <Pressable
            onPress={() => navigation.goBack()}
            accessibilityRole="button"
            accessibilityLabel="Back to expense"
            testID="expense-edit-locked-back"
            style={({ pressed }) => [styles.stateButton, pressed ? styles.stateButtonPressed : null]}
          >
            <Text allowFontScaling={false} style={styles.stateButtonText}>
              Back to expense
            </Text>
          </Pressable>
        </View>
      ) : (
        <KeyboardAvoidingView
          style={styles.flex}
          behavior={Platform.OS === 'ios' ? 'padding' : undefined}
        >
          <ScrollView
            contentContainerStyle={styles.content}
            keyboardShouldPersistTaps="handled"
            showsVerticalScrollIndicator={false}
          >
            <View style={styles.windowBanner}>
              <Ionicons name="time-outline" size={16} color="#B3141A" />
              <Text allowFontScaling={false} style={styles.windowBannerText}>
                {windowHint}
              </Text>
            </View>

            {settingsFailed ? (
              <View style={styles.settingsWarning}>
                <Ionicons name="information-circle-outline" size={15} color="#B45309" />
                <Text allowFontScaling={false} style={styles.settingsWarningText}>
                  Expense limits could not be loaded. Showing default limits.
                </Text>
                {settingsLoading ? (
                  <ActivityIndicator size="small" color="#B45309" />
                ) : (
                  <Pressable
                    onPress={() => {
                      void loadSettings();
                    }}
                    accessibilityRole="button"
                    accessibilityLabel="Retry loading expense limits"
                    hitSlop={8}
                  >
                    <Text allowFontScaling={false} style={styles.settingsRetryText}>
                      Retry
                    </Text>
                  </Pressable>
                )}
              </View>
            ) : null}

            {linkedActivity ? (
              <View style={styles.activityCard} testID="linked-activity-card">
                <View style={styles.activityLabelRow}>
                  <Ionicons name="link-outline" size={13} color="#B3141A" />
                  <Text allowFontScaling={false} style={styles.activityLabel}>
                    LINKED ACTIVITY
                  </Text>
                </View>
                <Text allowFontScaling={false} style={styles.activityName}>
                  {linkedActivity.name}
                </Text>
                {linkedActivity.category ? (
                  <Text allowFontScaling={false} style={styles.activityCategory}>
                    {linkedActivity.category}
                  </Text>
                ) : null}
              </View>
            ) : null}

            <View style={styles.sectionHeader}>
              <Text allowFontScaling={false} style={styles.sectionHeading}>
                Expense Items
              </Text>
              <Text allowFontScaling={false} style={styles.sectionCount}>
                {items.length} / {MAX_EXPENSE_ITEMS}
              </Text>
            </View>

            {items.map((item, index) => (
              <ExpenseItemCard
                key={item.key}
                item={item}
                index={index}
                count={items.length}
                options={optionList}
                disabled={saving}
                onChange={handleChangeItem}
                onRemove={handleRemoveItem}
              />
            ))}

            <Pressable
              onPress={handleAddItem}
              disabled={saving || items.length >= MAX_EXPENSE_ITEMS}
              accessibilityRole="button"
              accessibilityLabel="Add expense item"
              testID="add-expense-item"
              style={({ pressed }) => [
                styles.addItemButton,
                pressed && items.length < MAX_EXPENSE_ITEMS ? styles.addItemButtonPressed : null,
                saving || items.length >= MAX_EXPENSE_ITEMS ? styles.addItemButtonDisabled : null,
              ]}
            >
              <Ionicons name="add-circle-outline" size={18} color="#B3141A" />
              <Text allowFontScaling={false} style={styles.addItemButtonText}>
                Add item
              </Text>
            </Pressable>
            {items.length >= MAX_EXPENSE_ITEMS ? (
              <Text allowFontScaling={false} style={styles.maxItemsHint}>
                You can add up to {MAX_EXPENSE_ITEMS} items per claim.
              </Text>
            ) : null}

            <View style={styles.totalCard}>
              <View style={styles.totalLeft}>
                <Text allowFontScaling={false} style={styles.totalLabel}>
                  Total amount
                </Text>
                <Text allowFontScaling={false} style={styles.totalHint}>
                  {items.length === 1 ? '1 item' : `${items.length} items`}
                </Text>
              </View>
              <Text
                allowFontScaling={false}
                style={styles.totalValue}
                testID="expense-total-amount"
              >
                {formatRupees(totalAmount)}
              </Text>
            </View>

            <View style={styles.fieldGroup}>
              <FormField
                label="Expense date"
                required
                value={expenseDate}
                onChangeText={setExpenseDate}
                placeholder="YYYY-MM-DD"
                keyboardType="numbers-and-punctuation"
                autoCapitalize="none"
                autoCorrect={false}
                editable={!saving}
                maxLength={10}
                testID="expense-date-input"
              />
              <Text allowFontScaling={false} style={styles.fieldHelper}>
                {dateHelper}
              </Text>
            </View>

            <FormField
              label="Remarks"
              value={remarks}
              onChangeText={setRemarks}
              placeholder="Add remarks"
              multiline
              editable={!saving}
              style={styles.multiline}
              testID="expense-remarks-input"
            />

            <ExpenseBillsPicker
              existingProofs={existingProofs}
              newPhotos={newPhotos}
              maxPhotos={maxBillPhotos}
              billRequiredFrom={billRequiredFrom}
              claimTotal={totalAmount}
              token={token}
              pickingSource={pickingSource}
              disabled={saving}
              onPick={(source) => {
                void handlePickPhoto(source);
              }}
              onRemoveExisting={(proof) =>
                setExistingProofs((prev) => prev.filter((item) => item !== proof))
              }
              onRemoveNew={(index) =>
                setNewPhotos((prev) => prev.filter((_, itemIndex) => itemIndex !== index))
              }
              onPreview={(index) => setViewer({ proofs: combinedProofs, index })}
            />

            <Pressable
              onPress={() => {
                void save();
              }}
              disabled={saving}
              accessibilityRole="button"
              accessibilityLabel={submitLabel}
              accessibilityState={{ disabled: saving, busy: saving }}
              testID="submit-expense-button"
              style={({ pressed }) => [
                styles.save,
                pressed && !saving ? styles.savePressed : null,
                saving ? styles.saveDisabled : null,
              ]}
            >
              {saving ? (
                <View style={styles.saveBusyRow}>
                  <ActivityIndicator size="small" color="#FFFFFF" />
                  <Text allowFontScaling={false} style={styles.saveText}>
                    {isEdit ? 'Updating expense...' : 'Submitting expense...'}
                  </Text>
                </View>
              ) : (
                <Text allowFontScaling={false} style={styles.saveText}>
                  {submitLabel}
                </Text>
              )}
            </Pressable>
          </ScrollView>
        </KeyboardAvoidingView>
      )}

      <BillPhotoViewer
        visible={viewer !== null}
        proofs={viewer?.proofs ?? []}
        initialIndex={viewer?.index ?? 0}
        token={token}
        onClose={() => setViewer(null)}
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F3F5F8' },
  flex: { flex: 1 },
  content: { padding: 16, paddingBottom: 36, gap: 12 },
  stateWrap: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 28,
    gap: 10,
  },
  stateTitle: {
    color: '#0F172A',
    fontFamily: fonts.bold,
    fontSize: 17,
    textAlign: 'center',
  },
  stateMessage: {
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 13,
    lineHeight: 19,
    textAlign: 'center',
  },
  stateButton: {
    marginTop: 6,
    paddingHorizontal: 22,
    paddingVertical: 11,
    borderRadius: 10,
    backgroundColor: '#D71920',
  },
  stateButtonPressed: { opacity: 0.86 },
  stateButtonText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 13.5 },
  errorIcon: {
    width: 54,
    height: 54,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 27,
    backgroundColor: '#FDECEC',
  },
  lockedIcon: {
    width: 60,
    height: 60,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 30,
    backgroundColor: '#FDECEC',
  },
  windowBanner: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    paddingHorizontal: 12,
    paddingVertical: 10,
    borderRadius: 11,
    borderWidth: 1,
    borderColor: '#FDECEC',
    backgroundColor: '#FDECEC',
  },
  windowBannerText: {
    flex: 1,
    color: '#B3141A',
    fontFamily: fonts.bold,
    fontSize: 11.5,
    lineHeight: 16,
  },
  settingsWarning: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 7,
    paddingHorizontal: 12,
    paddingVertical: 9,
    borderRadius: 11,
    borderWidth: 1,
    borderColor: '#FDE68A',
    backgroundColor: '#FEF3C7',
  },
  settingsWarningText: {
    flex: 1,
    color: '#B45309',
    fontFamily: fonts.regular,
    fontSize: 11.5,
    lineHeight: 15.5,
  },
  settingsRetryText: {
    color: '#B45309',
    fontFamily: fonts.bold,
    fontSize: 11.5,
    textDecorationLine: 'underline',
  },
  activityCard: {
    padding: 14,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#FDECEC',
    backgroundColor: '#FFFFFF',
  },
  activityLabelRow: { flexDirection: 'row', alignItems: 'center', gap: 5 },
  activityLabel: {
    color: '#B3141A',
    fontFamily: fonts.bold,
    fontSize: 9.5,
    letterSpacing: 0.7,
  },
  activityName: {
    marginTop: 5,
    color: '#0F172A',
    fontFamily: fonts.bold,
    fontSize: 15,
    lineHeight: 20,
  },
  activityCategory: {
    marginTop: 3,
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 12,
    lineHeight: 17,
  },
  sectionHeader: {
    marginTop: 4,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  sectionHeading: { color: '#B3141A', fontFamily: fonts.bold, fontSize: 15 },
  sectionCount: { color: '#94A3B8', fontFamily: fonts.bold, fontSize: 11 },
  addItemButton: {
    minHeight: 46,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 7,
    borderRadius: 12,
    borderWidth: 1.5,
    borderColor: '#F3B4B7',
    borderStyle: 'dashed',
    backgroundColor: '#FDECEC',
  },
  addItemButtonPressed: { backgroundColor: '#FDECEC' },
  addItemButtonDisabled: { opacity: 0.5 },
  addItemButtonText: { color: '#B3141A', fontFamily: fonts.bold, fontSize: 13 },
  maxItemsHint: {
    marginTop: -4,
    textAlign: 'center',
    color: '#94A3B8',
    fontFamily: fonts.regular,
    fontSize: 11.5,
  },
  totalCard: {
    marginTop: 2,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 12,
    paddingHorizontal: 16,
    paddingVertical: 14,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#FDECEC',
    backgroundColor: '#FFFFFF',
    shadowColor: '#0F172A',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.06,
    shadowRadius: 8,
    elevation: 2,
  },
  totalLeft: { flex: 1 },
  totalLabel: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 13.5 },
  totalHint: { marginTop: 2, color: '#94A3B8', fontFamily: fonts.regular, fontSize: 11 },
  totalValue: { color: '#B3141A', fontFamily: fonts.bold, fontSize: 21, lineHeight: 26 },
  fieldGroup: { gap: 5 },
  fieldHelper: {
    paddingHorizontal: 2,
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 11.5,
    lineHeight: 16,
  },
  multiline: { minHeight: 88, textAlignVertical: 'top' },
  save: {
    minHeight: 52,
    marginTop: 6,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 12,
    backgroundColor: '#D71920',
    shadowColor: '#D71920',
    shadowOffset: { width: 0, height: 4 },
    shadowOpacity: 0.22,
    shadowRadius: 8,
    elevation: 3,
  },
  savePressed: { backgroundColor: '#D71920' },
  saveDisabled: { opacity: 0.7 },
  saveBusyRow: { flexDirection: 'row', alignItems: 'center', gap: 9 },
  saveText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 14.5 },
});
