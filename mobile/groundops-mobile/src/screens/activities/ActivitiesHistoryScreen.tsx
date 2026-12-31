import Ionicons from '@expo/vector-icons/Ionicons';
import { useFocusEffect } from '@react-navigation/native';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useCallback, useEffect, useRef, useState, type ComponentProps } from 'react';
import {
  ActivityIndicator,
  FlatList,
  Modal,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import WorkspaceHeader from '../../components/common/WorkspaceHeader';
import BillPhotoViewer from '../../components/expenses/BillPhotoViewer';
import ProofImage from '../../components/expenses/ProofImage';
import { formatDisplayDate } from '../../components/expenses/expenseFormat';
import { fonts } from '../../constants/theme';
import { useAuth } from '../../hooks/useAuth';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import {
  getActivitiesHistory,
  getFarmerMeetingDetail,
} from '../../services/api/activityHistoryService';
import type { ActivityHistoryRow } from '../../types/activities.types';

type Props = NativeStackScreenProps<AppStackParamList, 'ActivitiesHistory'>;
type LoadMode = 'focus' | 'refresh';
type IoniconName = ComponentProps<typeof Ionicons>['name'];

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'Activities could not be loaded.';
}

function text(value: string | null | undefined): string {
  return (value ?? '').trim();
}

function formatCount(value: number | null | undefined): string {
  if (typeof value !== 'number' || !Number.isFinite(value) || value <= 0) {
    return '';
  }
  return String(Math.round(value));
}

function titleCase(value: string): string {
  return value
    .replace(/[_-]+/g, ' ')
    .trim()
    .split(/\s+/)
    .filter(Boolean)
    .map((word) => word.charAt(0).toUpperCase() + word.slice(1).toLowerCase())
    .join(' ');
}

function activityStatus(
  status: string | null | undefined,
): { label: string; completed: boolean } | null {
  const raw = text(status);
  if (!raw) {
    return null;
  }
  const lower = raw.toLowerCase();
  const completed = lower.includes('complet') || lower === 'done';
  return { label: titleCase(raw), completed };
}

function Badge({
  icon,
  label,
  color,
  backgroundColor,
}: {
  icon: IoniconName;
  label: string;
  color: string;
  backgroundColor: string;
}) {
  return (
    <View style={[styles.badge, { backgroundColor }]}>
      <Ionicons name={icon} size={11} color={color} />
      <Text allowFontScaling={false} style={[styles.badgeText, { color }]}>
        {label}
      </Text>
    </View>
  );
}

