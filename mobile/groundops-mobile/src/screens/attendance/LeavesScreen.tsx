import Ionicons from '@expo/vector-icons/Ionicons';
import { useFocusEffect, useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { useCallback, useMemo, useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  Pressable,
  RefreshControl,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import LeaveApprovalModal from '../../components/attendance/LeaveApprovalModal';
import WorkspaceHeader from '../../components/common/WorkspaceHeader';
import { formatDisplayDate } from '../../components/expenses/expenseFormat';
import { fonts } from '../../constants/theme';
import { useToast } from '../../contexts/ToastContext';
import { isFeatureGranted } from '../../features/featureRegistry';
import { useAuth } from '../../hooks/useAuth';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import { getMyLeaves } from '../../services/api/leaveService';
import {
  approveLeave,
  getLeaveApprovals,
  rejectLeave,
} from '../../services/api/leaveApprovalService';
import type { LeavePage, LeaveRecord } from '../../types/attendance.types';
import {
  LEAVE_APPROVAL_FEATURE_ID,
  type LeaveApprovalMode,
  type LeaveApprovalRow,
} from '../../types/leaveApproval.types';
import { formatLegacyDate } from '../../utils/dateTime';

type Tab = 'pending' | 'completed';
type LeaveView = 'my' | 'approvals';

type ApprovalStatusKind = 'pending' | 'supervisor' | 'om' | 'finance' | 'rejected';

const APPROVAL_STATUS_FALLBACK: Record<ApprovalStatusKind, string> = {
  pending: 'Pending',
  supervisor: 'Supervisor approved',
  om: 'OM approved',
  finance: 'Finance approved',
  rejected: 'Rejected',
};

const APPROVAL_STATUS_PILL: Record<
  ApprovalStatusKind,
  { backgroundColor: string; borderColor: string; textColor: string }
> = {
  pending: { backgroundColor: '#FEF3C7', borderColor: '#FDE68A', textColor: '#B45309' },
  supervisor: { backgroundColor: '#DBEAFE', borderColor: '#BFDBFE', textColor: '#1D4ED8' },
  om: { backgroundColor: '#FDECEC', borderColor: '#FDECEC', textColor: '#B3141A' },
  finance: { backgroundColor: '#DCFCE7', borderColor: '#DCFCE7', textColor: '#15803D' },
  rejected: { backgroundColor: '#FDECEC', borderColor: '#F3B4B7', textColor: '#B3141A' },
};

function messageFor(error: unknown, fallback = 'Leaves could not be loaded.'): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return fallback;
}

function approvalStatusKind(
  row: Pick<LeaveApprovalRow, 'status' | 'statusLabel'>,
): ApprovalStatusKind {
  const code = String(row.status ?? '').trim();
  if (code === '1') return 'supervisor';
  if (code === '2') return 'om';
  if (code === '3') return 'finance';
  if (code === '4') return 'rejected';
  if (code === '0') return 'pending';
  const label = (row.statusLabel ?? '').trim().toLowerCase();
  if (label.includes('reject')) return 'rejected';
  if (label.includes('finance')) return 'finance';
  if (label.includes('supervisor')) return 'supervisor';
  if (
    label.includes('operational')
    || label.includes('manager')
    || label.startsWith('om')
    || label.includes(' om')
  ) {
    return 'om';
  }
  if (label.includes('approv')) return 'finance';
  return 'pending';
}

function approvalEmployeeName(row: LeaveApprovalRow): string {
  const name = (row.employeeName ?? '').trim() || (row.userName ?? '').trim();
  return name || 'Employee';
}

function formatApprovalDateRange(
  fromDate: string | null | undefined,
  toDate: string | null | undefined,
): string {
  const fromRaw = (fromDate ?? '').trim();
  const toRaw = (toDate ?? '').trim();
  const from = formatDisplayDate(fromRaw) || '—';
  const to = formatDisplayDate(toRaw) || '—';
  if (fromRaw && toRaw && fromRaw === toRaw) {
    return from;
  }
  return `${from} → ${to}`;
}

function LeaveRowView({ leave }: { leave: LeaveRecord }) {
  return (
    <View style={styles.row}>
      <View style={styles.rowTop}>
        <Text allowFontScaling={false} style={styles.purpose} numberOfLines={1}>
          {leave.purpose || 'Leave'}
        </Text>
        <Text allowFontScaling={false} style={styles.status}>
          {leave.statusLabel}
        </Text>
      </View>
      <Text allowFontScaling={false} style={styles.dates}>
        {formatLegacyDate(leave.fromDate)} - {formatLegacyDate(leave.toDate)}
      </Text>
      {leave.remarks ? (
        <Text allowFontScaling={false} style={styles.remarks} numberOfLines={2}>
          {leave.remarks}
        </Text>
      ) : null}
    </View>
  );
}

function ApprovalCard({
  row,
  disabled,
  onApprove,
  onReject,
}: {
  row: LeaveApprovalRow;
  disabled: boolean;
  onApprove: (row: LeaveApprovalRow) => void;
  onReject: (row: LeaveApprovalRow) => void;
}) {
  const kind = approvalStatusKind(row);
  const statusLabel = (row.statusLabel ?? '').trim() || APPROVAL_STATUS_FALLBACK[kind];
  const pill = APPROVAL_STATUS_PILL[kind];
  const employeeName = approvalEmployeeName(row);
  const roleName = (row.roleName ?? '').trim();
  const purpose = (row.purpose ?? '').trim();
  const remarks = (row.remarks ?? '').trim();
  const dateRange = formatApprovalDateRange(row.fromDate, row.toDate);
  const createdLabel = formatDisplayDate(row.createdAt);

  return (
    <View style={styles.approvalCard} testID={`leave-approval-row-${row.id}`}>
      <View style={styles.approvalTop}>
        <View style={styles.approvalIdentity}>
          <Text allowFontScaling={false} style={styles.approvalName} numberOfLines={1}>
            {employeeName}
          </Text>
          {roleName ? (
            <Text allowFontScaling={false} style={styles.approvalRole} numberOfLines={1}>
              {roleName}
            </Text>
          ) : null}
        </View>
        <View
          style={[
            styles.statusPill,
            { backgroundColor: pill.backgroundColor, borderColor: pill.borderColor },
          ]}
        >
          <Text
            allowFontScaling={false}
            style={[styles.statusPillText, { color: pill.textColor }]}
          >
            {statusLabel}
          </Text>
        </View>
      </View>

      <View style={styles.approvalDateRow}>
        <Ionicons name="calendar-outline" size={14} color="#64748B" />
        <Text allowFontScaling={false} style={styles.approvalDates}>
          {dateRange}
        </Text>
      </View>

      {purpose ? (
        <View style={styles.purposeBox}>
          <Text allowFontScaling={false} style={styles.purposeLabel}>
            PURPOSE
          </Text>
          <Text allowFontScaling={false} style={styles.purposeText} numberOfLines={3}>
            {purpose}
          </Text>
        </View>
      ) : null}

      {remarks ? (
        <Text allowFontScaling={false} style={styles.approvalRemarks} numberOfLines={2}>
          <Text allowFontScaling={false} style={styles.approvalRemarksLabel}>
            Remarks:{' '}
          </Text>
          {remarks}
        </Text>
      ) : null}

      {createdLabel ? (
        <Text allowFontScaling={false} style={styles.approvalCreated}>
          Requested on {createdLabel}
        </Text>
      ) : null}

      <View style={styles.approvalActions}>
        <Pressable
          onPress={() => onApprove(row)}
          disabled={disabled}
          accessibilityRole="button"
          accessibilityLabel={`Approve leave for ${employeeName}`}
          accessibilityState={{ disabled }}
          testID={`approve-leave-${row.id}`}
          style={({ pressed }) => [
            styles.approvalAction,
            styles.approveButton,
            pressed && !disabled ? styles.approvePressed : null,
            disabled ? styles.actionDisabled : null,
          ]}
        >
          <Ionicons name="checkmark" size={16} color="#FFFFFF" />
          <Text allowFontScaling={false} style={styles.approvalActionText}>
            Approve
          </Text>
        </Pressable>
        <Pressable
          onPress={() => onReject(row)}
          disabled={disabled}
          accessibilityRole="button"
          accessibilityLabel={`Reject leave for ${employeeName}`}
          accessibilityState={{ disabled }}
          testID={`reject-leave-${row.id}`}
          style={({ pressed }) => [
            styles.approvalAction,
            styles.rejectButton,
            pressed && !disabled ? styles.rejectPressed : null,
            disabled ? styles.actionDisabled : null,
          ]}
        >
          <Ionicons name="close" size={16} color="#FFFFFF" />
          <Text allowFontScaling={false} style={styles.approvalActionText}>
            Reject
          </Text>
        </Pressable>
      </View>
    </View>
  );
}

export default function LeavesScreen() {
  const navigation = useNavigation<NativeStackNavigationProp<AppStackParamList>>();
  const { session, permissions } = useAuth();
  const { showSuccess, showError } = useToast();
  const [tab, setTab] = useState<Tab>('pending');
  const [leaves, setLeaves] = useState<LeavePage | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const canApproveLeaves = isFeatureGranted(permissions, LEAVE_APPROVAL_FEATURE_ID);
  const [view, setView] = useState<LeaveView>('my');
  const activeView: LeaveView = canApproveLeaves ? view : 'my';

  const [approvals, setApprovals] = useState<LeaveApprovalRow[] | null>(null);
  const [approvalsLoading, setApprovalsLoading] = useState(false);
  const [approvalsRefreshing, setApprovalsRefreshing] = useState(false);
  const [approvalsError, setApprovalsError] = useState<string | null>(null);
  const [actionTarget, setActionTarget] = useState<{
    row: LeaveApprovalRow;
    mode: LeaveApprovalMode;
  } | null>(null);
  const [actionSubmitting, setActionSubmitting] = useState(false);

  const load = useCallback(
    async (isRefresh = false) => {
      if (!session?.username) {
        setLoading(false);
        return;
      }
      if (isRefresh) {
        setRefreshing(true);
      } else {
        setLoading(true);
      }
      setError(null);
      try {
        setLeaves(await getMyLeaves(session.username));
      } catch (loadError) {
        setError(messageFor(loadError));
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [session?.username],
  );

  const loadApprovals = useCallback(async (isRefresh = false) => {
    if (isRefresh) {
      setApprovalsRefreshing(true);
    } else {
      setApprovalsLoading(true);
    }
    setApprovalsError(null);
    try {
      setApprovals(await getLeaveApprovals());
    } catch (loadError) {
      setApprovalsError(messageFor(loadError, 'Leave requests could not be loaded.'));
    } finally {
      setApprovalsLoading(false);
      setApprovalsRefreshing(false);
    }
  }, []);

  useFocusEffect(
    useCallback(() => {
      void load();
    }, [load]),
  );

  useFocusEffect(
    useCallback(() => {
      if (!canApproveLeaves || activeView !== 'approvals') {
        return;
      }
      void loadApprovals();
    }, [activeView, canApproveLeaves, loadApprovals]),
  );

  const confirmAction = async (remarks: string) => {
    const target = actionTarget;
    if (!target || actionSubmitting) {
      return;
    }
    setActionSubmitting(true);
    try {
      const result =
        target.mode === 'approve'
          ? await approveLeave(target.row.id, remarks)
          : await rejectLeave(target.row.id, remarks);
      setActionTarget(null);
      showSuccess(
        result.message ||
          (target.mode === 'approve'
            ? 'Leave approved successfully.'
            : 'Leave rejected successfully.'),
      );
      // Remove the handled request in place immediately, then re-sync with the server.
      setApprovals((current) =>
        current ? current.filter((item) => item.id !== target.row.id) : current,
      );
      try {
        const next = await getLeaveApprovals();
        setApprovals(next);
        setApprovalsError(null);
      } catch (refreshError) {
        showError(
          messageFor(refreshError, 'Leave requests could not be refreshed.'),
          'Could not refresh leaves',
        );
      }
    } catch (actionError) {
      setActionTarget(null);
      showError(messageFor(actionError, 'Leave could not be updated.'), 'Leave not updated');
    } finally {
      setActionSubmitting(false);
    }
  };

  const visible = useMemo(
    () =>
      (leaves?.content ?? []).filter((leave) =>
        tab === 'pending' ? leave.statusCode === 0 : leave.statusCode !== 0,
      ),
    [leaves?.content, tab],
  );

  const showingApprovals = canApproveLeaves && activeView === 'approvals';

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <WorkspaceHeader title="Leaves" onBack={() => navigation.goBack()} />

      {canApproveLeaves ? (
        <View style={styles.scopeSwitch}>
          <Pressable
            onPress={() => setView('my')}
            accessibilityRole="button"
            accessibilityLabel="My Leaves"
            accessibilityState={{ selected: activeView === 'my' }}
            testID="leaves-scope-my"
            style={[styles.scopeOption, activeView === 'my' ? styles.scopeOptionActive : null]}
          >
            <Text
              allowFontScaling={false}
              style={[
                styles.scopeOptionText,
                activeView === 'my' ? styles.scopeOptionTextActive : null,
              ]}
            >
              My Leaves
            </Text>
          </Pressable>
          <Pressable
            onPress={() => setView('approvals')}
            accessibilityRole="button"
            accessibilityLabel="Approvals"
            accessibilityState={{ selected: activeView === 'approvals' }}
            testID="leaves-scope-approvals"
            style={[
              styles.scopeOption,
              activeView === 'approvals' ? styles.scopeOptionActive : null,
            ]}
          >
            <Text
              allowFontScaling={false}
              style={[
                styles.scopeOptionText,
                activeView === 'approvals' ? styles.scopeOptionTextActive : null,
              ]}
            >
              Approvals
            </Text>
          </Pressable>
        </View>
      ) : null}

      {showingApprovals ? (
        approvalsLoading && !approvals ? (
          <View style={styles.center}>
            <ActivityIndicator size="small" color="#D71920" />
          </View>
        ) : approvalsError ? (
          <View style={styles.center}>
            <Text allowFontScaling={false} style={styles.error}>
              {approvalsError}
            </Text>
            <Pressable
              onPress={() => {
                void loadApprovals();
              }}
              accessibilityRole="button"
              accessibilityLabel="Retry loading leave approvals"
              testID="retry-leave-approvals"
              style={styles.retry}
            >
              <Text allowFontScaling={false} style={styles.retryText}>
                Retry
              </Text>
            </Pressable>
          </View>
        ) : (
          <FlatList
            data={approvals ?? []}
            keyExtractor={(item) => item.id}
            renderItem={({ item }) => (
              <ApprovalCard
                row={item}
                disabled={actionSubmitting}
                onApprove={(row) => {
                  if (!actionSubmitting) {
                    setActionTarget({ row, mode: 'approve' });
                  }
                }}
                onReject={(row) => {
                  if (!actionSubmitting) {
                    setActionTarget({ row, mode: 'reject' });
                  }
                }}
              />
            )}
            contentContainerStyle={styles.list}
            refreshControl={
              <RefreshControl
                refreshing={approvalsRefreshing}
                onRefresh={() => {
                  void loadApprovals(true);
                }}
                tintColor="#D71920"
              />
            }
            ListEmptyComponent={
              <View style={styles.empty}>
                <Ionicons name="file-tray-outline" size={30} color="#CBD5E1" />
                <Text allowFontScaling={false} style={styles.emptyTitle}>
                  No leave requests awaiting your approval
                </Text>
                <Text allowFontScaling={false} style={styles.emptyText}>
                  New leave requests that need your approval will appear here.
                </Text>
              </View>
            }
          />
        )
      ) : (
        <>
          <View style={[styles.tabs, canApproveLeaves ? styles.tabsWithSwitch : null]}>
            <Pressable
              onPress={() => setTab('pending')}
              accessibilityRole="button"
              accessibilityLabel="To be approved"
              style={[styles.tab, tab === 'pending' ? styles.tabActive : null]}
            >
              <Text
                allowFontScaling={false}
                style={[styles.tabText, tab === 'pending' ? styles.tabTextActive : null]}
              >
                To be approved
              </Text>
            </Pressable>
            <Pressable
              onPress={() => setTab('completed')}
              accessibilityRole="button"
              accessibilityLabel="Approved or rejected"
              style={[styles.tab, tab === 'completed' ? styles.tabActive : null]}
            >
              <Text
                allowFontScaling={false}
                style={[styles.tabText, tab === 'completed' ? styles.tabTextActive : null]}
              >
                Approved / Rejected
              </Text>
            </Pressable>
          </View>

          <Pressable
            onPress={() => navigation.navigate('AddLeave')}
            accessibilityRole="button"
            accessibilityLabel="New leave request"
            style={styles.addButton}
          >
            <Ionicons name="add" size={18} color="#FFFFFF" />
            <Text style={styles.addText}>New leave request</Text>
          </Pressable>

          {loading && !leaves ? (
            <View style={styles.center}>
              <ActivityIndicator size="small" color="#D71920" />
            </View>
          ) : error ? (
            <View style={styles.center}>
              <Text style={styles.error}>{error}</Text>
              <Pressable onPress={() => { void load(); }} style={styles.retry}>
                <Text style={styles.retryText}>Retry</Text>
              </Pressable>
            </View>
          ) : (
            <FlatList
              data={visible}
              keyExtractor={(item) => item.id}
              renderItem={({ item }) => <LeaveRowView leave={item} />}
              contentContainerStyle={styles.list}
              refreshControl={
                <RefreshControl
                  refreshing={refreshing}
                  onRefresh={() => { void load(true); }}
                  tintColor="#D71920"
                />
              }
              ListEmptyComponent={
                <View style={styles.empty}>
                  <Text style={styles.emptyTitle}>No leave requests</Text>
                  <Text style={styles.emptyText}>
                    {tab === 'pending'
                      ? 'Leave requests awaiting approval will appear here.'
                      : 'Approved and rejected leave requests will appear here.'}
                  </Text>
                </View>
              }
            />
          )}
        </>
      )}

      {canApproveLeaves ? (
        <LeaveApprovalModal
          visible={actionTarget !== null}
          mode={actionTarget?.mode ?? 'approve'}
          employeeName={actionTarget ? approvalEmployeeName(actionTarget.row) : ''}
          dateRange={
            actionTarget
              ? formatApprovalDateRange(actionTarget.row.fromDate, actionTarget.row.toDate)
              : ''
          }
          submitting={actionSubmitting}
          onCancel={() => {
            if (!actionSubmitting) {
              setActionTarget(null);
            }
          }}
          onConfirm={(remarks) => {
            void confirmAction(remarks);
          }}
        />
      ) : null}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F3F5F8' },
  scopeSwitch: {
    marginHorizontal: 14,
    marginTop: 12,
    padding: 3,
    flexDirection: 'row',
    borderRadius: 11,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  scopeOption: {
    flex: 1,
    minHeight: 38,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 8,
  },
  scopeOptionActive: { backgroundColor: '#0F172A' },
  scopeOptionText: { color: '#64748B', fontFamily: fonts.bold, fontSize: 12.5 },
  scopeOptionTextActive: { color: '#FFFFFF' },
  tabs: {
    margin: 14,
    marginBottom: 10,
    padding: 3,
    flexDirection: 'row',
    borderRadius: 10,
    backgroundColor: '#EEF2F6',
  },
  tabsWithSwitch: { marginTop: 10 },
  tab: { flex: 1, minHeight: 36, alignItems: 'center', justifyContent: 'center', borderRadius: 8 },
  tabActive: { backgroundColor: '#FFFFFF' },
  tabText: { color: '#64748B', fontFamily: fonts.bold, fontSize: 11.5, textAlign: 'center' },
  tabTextActive: { color: '#0F172A' },
  addButton: {
    minHeight: 42,
    marginHorizontal: 14,
    marginBottom: 10,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 7,
    borderRadius: 9,
    backgroundColor: '#D71920',
  },
  addText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 13 },
  list: { paddingHorizontal: 14, paddingBottom: 30, gap: 10, flexGrow: 1 },
  row: {
    padding: 13,
    borderRadius: 11,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  rowTop: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  purpose: { flex: 1, color: '#0F172A', fontFamily: fonts.bold, fontSize: 13.5 },
  status: { color: '#64748B', fontFamily: fonts.regular, fontSize: 10.5 },
  dates: { marginTop: 5, color: '#475569', fontFamily: fonts.regular, fontSize: 11.5 },
  remarks: { marginTop: 5, color: '#94A3B8', fontFamily: fonts.regular, fontSize: 11 },
  approvalCard: {
    padding: 13,
    borderRadius: 11,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  approvalTop: { flexDirection: 'row', alignItems: 'flex-start', gap: 10 },
  approvalIdentity: { flex: 1 },
  approvalName: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 13.5 },
  approvalRole: { marginTop: 2, color: '#64748B', fontFamily: fonts.regular, fontSize: 10.5 },
  statusPill: {
    paddingHorizontal: 9,
    paddingVertical: 4.5,
    borderRadius: 999,
    borderWidth: 1,
  },
  statusPillText: { fontFamily: fonts.bold, fontSize: 10 },
  approvalDateRow: { marginTop: 8, flexDirection: 'row', alignItems: 'center', gap: 6 },
  approvalDates: { flex: 1, color: '#1E293B', fontFamily: fonts.bold, fontSize: 12 },
  purposeBox: {
    marginTop: 9,
    paddingHorizontal: 10,
    paddingVertical: 8,
    borderRadius: 9,
    backgroundColor: '#F3F5F8',
  },
  purposeLabel: {
    color: '#64748B',
    fontFamily: fonts.bold,
    fontSize: 9,
    letterSpacing: 0.5,
  },
  purposeText: {
    marginTop: 2,
    color: '#1E293B',
    fontFamily: fonts.regular,
    fontSize: 12.5,
    lineHeight: 17,
  },
  approvalRemarks: {
    marginTop: 8,
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 11.5,
    lineHeight: 16,
  },
  approvalRemarksLabel: { color: '#475569', fontFamily: fonts.bold },
  approvalCreated: {
    marginTop: 8,
    color: '#94A3B8',
    fontFamily: fonts.regular,
    fontSize: 10.5,
  },
  approvalActions: {
    marginTop: 11,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
  },
  approvalAction: {
    flex: 1,
    minHeight: 40,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 5,
    borderRadius: 9,
  },
  approveButton: { backgroundColor: '#16A34A' },
  approvePressed: { backgroundColor: '#15803D' },
  rejectButton: { backgroundColor: '#D71920' },
  rejectPressed: { backgroundColor: '#D71920' },
  actionDisabled: { opacity: 0.55 },
  approvalActionText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 12.5 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 10, padding: 24 },
  error: { color: '#B3141A', fontFamily: fonts.regular, fontSize: 13, textAlign: 'center' },
  retry: { paddingHorizontal: 16, paddingVertical: 8, borderRadius: 8, backgroundColor: '#EEF2F6' },
  retryText: { color: '#1E293B', fontFamily: fonts.bold, fontSize: 12 },
  empty: { flex: 1, alignItems: 'center', justifyContent: 'center', paddingVertical: 70, gap: 6 },
  emptyTitle: { color: '#475569', fontFamily: fonts.bold, fontSize: 13.5, textAlign: 'center' },
  emptyText: {
    color: '#94A3B8',
    fontFamily: fonts.regular,
    fontSize: 12,
    lineHeight: 17,
    textAlign: 'center',
    paddingHorizontal: 24,
  },
});
