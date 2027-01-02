import { useFocusEffect } from '@react-navigation/native';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useCallback, useEffect, useRef, useState } from 'react';
import {
  FlatList,
  Platform,
  Pressable,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import ActivityHeader from '../../components/activities/ActivityHeader';
import ActivitySearchField from '../../components/activities/ActivitySearchField';
import ActivitySelectCard from '../../components/activities/ActivitySelectCard';
import LoadingScreen from '../../components/common/LoadingScreen';
import AddExpensePromptModal from '../../components/expenses/AddExpensePromptModal';
import { isFarmerEngagementActivityId } from '../../constants/farmerEngagementActivities';
import { useAuth } from '../../contexts/AuthContext';
import { fonts } from '../../constants/theme';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import { getActivityItems } from '../../services/api/workspaceService';
import {
  clearPendingExpensePrompt,
  readPendingExpensePrompt,
  type PendingExpensePrompt,
} from '../../services/storage/pendingExpensePromptStorage';
import type { ActivityItem } from '../../types/workspace.types';

type Props = NativeStackScreenProps<AppStackParamList, 'ActivityItems'>;

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'Activities could not be loaded.';
}

export default function ActivityItemScreen({ navigation, route }: Props) {
  const { categoryId, categoryCode, categoryName, resetKey } = route.params;
  const { session, permissions } = useAuth();
  const username = session?.username ?? permissions?.username ?? '';
  const listRef = useRef<FlatList<ActivityItem>>(null);
  const [items, setItems] = useState<ActivityItem[] | null>(null);
  const [search, setSearch] = useState('');
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [expensePrompt, setExpensePrompt] = useState<PendingExpensePrompt | null>(null);
  const [promptBusy, setPromptBusy] = useState(false);
  const requestId = useRef(0);
  const navigating = useRef(false);

  useEffect(() => {
    const timer = setTimeout(() => setQuery(search.trim()), 300);
    return () => clearTimeout(timer);
  }, [search]);

  const load = useCallback(async () => {
    const id = requestId.current + 1;
    requestId.current = id;
    setLoading(true);
    setError(null);
    try {
      const rows = await getActivityItems(categoryId, query);
      if (requestId.current === id) {
        setItems(rows);
      }
    } catch (loadError) {
      if (requestId.current === id) {
        setError(messageFor(loadError));
      }
    } finally {
      if (requestId.current === id) {
        setLoading(false);
      }
    }
  }, [categoryId, query]);

  useEffect(() => {
    void load();
  }, [load]);

  useEffect(() => {
    if (resetKey === undefined) {
      return;
    }
    setSearch('');
    setQuery('');
    listRef.current?.scrollToOffset({ offset: 0, animated: false });
  }, [resetKey]);

  useFocusEffect(
    useCallback(() => {
      let active = true;
      if (username) {
        void readPendingExpensePrompt(username)
          .then((pending) => {
            if (active && pending) {
              setExpensePrompt(pending);
            }
          })
          .catch(() => {});
      }
      return () => {
        active = false;
      };
    }, [username, resetKey]),
  );

  const answerExpenseYes = useCallback(async () => {
    const pending = expensePrompt;
    if (!pending || promptBusy) {
      return;
    }
    setPromptBusy(true);
    try {
      await clearPendingExpensePrompt(pending.username);
    } catch {
      // The local decision still closes; storage is retried on the next submit.
    }
    setExpensePrompt(null);
    setPromptBusy(false);
    navigation.navigate('AddExpense', {
      activityId: pending.activityId,
      activityName: pending.activityName,
      activityCategory: pending.activityCategory,
    });
  }, [expensePrompt, navigation, promptBusy]);

  const answerExpenseNo = useCallback(async () => {
    const pending = expensePrompt;
    if (!pending || promptBusy) {
      return;
    }
    setPromptBusy(true);
    try {
      await clearPendingExpensePrompt(pending.username);
    } catch {
      // Keep the UI usable even if storage cleanup is temporarily unavailable.
    }
    setExpensePrompt(null);
    setPromptBusy(false);
  }, [expensePrompt, promptBusy]);

  const openItem = (item: ActivityItem) => {
    if (navigating.current) {
      return;
    }
    navigating.current = true;
    setTimeout(() => {
      navigating.current = false;
    }, 700);
    if (isFarmerEngagementActivityId(item.code)) {
      navigation.navigate('FarmerEngagementForm', {
        activityId: item.code,
        activityName: item.name,
        activityCategory: categoryName,
      });
      return;
    }
    navigation.navigate('ActivityForm', {
      categoryId,
      categoryCode,
      categoryName,
      itemId: item.id,
      itemCode: item.code,
      itemName: item.name,
    });
  };

  const renderEmpty = () => {
    if (error) {
      return (
        <View style={styles.center}>
          <Text style={styles.errorText}>{error}</Text>
          <Pressable
            onPress={() => {
              void load();
            }}
            accessibilityRole="button"
            accessibilityLabel="Retry activities"
            style={styles.retry}
          >
            <Text style={styles.retryText}>Retry</Text>
          </Pressable>
        </View>
      );
    }
    return (
      <View style={styles.center}>
        <Text style={styles.emptyText}>
          {search ? 'No activities found' : 'No activities available'}
        </Text>
      </View>
    );
  };

  return (
    <SafeAreaView
      style={[styles.safeArea, Platform.OS === 'web' ? styles.webStatusBar : null]}
      edges={['top', 'left', 'right']}
      testID="activity-item-screen"
    >
      <ActivityHeader
        title="Select activity"
        subtitle={categoryName}
        onBack={() => navigation.goBack()}
      />
      <View style={styles.body}>
        <View style={styles.searchWrap}>
          <ActivitySearchField value={search} onChangeText={setSearch} variant="filled" />
        </View>
        {loading && (items?.length ?? 0) === 0 ? (
          <LoadingScreen testID="activity-items-loading" />
        ) : (
          <FlatList
            ref={listRef}
            data={items ?? []}
            keyExtractor={(item) => item.id}
            renderItem={({ item }) => (
              <ActivitySelectCard
                label={item.name}
                variant="item"
                testID={`activity-item-${item.id}`}
                onPress={() => openItem(item)}
              />
            )}
            contentContainerStyle={styles.list}
            keyboardShouldPersistTaps="handled"
            showsVerticalScrollIndicator={false}
            ListEmptyComponent={renderEmpty}
          />
        )}
      </View>
      {Platform.OS === 'web' ? <View style={styles.webNavBar} /> : null}
      <AddExpensePromptModal
        visible={expensePrompt !== null}
        busy={promptBusy}
        onYes={() => { void answerExpenseYes(); }}
        onNo={() => { void answerExpenseNo(); }}
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#000000' },
  webStatusBar: { paddingTop: 42 },
  body: { flex: 1, backgroundColor: '#FDECEC' },
  searchWrap: { marginTop: 9 },
  list: {
    paddingTop: 25,
    paddingBottom: 20,
    flexGrow: 1,
  },
  center: {
    flex: 1,
    minHeight: 220,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 28,
    gap: 12,
  },
  errorText: {
    color: '#B3141A',
    fontFamily: fonts.regular,
    fontSize: 13,
    textAlign: 'center',
  },
  emptyText: {
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 14,
    textAlign: 'center',
  },
  retry: {
    paddingHorizontal: 18,
    paddingVertical: 9,
    borderRadius: 8,
    backgroundColor: '#FDECEC',
  },
  retryText: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 12.5 },
  webNavBar: { height: 48.5, backgroundColor: '#0F172A' },
});