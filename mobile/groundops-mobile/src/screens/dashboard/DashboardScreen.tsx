import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useEffect, useRef, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  Platform,
  Pressable,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import LoadingScreen from '../../components/common/LoadingScreen';
import AttendanceCard from '../../components/attendance/AttendanceCard';
import AttendanceConfirmationModal, {
  type AttendanceActionMode,
} from '../../components/attendance/AttendanceConfirmationModal';
import AddActivityButton from '../../components/dashboard/AddActivityButton';
import DashboardFeatureGrid from '../../components/dashboard/DashboardFeatureGrid';
import DashboardFooter from '../../components/dashboard/DashboardFooter';
import DashboardHeader from '../../components/dashboard/DashboardHeader';
import ProfileDrawer from '../../components/navigation/ProfileDrawer';
import {
  FARMER_ENGAGEMENT_CATEGORY_CODE,
  FARMER_ENGAGEMENT_CATEGORY_ID,
} from '../../constants/farmerEngagementActivities';
import { fonts } from '../../constants/theme';
import { useAttendanceDashboard } from '../../hooks/useAttendanceDashboard';
import { useAuth } from '../../hooks/useAuth';
import { grantedDashboardFeatures, isFeatureGranted } from '../../features/featureRegistry';
import { useSync } from '../../contexts/SyncContext';
import { useToast } from '../../contexts/ToastContext';
import { OFFLINE_SAVED_MESSAGE } from '../../services/offline/offlineMutations';
import { readPendingExpensePrompt } from '../../services/storage/pendingExpensePromptStorage';
import type { AppStackParamList } from '../../navigation/AppNavigator';

type Props = NativeStackScreenProps<AppStackParamList, 'Home'>;

function formatSyncedAt(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return iso;
  }
  const hours24 = date.getHours();
  const period = hours24 >= 12 ? 'PM' : 'AM';
  const hours12 = hours24 % 12 === 0 ? 12 : hours24 % 12;
  const minutes = String(date.getMinutes()).padStart(2, '0');
  return `${hours12}:${minutes} ${period}`;
}

function pluralChanges(count: number): string {
  return `${count} offline change${count === 1 ? '' : 's'}`;
}