function ActivityCard({ row, onPress }: { row: ActivityHistoryRow; onPress: () => void }) {
  const activityName = text(row.activityName) || 'Activity';
  const categoryName = text(row.categoryName);
  const farmerName = text(row.farmerName);
  const farmerMobile = text(row.farmerMobile);
  const crop = text(row.crop);
  const brand = text(row.brand);
  const village = text(row.village);
  const remarks = text(row.remarks);
  const date = formatDisplayDate(row.activityDate);
  const status = activityStatus(row.status);
  const cropBrand = [crop, brand].filter(Boolean).join(' · ');

  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel={`Open details for ${activityName}`}
      testID={`activity-history-card-${row.id}`}
      style={({ pressed }) => [styles.card, pressed ? styles.cardPressed : null]}
    >
      <View style={styles.cardTop}>
        <View style={styles.cardTitleWrap}>
          {categoryName ? (
            <Text allowFontScaling={false} style={styles.categoryLabel} numberOfLines={1}>
              {categoryName}
            </Text>
          ) : null}
          <Text allowFontScaling={false} style={styles.activityName} numberOfLines={2}>
            {activityName}
          </Text>
        </View>
        {status ? (
          <View
            style={[
              styles.statusPill,
              status.completed ? styles.statusPillDone : styles.statusPillOther,
            ]}
          >
            <Text
              allowFontScaling={false}
              style={[
                styles.statusText,
                status.completed ? styles.statusTextDone : styles.statusTextOther,
              ]}
            >
              {status.label}
            </Text>
          </View>
        ) : null}
      </View>

      {date ? (
        <View style={styles.metaLine}>
          <View style={styles.metaItem}>
            <Ionicons name="calendar-outline" size={13} color="#94A3B8" />
            <Text allowFontScaling={false} style={styles.metaText}>
              {date}
            </Text>
          </View>
        </View>
      ) : null}

      {farmerName || farmerMobile ? (
        <View style={styles.metaLine}>
          {farmerName ? (
            <View style={styles.metaItem}>
              <Ionicons name="person-outline" size={13} color="#94A3B8" />
              <Text allowFontScaling={false} style={styles.metaText} numberOfLines={1}>
                {farmerName}
              </Text>
            </View>
          ) : null}
          {farmerMobile ? (
            <View style={styles.metaItem}>
              <Ionicons name="call-outline" size={13} color="#94A3B8" />
              <Text allowFontScaling={false} style={styles.metaText}>
                {farmerMobile}
              </Text>
            </View>
          ) : null}
        </View>
      ) : null}

      {cropBrand ? (
        <View style={styles.metaLine}>
          <View style={styles.metaItem}>
            <Ionicons name="leaf-outline" size={13} color="#94A3B8" />
            <Text allowFontScaling={false} style={styles.metaText} numberOfLines={1}>
              {cropBrand}
            </Text>
          </View>
        </View>
      ) : null}

      {village ? (
        <View style={styles.metaLine}>
          <View style={styles.metaItem}>
            <Ionicons name="location-outline" size={13} color="#94A3B8" />
            <Text allowFontScaling={false} style={styles.metaText} numberOfLines={1}>
              {village}
            </Text>
          </View>
        </View>
      ) : null}

      {remarks ? (
        <Text allowFontScaling={false} style={styles.remarksPreview} numberOfLines={2}>
          {remarks}
        </Text>
      ) : null}

      <View style={styles.cardFooter}>
        <View style={styles.badgeRow}>
          {row.hasPhotos ? (
            <Badge
              icon="camera-outline"
              label="Photos"
              color="#B3141A"
              backgroundColor="#FDECEC"
            />
          ) : null}
          {row.expenseLinked ? (
            <Badge
              icon="wallet-outline"
              label="Expense linked"
              color="#15803D"
              backgroundColor="#DCFCE7"
            />
          ) : null}
        </View>
        <Ionicons name="chevron-forward" size={16} color="#94A3B8" />
      </View>
    </Pressable>
  );
}

function DetailRow({
  icon,
  label,
  value,
  last,
}: {
  icon: IoniconName;
  label: string;
  value: string;
  last?: boolean;
}) {
  return (
    <View style={[styles.detailRow, last ? styles.detailRowLast : null]}>
      <View style={styles.detailLabelWrap}>
        <Ionicons name={icon} size={14} color="#94A3B8" />
        <Text allowFontScaling={false} style={styles.detailLabel}>
          {label}
        </Text>
      </View>
      <Text allowFontScaling={false} style={styles.detailValue}>
        {value}
      </Text>
    </View>
  );
}

