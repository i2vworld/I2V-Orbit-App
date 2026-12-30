import Ionicons from '@expo/vector-icons/Ionicons';
import { useFocusEffect } from '@react-navigation/native';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { LinearGradient } from 'expo-linear-gradient';
import { useCallback, useRef, useState } from 'react';
import {
  ActivityIndicator,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import WorkspaceHeader from '../../components/common/WorkspaceHeader';
import BillPhotoViewer from '../../components/expenses/BillPhotoViewer';
import ExpenseApprovalModal from '../../components/expenses/ExpenseApprovalModal';
import ProofImage from '../../components/expenses/ProofImage';
import {
  collectExpenseProofs,
  expenseStatusKind,
  formatCropAcres,
  formatDisplayDate,
  formatRupees,
  statusLabelFor,
  type ExpenseStatusKind,
} from '../../components/expenses/expenseFormat';
import { fonts } from '../../constants/theme';
import { useToast } from '../../contexts/ToastContext';
import { useAuth } from '../../hooks/useAuth';
import type { ExpenseStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import {
  approveExpense,
  getExpenseDetail,
  rejectExpense,
} from '../../services/api/expenseService';
import type {
  ExpenseApprovalMode,
  ExpenseDetail,
  ExpenseDetailItem,
} from '../../types/expense.types';

type Props = NativeStackScreenProps<ExpenseStackParamList, 'ExpenseDetail'>;

type LoadMode = 'initial' | 'refresh';

const GRADIENT_COLORS = ['#D71920', '#B3141A'] as const;

const PILL_COLORS: Record<ExpenseStatusKind, { backgroundColor: string; borderColor: string }> = {
  pending: { backgroundColor: '#FEF3C7', borderColor: '#FDE68A' },
  approved: { backgroundColor: '#DCFCE7', borderColor: '#DCFCE7' },
  rejected: { backgroundColor: '#FDECEC', borderColor: '#F3B4B7' },
};

const STATUS_TEXT_COLORS: Record<ExpenseStatusKind, string> = {
  pending: '#B45309',
  approved: '#15803D',
  rejected: '#B3141A',
};

function fallbackStatusLabel(kind: ExpenseStatusKind): string {
  if (kind === 'approved') {
    return 'Approved';
  }
  if (kind === 'rejected') {
    return 'Rejected';
  }
  return 'Pending';
}

function messageFor(error: unknown, fallback: string): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return fallback;
}

function buildItems(detail: ExpenseDetail): ExpenseDetailItem[] {
  if (Array.isArray(detail.items) && detail.items.length > 0) {
    return detail.items;
  }
  return [
    {
      expenseTypeId: '',
      expenseType: detail.expenseType || 'Expense',
      expenseSubTypeId: '',
      expenseSubType: '',
      amount: Number(detail.amount) || 0,
      proofs: [],
    },
  ];
}

export default function ExpenseDetailScreen({ navigation, route }: Props) {
  const { expenseId } = route.params;
  const { session } = useAuth();
  const { showSuccess, showError } = useToast();
  const token = session?.accessToken ?? null;

  const [detail, setDetail] = useState<ExpenseDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [action, setAction] = useState<ExpenseApprovalMode | null>(null);
  const [actionSubmitting, setActionSubmitting] = useState(false);
  const [viewer, setViewer] = useState<{ proofs: string[]; index: number } | null>(null);
  const detailRef = useRef<ExpenseDetail | null>(null);

  const applyDetail = useCallback((next: ExpenseDetail) => {
    detailRef.current = next;
    setDetail(next);
  }, []);

  const load = useCallback(
    async (mode: LoadMode) => {
      const hasDetail = detailRef.current !== null;
      if (mode === 'refresh') {
        setRefreshing(true);
      } else if (!hasDetail) {
        setLoading(true);
      }
      try {
        const next = await getExpenseDetail(expenseId);
        applyDetail(next);
        setError(null);
      } catch (loadError) {
        if (detailRef.current) {
          showError(messageFor(loadError, 'The expense could not be refreshed.'), 'Could not refresh expense');
        } else {
          setError(messageFor(loadError, 'The expense could not be loaded.'));
        }
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [applyDetail, expenseId, showError],
  );

  useFocusEffect(
    useCallback(() => {
      void load('initial');
    }, [load]),
  );

  const confirmAction = async (remarks: string) => {
    const current = detailRef.current;
    const mode = action;
    if (!current || !mode || actionSubmitting) {
      return;
    }
    setActionSubmitting(true);
    try {
      const result =
        mode === 'approve'
          ? await approveExpense(current.id, remarks)
          : await rejectExpense(current.id, remarks);
      setAction(null);
      showSuccess(
        result.message || (mode === 'approve' ? 'Expense approved.' : 'Expense rejected.'),
      );
      try {
        const next = await getExpenseDetail(current.id);
        applyDetail(next);
        setError(null);
      } catch (refreshError) {
        showError(
          messageFor(refreshError, 'The expense could not be refreshed.'),
          'Could not refresh expense',
        );
      }
    } catch (actionError) {
      setAction(null);
      showError(
        messageFor(
          actionError,
          mode === 'approve' ? 'The expense could not be approved.' : 'The expense could not be rejected.',
        ),
        mode === 'approve' ? 'Approval failed' : 'Rejection failed',
      );
    } finally {
      setActionSubmitting(false);
    }
  };

  const headerTitle = detail?.canApprove ? 'Expense approval' : 'Expense details';

  const renderBody = (data: ExpenseDetail) => {
    const statusKind = expenseStatusKind(data.status, data.statusLabel);
    const statusLabel = statusLabelFor(data);
    const pillColors = PILL_COLORS[statusKind];
    const itemList = buildItems(data);
    const billProofs = collectExpenseProofs(data);
    const totalAmount = itemList.reduce((sum, item) => sum + (Number(item.amount) || 0), 0);
    const remarks = (data.remarks ?? '').trim();
    const approvalRemarks = (data.approvalRemarks ?? '').trim();
    const activityDate = formatDisplayDate(data.activity?.date) || '—';
    const claimedDate = formatDisplayDate(data.claimedOn) || data.claimedOn || '—';
    const cropAcres = formatCropAcres(data.activity);
    const editableUntil = formatDisplayDate(data.editWindowEndsOn);
    const isOwner =
      !!session?.username
      && !!data.userName
      && session.username.trim().toLowerCase() === data.userName.trim().toLowerCase();
    const showClosedInfo =
      !data.canApprove
      && !data.canEdit
      && statusKind === 'pending'
      && (isOwner || !!data.editWindowEndsOn);
    const closedMessage = editableUntil
      ? `Editing window closed on ${editableUntil}.`
      : 'Editing is no longer available for this expense.';

    const claimMetaParts: string[] = [];
    const claimant = (data.employeeName ?? '').trim() || (data.userName ?? '').trim();
    if (claimant) {
      claimMetaParts.push(`Claimed by ${claimant}`);
    }
    const claimedOnLabel = formatDisplayDate(data.claimedOn);
    if (claimedOnLabel) {
      claimMetaParts.push(`Claimed on ${claimedOnLabel}`);
    }
    const claimMeta = claimMetaParts.join(' · ');
    const history = Array.isArray(data.approvalHistory) ? data.approvalHistory : [];

    return (
      <ScrollView
        contentContainerStyle={styles.content}
        showsVerticalScrollIndicator={false}
        refreshControl={
          <RefreshControl
            refreshing={refreshing}
            onRefresh={() => {
              void load('refresh');
            }}
            tintColor="#D71920"
            colors={['#D71920']}
          />
        }
      >
        {data.activity ? (
          <LinearGradient
            colors={GRADIENT_COLORS}
            start={{ x: 0, y: 0 }}
            end={{ x: 1, y: 1 }}
            style={styles.activityCard}
          >
            <Text allowFontScaling={false} style={styles.activityEyebrow}>
              ACTIVITY
            </Text>
            <Text allowFontScaling={false} style={styles.activityName} numberOfLines={2}>
              {(data.activity.activityName ?? '').trim() || 'Activity'}
            </Text>
            {cropAcres ? (
              <Text allowFontScaling={false} style={styles.activityMeta}>
                {cropAcres}
              </Text>
            ) : null}
            <Text allowFontScaling={false} style={styles.activityDate}>
              Date of Activity: {activityDate}
            </Text>
          </LinearGradient>
        ) : (
          <LinearGradient
            colors={GRADIENT_COLORS}
            start={{ x: 0, y: 0 }}
            end={{ x: 1, y: 1 }}
            style={styles.activityCard}
          >
            <Text allowFontScaling={false} style={styles.activityEyebrow}>
              EXPENSE CLAIM
            </Text>
            <Text allowFontScaling={false} style={styles.activityName} numberOfLines={2}>
              {(data.expenseType ?? '').trim() || 'Expense claim'}
            </Text>
            <Text allowFontScaling={false} style={styles.activityDate}>
              Claimed on: {claimedDate}
            </Text>
          </LinearGradient>
        )}

        <Text allowFontScaling={false} style={styles.sectionHeading}>
          Expense Details
        </Text>
        {itemList.map((item, index) => {
          const itemTitle = (item.expenseType ?? '').trim() || 'Expense';
          const itemSubTitle = (item.expenseSubType ?? '').trim();
          return (
            <View key={`expense-item-${index}`} style={styles.itemCard}>
              <Text allowFontScaling={false} style={styles.itemTitle}>
                {itemTitle}
              </Text>
              {itemSubTitle ? (
                <Text allowFontScaling={false} style={styles.itemSubTitle}>
                  {itemSubTitle}
                </Text>
              ) : null}
              <Text allowFontScaling={false} style={styles.itemAmountLabel}>
                Amount:{' '}
                <Text allowFontScaling={false} style={styles.itemAmountValue}>
                  {formatRupees(item.amount)}
                </Text>
              </Text>
            </View>
          );
        })}

        <View style={styles.totalCard}>
          <View style={styles.totalTop}>
            <View style={styles.totalLeft}>
              <Text allowFontScaling={false} style={styles.totalLabel}>
                Total
              </Text>
              <Text allowFontScaling={false} style={styles.totalValue}>
                {formatRupees(totalAmount)}
              </Text>
            </View>
            <View
              style={[
                styles.statusPill,
                {
                  backgroundColor: pillColors.backgroundColor,
                  borderColor: pillColors.borderColor,
                },
              ]}
            >
              <Text
                allowFontScaling={false}
                style={[styles.statusPillText, { color: STATUS_TEXT_COLORS[statusKind] }]}
              >
                {statusLabel}
              </Text>
            </View>
          </View>
          {claimMeta ? (
            <Text allowFontScaling={false} style={styles.claimMeta}>
              {claimMeta}
            </Text>
          ) : null}
          {approvalRemarks ? (
            <Text allowFontScaling={false} style={styles.approvalRemarks}>
              <Text allowFontScaling={false} style={styles.approvalRemarksLabel}>
                Approval remarks:{' '}
              </Text>
              {approvalRemarks}
            </Text>
          ) : null}
        </View>

        <Text allowFontScaling={false} style={styles.sectionHeading}>
          Remarks
        </Text>
        <View style={styles.card}>
          <Text
            allowFontScaling={false}
            style={remarks ? styles.remarksText : styles.remarksEmpty}
          >
            {remarks || 'No remarks'}
          </Text>
        </View>

        <Text allowFontScaling={false} style={styles.sectionHeading}>
          Bills / Receipts
        </Text>
        {billProofs.length > 0 ? (
          <ScrollView
            horizontal
            showsHorizontalScrollIndicator={false}
            contentContainerStyle={styles.billsRow}
          >
            {billProofs.map((proof, index) => (
              <Pressable
                key={`${proof}-${index}`}
                onPress={() => setViewer({ proofs: billProofs, index })}
                accessibilityRole="button"
                accessibilityLabel={`View bill photo ${index + 1}`}
                testID={`expense-proof-${index + 1}`}
                style={({ pressed }) => [
                  styles.billThumb,
                  pressed ? styles.billThumbPressed : null,
                ]}
              >
                <ProofImage
                  path={proof}
                  token={token}
                  style={styles.billThumbImage}
                  resizeMode="cover"
                  accessibilityLabel={`Bill photo ${index + 1}`}
                />
                <View style={styles.billZoomBadge} pointerEvents="none">
                  <Ionicons name="expand-outline" size={12} color="#FFFFFF" />
                </View>
              </Pressable>
            ))}
          </ScrollView>
        ) : (
          <View style={styles.noBillsCard}>
            <Ionicons name="image-outline" size={18} color="#94A3B8" />
            <Text allowFontScaling={false} style={styles.noBillsText}>
              No bill photos attached
            </Text>
          </View>
        )}

        {history.length > 0 ? (
          <>
            <Text allowFontScaling={false} style={styles.sectionHeading}>
              Approval History
            </Text>
            <View style={styles.card}>
              {history.map((entry, index) => {
                const entryKind = expenseStatusKind(entry.status, entry.statusLabel);
                const entryDate = formatDisplayDate(entry.approvedDate);
                const entryBy = (entry.approvedBy ?? '').trim();
                const entryRemarks = (entry.remarks ?? '').trim();
                const entryLabel =
                  (entry.statusLabel ?? '').trim() || fallbackStatusLabel(entryKind);
                return (
                  <View
                    key={`approval-history-${index}`}
                    style={[styles.historyRow, index > 0 ? styles.historyRowDivider : null]}
                  >
                    <View style={styles.historyTop}>
                      <Text
                        allowFontScaling={false}
                        style={[styles.historyStatus, { color: STATUS_TEXT_COLORS[entryKind] }]}
                      >
                        {entryLabel}
                      </Text>
                      {entryDate ? (
                        <Text allowFontScaling={false} style={styles.historyDate}>
                          {entryDate}
                        </Text>
                      ) : null}
                    </View>
                    {entryBy ? (
                      <Text allowFontScaling={false} style={styles.historyBy}>
                        By {entryBy}
                      </Text>
                    ) : null}
                    {entryRemarks ? (
                      <Text allowFontScaling={false} style={styles.historyRemarks}>
                        {entryRemarks}
                      </Text>
                    ) : null}
                  </View>
                );
              })}
            </View>
          </>
        ) : null}

        {data.canApprove ? (
          <View style={styles.actionsRow}>
            <Pressable
              onPress={() => {
                if (!actionSubmitting) {
                  setAction('approve');
                }
              }}
              disabled={actionSubmitting}
              accessibilityRole="button"
              accessibilityLabel="Approve expense"
              accessibilityState={{ disabled: actionSubmitting }}
              testID="approve-expense-button"
              style={({ pressed }) => [
                styles.actionButton,
                styles.approveButton,
                pressed && !actionSubmitting ? styles.approvePressed : null,
                actionSubmitting ? styles.actionButtonDisabled : null,
              ]}
            >
              <Text allowFontScaling={false} style={styles.actionText}>
                Approve
              </Text>
            </Pressable>
            <Pressable
              onPress={() => {
                if (!actionSubmitting) {
                  setAction('reject');
                }
              }}
              disabled={actionSubmitting}
              accessibilityRole="button"
              accessibilityLabel="Reject expense"
              accessibilityState={{ disabled: actionSubmitting }}
              testID="reject-expense-button"
              style={({ pressed }) => [
                styles.actionButton,
                styles.rejectButton,
                pressed && !actionSubmitting ? styles.rejectPressed : null,
                actionSubmitting ? styles.actionButtonDisabled : null,
              ]}
            >
              <Text allowFontScaling={false} style={styles.actionText}>
                Reject
              </Text>
            </Pressable>
          </View>
        ) : data.canEdit ? (
          <>
            <Pressable
              onPress={() => navigation.navigate('AddExpense', { expenseId: data.id })}
              accessibilityRole="button"
              accessibilityLabel="Edit expense"
              testID="edit-expense-button"
              style={({ pressed }) => [
                styles.editButton,
                pressed ? styles.editButtonPressed : null,
              ]}
            >
              <Ionicons name="create-outline" size={18} color="#FFFFFF" />
              <Text allowFontScaling={false} style={styles.editButtonText}>
                Edit Expense
              </Text>
            </Pressable>
            {editableUntil ? (
              <Text allowFontScaling={false} style={styles.editableHint}>
                Editable until {editableUntil}
              </Text>
            ) : null}
          </>
        ) : showClosedInfo ? (
          <View style={styles.infoBox} testID="expense-edit-window-closed">
            <Ionicons name="lock-closed-outline" size={16} color="#B45309" />
            <Text allowFontScaling={false} style={styles.infoText}>
              {closedMessage}
            </Text>
          </View>
        ) : null}
      </ScrollView>
    );
  };

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <WorkspaceHeader title={headerTitle} onBack={() => navigation.goBack()} />
      {loading && !detail ? (
        <View style={styles.center}>
          <ActivityIndicator size="small" color="#D71920" />
          <Text allowFontScaling={false} style={styles.loadingText}>
            Loading expense...
          </Text>
        </View>
      ) : error && !detail ? (
        <View style={styles.center}>
          <View style={styles.errorIcon}>
            <Ionicons name="alert-circle-outline" size={28} color="#B3141A" />
          </View>
          <Text allowFontScaling={false} style={styles.error}>
            {error}
          </Text>
          <Pressable
            onPress={() => {
              void load('initial');
            }}
            accessibilityRole="button"
            accessibilityLabel="Retry loading expense"
            testID="retry-expense-detail"
            style={styles.retry}
          >
            <Text allowFontScaling={false} style={styles.retryText}>
              Retry
            </Text>
          </Pressable>
        </View>
      ) : detail ? (
        renderBody(detail)
      ) : null}

      <ExpenseApprovalModal
        visible={action !== null}
        mode={action ?? 'approve'}
        submitting={actionSubmitting}
        onCancel={() => {
          if (!actionSubmitting) {
            setAction(null);
          }
        }}
        onConfirm={(remarks) => {
          void confirmAction(remarks);
        }}
      />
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
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 10, padding: 24 },
  loadingText: { color: '#64748B', fontFamily: fonts.regular, fontSize: 12.5 },
  errorIcon: {
    width: 54,
    height: 54,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 27,
    backgroundColor: '#FDECEC',
  },
  error: { color: '#B3141A', fontFamily: fonts.regular, fontSize: 13, textAlign: 'center', lineHeight: 18 },
  retry: {
    paddingHorizontal: 18,
    paddingVertical: 9,
    borderRadius: 9,
    backgroundColor: '#D71920',
  },
  retryText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 12.5 },
  content: { padding: 16, paddingBottom: 36, gap: 11 },
  activityCard: {
    paddingHorizontal: 18,
    paddingVertical: 18,
    borderRadius: 16,
    shadowColor: '#D71920',
    shadowOffset: { width: 0, height: 6 },
    shadowOpacity: 0.25,
    shadowRadius: 12,
    elevation: 5,
  },
  activityEyebrow: {
    color: 'rgba(255,255,255,0.82)',
    fontFamily: fonts.bold,
    fontSize: 10,
    letterSpacing: 1,
  },
  activityName: {
    marginTop: 6,
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 20,
    lineHeight: 26,
  },
  activityMeta: {
    marginTop: 6,
    color: 'rgba(255,255,255,0.94)',
    fontFamily: fonts.bold,
    fontSize: 13.5,
    letterSpacing: 0.2,
  },
  activityDate: {
    marginTop: 5,
    color: 'rgba(255,255,255,0.88)',
    fontFamily: fonts.regular,
    fontSize: 12.5,
  },
  sectionHeading: {
    marginTop: 6,
    marginBottom: -2,
    color: '#B3141A',
    fontFamily: fonts.bold,
    fontSize: 15,
  },
  card: {
    padding: 14,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
    shadowColor: '#0F172A',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.05,
    shadowRadius: 8,
    elevation: 2,
  },
  itemCard: {
    padding: 15,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
    shadowColor: '#0F172A',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.05,
    shadowRadius: 8,
    elevation: 2,
  },
  itemTitle: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 14.5, lineHeight: 20 },
  itemSubTitle: {
    marginTop: 3,
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 12.5,
    lineHeight: 17,
  },
  itemAmountLabel: {
    marginTop: 8,
    color: '#475569',
    fontFamily: fonts.regular,
    fontSize: 13,
  },
  itemAmountValue: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 13.5 },
  totalCard: {
    marginTop: 2,
    padding: 15,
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
  totalTop: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 12 },
  totalLeft: { flex: 1 },
  totalLabel: {
    color: '#64748B',
    fontFamily: fonts.bold,
    fontSize: 12.5,
  },
  totalValue: {
    marginTop: 3,
    color: '#B3141A',
    fontFamily: fonts.bold,
    fontSize: 21,
    lineHeight: 26,
  },
  statusPill: {
    paddingHorizontal: 12,
    paddingVertical: 6,
    borderRadius: 999,
    borderWidth: 1,
  },
  statusPillText: { fontFamily: fonts.bold, fontSize: 11.5 },
  claimMeta: {
    marginTop: 11,
    paddingTop: 10,
    borderTopWidth: 1,
    borderTopColor: '#EEF2F6',
    color: '#94A3B8',
    fontFamily: fonts.regular,
    fontSize: 11.5,
    lineHeight: 16,
  },
  approvalRemarks: {
    marginTop: 6,
    color: '#475569',
    fontFamily: fonts.regular,
    fontSize: 12,
    lineHeight: 17,
  },
  approvalRemarksLabel: { fontFamily: fonts.bold, color: '#1E293B' },
  remarksText: { color: '#1E293B', fontFamily: fonts.regular, fontSize: 13.5, lineHeight: 20 },
  remarksEmpty: { color: '#94A3B8', fontFamily: fonts.regular, fontSize: 13 },
  billsRow: { gap: 10, paddingVertical: 2, paddingRight: 4 },
  billThumb: {
    width: 96,
    height: 96,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#EEF2F6',
    overflow: 'hidden',
  },
  billThumbPressed: { opacity: 0.82 },
  billThumbImage: { width: '100%', height: '100%' },
  billZoomBadge: {
    position: 'absolute',
    right: 6,
    bottom: 6,
    width: 22,
    height: 22,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 11,
    backgroundColor: 'rgba(17,18,20,0.62)',
  },
  noBillsCard: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    paddingHorizontal: 14,
    paddingVertical: 14,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    borderStyle: 'dashed',
    backgroundColor: '#FFFFFF',
  },
  noBillsText: { color: '#94A3B8', fontFamily: fonts.regular, fontSize: 12.5 },
  historyRow: { paddingVertical: 10 },
  historyRowDivider: { borderTopWidth: 1, borderTopColor: '#EEF2F6' },
  historyTop: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 10 },
  historyStatus: { flex: 1, fontFamily: fonts.bold, fontSize: 12.5 },
  historyDate: { color: '#94A3B8', fontFamily: fonts.regular, fontSize: 11 },
  historyBy: { marginTop: 3, color: '#475569', fontFamily: fonts.regular, fontSize: 12 },
  historyRemarks: { marginTop: 4, color: '#64748B', fontFamily: fonts.regular, fontSize: 12.5, lineHeight: 18 },
  actionsRow: { marginTop: 8, flexDirection: 'row', alignItems: 'center', gap: 12 },
  actionButton: {
    flex: 1,
    minHeight: 50,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 12,
  },
  actionButtonDisabled: { opacity: 0.6 },
  approveButton: { backgroundColor: '#16A34A' },
  approvePressed: { backgroundColor: '#15803D' },
  rejectButton: { backgroundColor: '#D71920' },
  rejectPressed: { backgroundColor: '#D71920' },
  actionText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 15.5 },
  editButton: {
    minHeight: 50,
    marginTop: 8,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    borderRadius: 12,
    backgroundColor: '#D71920',
    shadowColor: '#D71920',
    shadowOffset: { width: 0, height: 4 },
    shadowOpacity: 0.22,
    shadowRadius: 8,
    elevation: 3,
  },
  editButtonPressed: { backgroundColor: '#B3141A' },
  editButtonText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 15 },
  editableHint: {
    textAlign: 'center',
    color: '#94A3B8',
    fontFamily: fonts.regular,
    fontSize: 12,
  },
  infoBox: {
    marginTop: 6,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    paddingHorizontal: 14,
    paddingVertical: 12,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#FDE68A',
    backgroundColor: '#FEF3C7',
  },
  infoText: {
    flex: 1,
    color: '#B45309',
    fontFamily: fonts.regular,
    fontSize: 12.5,
    lineHeight: 18,
  },
});