export default function DashboardScreen({ navigation }: Props) {
  const { session, signOut, permissions } = useAuth();
  const { showSuccess, showError } = useToast();
  const {
    online,
    pendingCount,
    failedCount,
    syncing,
    lastSyncedAt,
    lastFailedError,
    syncRevision,
    syncNow,
  } = useSync();
  const {
    attendance,
    hasPermission,
    loading,
    error,
    refresh,
    checkIn,
    checkOut,
    errorMessage,
  } = useAttendanceDashboard();
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [modalMode, setModalMode] = useState<AttendanceActionMode | null>(null);
  const [modalError, setModalError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const restoredPendingFor = useRef<string | null>(null);
  const syncRevisionRef = useRef(syncRevision);

  useEffect(() => {
    if (syncRevisionRef.current === syncRevision) {
      return;
    }
    syncRevisionRef.current = syncRevision;
    // Offline attendance actions were uploaded: reload today's server state.
    void refresh();
  }, [refresh, syncRevision]);

  useEffect(() => {
    const username = session?.username;
    if (!username || !permissions) {
      return;
    }
    if (restoredPendingFor.current === username) {
      return;
    }
    restoredPendingFor.current = username;
    let active = true;
    void readPendingExpensePrompt(username)
      .then((pending) => {
        if (!active || !pending || !isFeatureGranted(permissions, 'FT0028')) {
          return;
        }
        navigation.navigate('ActivityItems', {
          categoryId: FARMER_ENGAGEMENT_CATEGORY_ID,
          categoryCode: FARMER_ENGAGEMENT_CATEGORY_CODE,
          categoryName: pending.activityCategory,
          resetKey: Date.now(),
        });
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, [navigation, permissions, session?.username]);

  const openModal = (mode: AttendanceActionMode) => {
    setModalError(null);
    setModalMode(mode);
  };

  const closeModal = () => {
    if (submitting) {
      return;
    }
    setModalMode(null);
    setModalError(null);
  };

  const confirmAction = async () => {
    if (!modalMode || submitting) {
      return;
    }
    setSubmitting(true);
    setModalError(null);
    try {
      const outcome =
        modalMode === 'start' ? await checkIn() : await checkOut();
      if (outcome === 'queued') {
        showSuccess(OFFLINE_SAVED_MESSAGE);
      } else if (modalMode === 'start') {
        showSuccess('Started work successfully!');
      } else {
        showSuccess('Ended work successfully!');
      }
      setModalMode(null);
    } catch (actionError) {
      const message = errorMessage(actionError);
      setModalError(message);
      setModalMode(null);
      showError(message, modalMode === 'start' ? 'Unable to start work' : 'Unable to end work');
    } finally {
      setSubmitting(false);
    }
  };

  const runManualSync = () => {
    void syncNow().catch(() => undefined);
  };

  const showCloudInfo = () => {
    const totalQueued = pendingCount + failedCount;
    if (!online) {
      Alert.alert(
        'You are offline',
        totalQueued > 0
          ? `${pluralChanges(totalQueued)} saved locally and will sync automatically when you are back online.`
          : 'Changes you save now are stored on this device and will sync automatically when you are back online.',
      );
      return;
    }
    if (syncing) {
      Alert.alert(
        'Syncing…',
        'Uploading your offline changes to the GroundOps server.',
      );
      return;
    }
    if (totalQueued > 0) {
      const lines: string[] = [];
      if (pendingCount > 0) {
        lines.push(`${pluralChanges(pendingCount)} waiting to sync.`);
      }
      if (failedCount > 0) {
        lines.push(`${pluralChanges(failedCount)} failed to sync.`);
        if (lastFailedError) {
          lines.push(`Last error: ${lastFailedError}`);
        }
      }
      lines.push('Tap "Sync now" to upload your saved changes.');
      Alert.alert(
        failedCount > 0
          ? 'Some changes failed to sync'
          : 'Changes waiting to sync',
        lines.join('\n\n'),
        [
          { text: 'Cancel', style: 'cancel' },
          { text: 'Sync now', onPress: runManualSync },
        ],
      );
      return;
    }
    const syncedTime = lastSyncedAt ? formatSyncedAt(lastSyncedAt) : null;
    Alert.alert(
      'All changes synced',
      syncedTime
        ? `Everything is up to date. Last synced at ${syncedTime}.`
        : 'Everything is up to date. There are no offline changes waiting to sync.',
    );
  };

  const showProfile = () => {
    if (!session) {
      return;
    }
    Alert.alert(
      'Profile',
      `${session.displayName}\n${session.role}\n${session.username}`,
      [
        { text: 'Close', style: 'cancel' },
        {
          text: 'Sign out',
          style: 'destructive',
          onPress: () => {
            void signOut();
          },
        },
      ],
    );
  };

  const renderAttendance = () => {
    if (loading) {
      return (
        <View style={styles.centerState} testID="attendance-loading">
          <ActivityIndicator size="small" color="#D71920" />
          <Text allowFontScaling={false} style={styles.stateText}>
            Loading attendance...
          </Text>
        </View>
      );
    }
    if (hasPermission === false) {
      return (
        <View style={styles.centerState} testID="attendance-not-enabled">
          <Text allowFontScaling={false} style={styles.stateText}>
            Attendance is not enabled for this account.
          </Text>
        </View>
      );
    }
    if (attendance) {
      return (
        <AttendanceCard
          attendance={attendance}
          onStart={() => openModal('start')}
          onEnd={() => openModal('end')}
        />
      );
    }
    return (
      <View style={styles.centerState}>
        <Text allowFontScaling={false} style={styles.stateText}>
          Attendance could not be loaded.
        </Text>
        <Pressable
          onPress={() => {
            void refresh();
          }}
          style={styles.retry}
          accessibilityRole="button"
          accessibilityLabel="Retry attendance"
        >
          <Text style={styles.retryText}>Retry</Text>
        </Pressable>
      </View>
    );
  };

  if (loading) {
    return <LoadingScreen testID="attendance-loading" />;
  }

  return (
    <SafeAreaView
      style={[styles.safeArea, Platform.OS === 'web' ? styles.webSafeArea : null]}
      edges={['top', 'left', 'right']}
      testID="dashboard-screen"
    >
      <View style={styles.screen}>
        <DashboardHeader
          onCloudPress={showCloudInfo}
          onProfilePress={() => setDrawerOpen(true)}
        />

        <View style={styles.body}>
          {error ? (
            <View style={styles.errorBanner} accessibilityRole="alert">
              <Text allowFontScaling={false} style={styles.errorText}>
                {error}
              </Text>
              <Pressable
                onPress={() => {
                  void refresh();
                }}
                accessibilityRole="button"
                accessibilityLabel="Retry attendance"
              >
                <Text style={styles.errorRetry}>Retry</Text>
              </Pressable>
            </View>
          ) : null}

          {renderAttendance()}
          {isFeatureGranted(permissions, 'FT0028') ? (
            <AddActivityButton onPress={() => navigation.navigate('AddActivity')} />
          ) : null}
          <View style={styles.spacer} />
          <DashboardFeatureGrid
            features={grantedDashboardFeatures(permissions)}
            onPress={(feature) => navigation.navigate(feature.route)}
          />
        </View>

        <DashboardFooter
          username={session?.username ?? ''}
          onHistoryPress={() => navigation.navigate('AttendanceHistory')}
        />
      </View>

      <ProfileDrawer
        visible={drawerOpen}
        onClose={() => setDrawerOpen(false)}
        onNavigate={(route) => {
          // ProfileDrawer only emits param-less routes, but its prop type also
          // includes parameterized routes that typed navigate() rejects as a union.
          navigation.navigate(route as never);
        }}
      />

      <AttendanceConfirmationModal
        visible={modalMode !== null}
        mode={modalMode ?? 'start'}
        submitting={submitting}
        error={modalError}
        onCancel={closeModal}
        onConfirm={() => {
          void confirmAction();
        }}
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: {
    flex: 1,
    backgroundColor: '#FFFFFF',
  },
  screen: {
    flex: 1,
    backgroundColor: '#F3F5F8',
  },
  webSafeArea: {
    paddingTop: 42,
  },
  body: {
    flex: 1,
    minHeight: 0,
  },
  spacer: {
    flex: 1,
    minHeight: 18,
  },
  centerState: {
    minHeight: 140,
    marginHorizontal: 14,
    marginTop: 14,
    paddingHorizontal: 20,
    alignItems: 'center',
    justifyContent: 'center',
    gap: 10,
    borderRadius: 16,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  stateText: {
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 13,
    textAlign: 'center',
  },
  errorBanner: {
    marginHorizontal: 14,
    marginTop: 12,
    paddingHorizontal: 12,
    paddingVertical: 9,
    borderRadius: 8,
    backgroundColor: '#FDECEC',
    borderWidth: 1,
    borderColor: '#F3B4B7',
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
  },
  errorText: {
    flex: 1,
    color: '#B3141A',
    fontFamily: fonts.regular,
    fontSize: 11.5,
    lineHeight: 16,
  },
  errorRetry: {
    color: '#B3141A',
    fontFamily: fonts.bold,
    fontSize: 11.5,
  },
  retry: {
    paddingHorizontal: 14,
    paddingVertical: 7,
    borderRadius: 6,
    backgroundColor: '#EEF2F6',
  },
  retryText: {
    color: '#1E293B',
    fontFamily: fonts.bold,
    fontSize: 12,
  },
});