function ActivityDetailCard({
  data,
  onClose,
}: {
  data: ActivityHistoryRow;
  onClose: () => void;
}) {
  const { session } = useAuth();
  const token = session?.accessToken ?? null;
  const [photoUrls, setPhotoUrls] = useState<string[]>([]);
  const [photosLoading, setPhotosLoading] = useState(false);
  const [photosFailed, setPhotosFailed] = useState(false);
  const [photoViewer, setPhotoViewer] = useState<{ proofs: string[]; index: number } | null>(null);

  useEffect(() => {
    let active = true;
    setPhotoViewer(null);
    setPhotosFailed(false);
    if (!data.hasPhotos) {
      setPhotoUrls([]);
      setPhotosLoading(false);
      return () => {
        active = false;
      };
    }
    setPhotosLoading(true);
    setPhotoUrls([]);
    getFarmerMeetingDetail(data.id)
      .then((detail) => {
        if (!active) {
          return;
        }
        const urls = (detail.photos ?? [])
          .map((photo) => (photo.url ?? '').trim())
          .filter((url) => url.length > 0);
        setPhotoUrls(urls);
      })
      .catch(() => {
        if (active) {
          setPhotosFailed(true);
          setPhotoUrls([]);
        }
      })
      .finally(() => {
        if (active) {
          setPhotosLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [data.hasPhotos, data.id]);

  const activityName = text(data.activityName) || 'Activity';
  const category = text(data.categoryName);
  const status = activityStatus(data.status);
  const date = formatDisplayDate(data.activityDate) || '—';
  const created = formatDisplayDate(data.createdAt) || '—';
  const remarks = text(data.remarks);
  const farmersCount = formatCount(data.farmersCount);

  return (
    <View style={styles.modalCard} testID="activity-detail-modal" accessibilityViewIsModal>
      <View style={styles.modalHeader}>
        <View style={styles.modalTitleWrap}>
          {category ? (
            <Text allowFontScaling={false} style={styles.modalCategory} numberOfLines={1}>
              {category}
            </Text>
          ) : null}
          <Text allowFontScaling={false} style={styles.modalTitle}>
            {activityName}
          </Text>
        </View>
        <Pressable
          onPress={onClose}
          accessibilityRole="button"
          accessibilityLabel="Close activity details"
          testID="activity-detail-close-icon"
          hitSlop={8}
          style={({ pressed }) => [styles.modalCloseIcon, pressed ? styles.modalCloseIconPressed : null]}
        >
          <Ionicons name="close" size={20} color="#1E293B" />
        </Pressable>
      </View>

      <ScrollView
        style={styles.modalScroll}
        contentContainerStyle={styles.modalBody}
        showsVerticalScrollIndicator={false}
      >
        <View style={styles.modalStatusRow}>
          {status ? (
            <View
              style={[
                styles.statusPill,
                status.completed ? styles.statusPillDone : styles.statusPillOther,
              ]}
            >
              <Text
                allowFontScaling={false}
                style={[
                  styles.statusText,
                  status.completed ? styles.statusTextDone : styles.statusTextOther,
                ]}
              >
                {status.label}
              </Text>
            </View>
          ) : null}
          {data.hasPhotos ? (
            <Badge
              icon="camera-outline"
              label="Photos"
              color="#B3141A"
              backgroundColor="#FDECEC"
            />
          ) : null}
          {data.expenseLinked ? (
            <Badge
              icon="wallet-outline"
              label="Expense linked"
              color="#15803D"
              backgroundColor="#DCFCE7"
            />
          ) : null}
        </View>

        <Text allowFontScaling={false} style={styles.modalSectionTitle}>
          Activity Details
        </Text>
        <View style={styles.detailGroup}>
          <DetailRow icon="calendar-outline" label="Activity date" value={date} />
          <DetailRow icon="pricetag-outline" label="Category" value={category || '—'} />
          <DetailRow icon="person-outline" label="Farmer" value={text(data.farmerName) || '—'} />
          <DetailRow icon="call-outline" label="Mobile" value={text(data.farmerMobile) || '—'} />
          <DetailRow icon="leaf-outline" label="Crop" value={text(data.crop) || '—'} />
          <DetailRow icon="ribbon-outline" label="Brand" value={text(data.brand) || '—'} />
          <DetailRow icon="location-outline" label="Village" value={text(data.village) || '—'} />
          <DetailRow icon="people-outline" label="Farmers" value={farmersCount || '—'} />
          <DetailRow icon="finger-print-outline" label="Local ID" value={text(data.localId) || '—'} />
          <DetailRow icon="time-outline" label="Created on" value={created} last />
        </View>

        <Text allowFontScaling={false} style={styles.modalSectionTitle}>
          Remarks
        </Text>
        <View style={styles.modalRemarksCard}>
          <Text allowFontScaling={false} style={remarks ? styles.modalRemarksText : styles.modalRemarksEmpty}>
            {remarks || 'No remarks recorded'}
          </Text>
        </View>

        {data.hasPhotos ? (
          <>
            <Text allowFontScaling={false} style={styles.modalSectionTitle}>
              Photos
            </Text>
            {photosLoading ? (
              <View style={styles.photosState}>
                <ActivityIndicator size="small" color="#D71920" />
                <Text allowFontScaling={false} style={styles.photosStateText}>
                  Loading photos...
                </Text>
              </View>
            ) : photoUrls.length > 0 ? (
              <ScrollView
                horizontal
                showsHorizontalScrollIndicator={false}
                contentContainerStyle={styles.photosRow}
              >
                {photoUrls.map((url, index) => (
                  <Pressable
                    key={`${url}-${index}`}
                    onPress={() => setPhotoViewer({ proofs: photoUrls, index })}
                    accessibilityRole="button"
                    accessibilityLabel={`View activity photo ${index + 1}`}
                    testID={`activity-photo-${index + 1}`}
                    style={({ pressed }) => [styles.photoThumb, pressed ? styles.photoThumbPressed : null]}
                  >
                    <ProofImage
                      path={url}
                      token={token}
                      style={styles.photoThumbImage}
                      resizeMode="cover"
                      accessibilityLabel={`Activity photo ${index + 1}`}
                    />
                    <View style={styles.photoZoomBadge} pointerEvents="none">
                      <Ionicons name="expand-outline" size={12} color="#FFFFFF" />
                    </View>
                  </Pressable>
                ))}
              </ScrollView>
            ) : (
              <View style={styles.photosState}>
                <Ionicons name="image-outline" size={18} color="#94A3B8" />
                <Text allowFontScaling={false} style={styles.photosStateText}>
                  {photosFailed ? 'Photos could not be loaded.' : 'No photos attached to this activity.'}
                </Text>
              </View>
            )}
          </>
        ) : null}
      </ScrollView>

      <BillPhotoViewer
        visible={photoViewer !== null}
        proofs={photoViewer?.proofs ?? []}
        initialIndex={photoViewer?.index ?? 0}
        token={token}
        label="Activity photo"
        onClose={() => setPhotoViewer(null)}
      />

      <Pressable
        onPress={onClose}
        accessibilityRole="button"
        accessibilityLabel="Close activity details"
        testID="activity-detail-close-button"
        style={({ pressed }) => [styles.modalCloseButton, pressed ? styles.modalCloseButtonPressed : null]}
      >
        <Text allowFontScaling={false} style={styles.modalCloseButtonText}>
          Close
        </Text>
      </Pressable>
    </View>
  );
}

function ActivityDetailModal({
  row,
  onClose,
}: {
  row: ActivityHistoryRow | null;
  onClose: () => void;
}) {
  const [shown, setShown] = useState<ActivityHistoryRow | null>(row);

  useEffect(() => {
    if (row) {
      setShown(row);
    }
  }, [row]);

  const data = row ?? shown;

  return (
    <Modal
      visible={row !== null}
      transparent
      animationType="fade"
      statusBarTranslucent
      onRequestClose={onClose}
    >
      <View style={styles.modalOverlay}>
        <Pressable
          style={StyleSheet.absoluteFill}
          onPress={onClose}
          accessibilityRole="button"
          accessibilityLabel="Dismiss activity details"
        />
        {data ? <ActivityDetailCard data={data} onClose={onClose} /> : null}
      </View>
    </Modal>
  );
}

export default function ActivitiesHistoryScreen({ navigation }: Props) {
  const [search, setSearch] = useState('');
  const [query, setQuery] = useState('');
  const [data, setData] = useState<{ query: string; rows: ActivityHistoryRow[] } | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [selected, setSelected] = useState<ActivityHistoryRow | null>(null);
  const requestId = useRef(0);

  useEffect(() => {
    const timer = setTimeout(() => setQuery(search.trim()), 300);
    return () => clearTimeout(timer);
  }, [search]);

  const load = useCallback(
    async (mode: LoadMode = 'focus') => {
      const id = requestId.current + 1;
      requestId.current = id;
      if (mode === 'refresh') {
        setRefreshing(true);
      } else {
        setLoading(true);
      }
      setError(null);
      try {
        const rows = await getActivitiesHistory(query);
        if (requestId.current === id) {
          setData({ query, rows });
        }
      } catch (loadError) {
        if (requestId.current === id) {
          setError(messageFor(loadError));
        }
      } finally {
        if (requestId.current === id) {
          setLoading(false);
          setRefreshing(false);
        }
      }
    },
    [query],
  );

  useFocusEffect(
    useCallback(() => {
      void load('focus');
    }, [load]),
  );

  const rows = data?.query === query ? data.rows : null;
  const initialLoading = loading && rows === null;
  const hasQuery = query.length > 0;

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <WorkspaceHeader title="My Activities" onBack={() => navigation.goBack()} />

      <View style={styles.searchWrap}>
        <View style={styles.searchBox}>
          <Ionicons name="search-outline" size={18} color="#64748B" />
          <TextInput
            value={search}
            onChangeText={setSearch}
            placeholder="Search activity, farmer, crop or brand"
            placeholderTextColor="#94A3B8"
            allowFontScaling={false}
            style={styles.searchInput}
            returnKeyType="search"
            autoCapitalize="none"
            autoCorrect={false}
            accessibilityLabel="Search activities"
            testID="activities-search-input"
          />
          {search.length > 0 ? (
            <Pressable
              onPress={() => setSearch('')}
              accessibilityRole="button"
              accessibilityLabel="Clear search"
              testID="activities-search-clear"
              hitSlop={8}
              style={styles.clearButton}
            >
              <Ionicons name="close-circle" size={18} color="#94A3B8" />
            </Pressable>
          ) : null}
        </View>
      </View>

      {initialLoading ? (
        <View style={styles.center} testID="activities-loading">
          <ActivityIndicator size="small" color="#D71920" />
        </View>
      ) : error ? (
        <View style={styles.center}>
          <View style={styles.errorIcon}>
            <Ionicons name="alert-circle-outline" size={28} color="#B3141A" />
          </View>
          <Text allowFontScaling={false} style={styles.error}>
            {error}
          </Text>
          <Pressable
            onPress={() => {
              void load('focus');
            }}
            accessibilityRole="button"
            accessibilityLabel="Retry loading activities"
            testID="retry-activities"
            style={styles.retry}
          >
            <Text allowFontScaling={false} style={styles.retryText}>
              Retry
            </Text>
          </Pressable>
        </View>
      ) : (
        <FlatList
          data={rows ?? []}
          keyExtractor={(item) => item.id}
          renderItem={({ item }) => (
            <ActivityCard row={item} onPress={() => setSelected(item)} />
          )}
          contentContainerStyle={styles.list}
          showsVerticalScrollIndicator={false}
          keyboardShouldPersistTaps="handled"
          keyboardDismissMode="on-drag"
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
          ListEmptyComponent={
            <View style={styles.empty}>
              <Ionicons name="albums-outline" size={30} color="#CBD5E1" />
              <Text allowFontScaling={false} style={styles.emptyTitle}>
                {hasQuery ? 'No activities found' : 'No activities yet'}
              </Text>
              <Text allowFontScaling={false} style={styles.emptyText}>
                {hasQuery
                  ? 'Try a different search term or clear the search to see all activities.'
                  : 'Activities you record in the field will appear here.'}
              </Text>
            </View>
          }
        />
      )}

      <ActivityDetailModal row={selected} onClose={() => setSelected(null)} />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F3F5F8' },
  searchWrap: { paddingHorizontal: 14, paddingTop: 12, paddingBottom: 10 },
  searchBox: {
    minHeight: 44,
    paddingHorizontal: 12,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    borderRadius: 11,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  searchInput: {
    flex: 1,
    paddingVertical: 8,
    color: '#0F172A',
    fontFamily: fonts.regular,
    fontSize: 13,
  },
  clearButton: { padding: 2 },
  list: { paddingHorizontal: 14, paddingBottom: 30, gap: 10, flexGrow: 1 },
  card: {
    padding: 13,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  cardPressed: { backgroundColor: '#FDECEC', borderColor: '#FDECEC' },
  cardTop: { flexDirection: 'row', alignItems: 'flex-start', gap: 10 },
  cardTitleWrap: { flex: 1 },
  categoryLabel: {
    color: '#B3141A',
    fontFamily: fonts.bold,
    fontSize: 10,
    letterSpacing: 0.4,
    textTransform: 'uppercase',
  },
  activityName: { marginTop: 2, color: '#0F172A', fontFamily: fonts.bold, fontSize: 14, lineHeight: 19 },
  statusPill: {
    paddingHorizontal: 9,
    paddingVertical: 3.5,
    borderRadius: 999,
    borderWidth: 1,
  },
  statusPillDone: { backgroundColor: '#DCFCE7', borderColor: '#DCFCE7' },
  statusPillOther: { backgroundColor: '#EEF2F6', borderColor: '#CBD5E1' },
  statusText: { fontFamily: fonts.bold, fontSize: 10.5 },
  statusTextDone: { color: '#15803D' },
  statusTextOther: { color: '#475569' },
  metaLine: {
    marginTop: 6,
    flexDirection: 'row',
    alignItems: 'center',
    flexWrap: 'wrap',
    columnGap: 14,
    rowGap: 4,
  },
  metaItem: { flexDirection: 'row', alignItems: 'center', gap: 5, flexShrink: 1 },
  metaText: { color: '#64748B', fontFamily: fonts.regular, fontSize: 11.5, flexShrink: 1 },
  remarksPreview: {
    marginTop: 8,
    color: '#475569',
    fontFamily: fonts.regular,
    fontSize: 12,
    lineHeight: 17,
  },
  cardFooter: {
    marginTop: 10,
    paddingTop: 9,
    borderTopWidth: 1,
    borderTopColor: '#EEF2F6',
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 8,
  },
  badgeRow: { flexDirection: 'row', alignItems: 'center', flexWrap: 'wrap', gap: 6, flex: 1 },
  badge: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    paddingHorizontal: 7,
    paddingVertical: 3,
    borderRadius: 999,
  },
  badgeText: { fontFamily: fonts.bold, fontSize: 9.5, letterSpacing: 0.15 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 10, padding: 24 },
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
    backgroundColor: '#EEF2F6',
  },
  retryText: { color: '#1E293B', fontFamily: fonts.bold, fontSize: 12.5 },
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
  modalOverlay: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 20,
    backgroundColor: 'rgba(12,10,18,0.55)',
  },
  modalCard: {
    width: '100%',
    maxWidth: 390,
    maxHeight: '84%',
    zIndex: 1,
    paddingHorizontal: 18,
    paddingTop: 18,
    paddingBottom: 16,
    borderRadius: 16,
    backgroundColor: '#FFFFFF',
    shadowColor: '#000000',
    shadowOffset: { width: 0, height: 12 },
    shadowOpacity: 0.24,
    shadowRadius: 24,
    elevation: 12,
  },
  modalHeader: { flexDirection: 'row', alignItems: 'flex-start', gap: 10 },
  modalTitleWrap: { flex: 1 },
  modalCategory: {
    color: '#B3141A',
    fontFamily: fonts.bold,
    fontSize: 10,
    letterSpacing: 0.5,
    textTransform: 'uppercase',
  },
  modalTitle: { marginTop: 3, color: '#0F172A', fontFamily: fonts.bold, fontSize: 18, lineHeight: 23 },
  modalCloseIcon: {
    width: 32,
    height: 32,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 16,
    backgroundColor: '#EEF2F6',
  },
  modalCloseIconPressed: { backgroundColor: '#E2E8F0' },
  modalScroll: { marginTop: 12, flexShrink: 1 },
  modalBody: { paddingBottom: 4 },
  modalStatusRow: { flexDirection: 'row', alignItems: 'center', flexWrap: 'wrap', gap: 6 },
  modalSectionTitle: {
    marginTop: 14,
    marginBottom: 6,
    color: '#B3141A',
    fontFamily: fonts.bold,
    fontSize: 13,
  },
  detailGroup: {
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#F3F5F8',
    paddingHorizontal: 12,
  },
  detailRow: {
    paddingVertical: 8,
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: 10,
    borderBottomWidth: StyleSheet.hairlineWidth,
    borderBottomColor: '#E2E8F0',
  },
  detailRowLast: { borderBottomWidth: 0 },
  detailLabelWrap: { width: 106, flexDirection: 'row', alignItems: 'center', gap: 6 },
  detailLabel: { color: '#64748B', fontFamily: fonts.regular, fontSize: 11.5 },
  detailValue: { flex: 1, color: '#0F172A', fontFamily: fonts.bold, fontSize: 12.5, lineHeight: 17 },
  modalRemarksCard: {
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#F3F5F8',
    paddingHorizontal: 12,
    paddingVertical: 10,
  },
  modalRemarksText: { color: '#1E293B', fontFamily: fonts.regular, fontSize: 12.5, lineHeight: 18 },
  modalRemarksEmpty: { color: '#94A3B8', fontFamily: fonts.regular, fontSize: 12.5 },
  modalCloseButton: {
    minHeight: 44,
    marginTop: 14,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 11,
    backgroundColor: '#D71920',
  },
  modalCloseButtonPressed: { opacity: 0.88 },
  modalCloseButtonText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 14 },
  photosState: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    paddingVertical: 10,
    paddingHorizontal: 12,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#F3F5F8',
  },
  photosStateText: { color: '#64748B', fontFamily: fonts.regular, fontSize: 12 },
  photosRow: { gap: 10, paddingVertical: 2, paddingRight: 4 },
  photoThumb: {
    width: 84,
    height: 84,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#EEF2F6',
    overflow: 'hidden',
  },
  photoThumbPressed: { opacity: 0.82 },
  photoThumbImage: { width: '100%', height: '100%' },
  photoZoomBadge: {
    position: 'absolute',
    right: 5,
    bottom: 5,
    width: 22,
    height: 22,
    borderRadius: 11,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: 'rgba(15,23,42,0.72)',
  },
});
