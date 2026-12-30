import Ionicons from '@expo/vector-icons/Ionicons';
import {
  ActivityIndicator,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { fonts } from '../../constants/theme';
import type { LocalBillPhoto } from '../../types/expense.types';
import { formatPlainAmount } from './expenseFormat';
import type { BillPhotoSource } from './expensePhotoPicker';
import ProofImage from './ProofImage';

interface ExpenseBillsPickerProps {
  existingProofs: string[];
  newPhotos: LocalBillPhoto[];
  maxPhotos: number;
  billRequiredFrom: number;
  claimTotal: number;
  token: string | null;
  pickingSource: BillPhotoSource | null;
  disabled?: boolean;
  onPick: (source: BillPhotoSource) => void;
  onRemoveExisting: (proof: string) => void;
  onRemoveNew: (index: number) => void;
  onPreview: (index: number) => void;
}

type BillThumb =
  | { kind: 'existing'; proof: string }
  | { kind: 'new'; photo: LocalBillPhoto; photoIndex: number };

export default function ExpenseBillsPicker({
  existingProofs,
  newPhotos,
  maxPhotos,
  billRequiredFrom,
  claimTotal,
  token,
  pickingSource,
  disabled = false,
  onPick,
  onRemoveExisting,
  onRemoveNew,
  onPreview,
}: ExpenseBillsPickerProps) {
  const thumbs: BillThumb[] = [
    ...existingProofs.map((proof): BillThumb => ({ kind: 'existing', proof })),
    ...newPhotos.map((photo, photoIndex): BillThumb => ({
      kind: 'new',
      photo,
      photoIndex,
    })),
  ];
  const count = thumbs.length;
  const limit = Math.max(0, maxPhotos);
  const atLimit = count >= limit;
  const buttonsDisabled = disabled || atLimit || pickingSource !== null;
  const billMissing = count === 0 && claimTotal > 0 && claimTotal >= billRequiredFrom;
  const helperText = `Up to ${limit} ${limit === 1 ? 'photo' : 'photos'} · required for claims of ₹${formatPlainAmount(billRequiredFrom)} or more`;

  return (
    <View style={styles.card}>
      <View style={styles.header}>
        <Text allowFontScaling={false} style={styles.title}>
          Bills / Receipts
        </Text>
        <View style={[styles.countBadge, billMissing ? styles.countBadgeWarning : null]}>
          <Text
            allowFontScaling={false}
            style={[styles.countBadgeText, billMissing ? styles.countBadgeTextWarning : null]}
          >
            {count}/{limit}
          </Text>
        </View>
      </View>
      <Text allowFontScaling={false} style={styles.helper}>
        {helperText}
      </Text>

      {billMissing ? (
        <View style={styles.requiredRow}>
          <Ionicons name="alert-circle-outline" size={15} color="#B45309" />
          <Text allowFontScaling={false} style={styles.requiredText}>
            Required for this claim — attach at least one bill photo.
          </Text>
        </View>
      ) : null}

      {count > 0 ? (
        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          contentContainerStyle={styles.thumbsRow}
        >
          {thumbs.map((thumb, thumbIndex) => {
            const path = thumb.kind === 'existing' ? thumb.proof : thumb.photo.uri;
            const thumbKey =
              thumb.kind === 'existing'
                ? `existing-${thumb.proof}`
                : `new-${thumb.photoIndex}-${thumb.photo.uri}`;
            return (
              <View key={thumbKey} style={styles.thumbWrap}>
                <Pressable
                  onPress={() => onPreview(thumbIndex)}
                  accessibilityRole="button"
                  accessibilityLabel={`View bill photo ${thumbIndex + 1}`}
                  testID={`bill-photo-thumb-${thumbIndex + 1}`}
                  style={({ pressed }) => [
                    styles.thumbPressable,
                    pressed ? styles.thumbPressed : null,
                  ]}
                >
                  <ProofImage
                    path={path}
                    token={token}
                    style={styles.thumbImage}
                    resizeMode="cover"
                    accessibilityLabel={`Bill photo ${thumbIndex + 1}`}
                  />
                </Pressable>
                <Pressable
                  onPress={() => {
                    if (disabled || pickingSource !== null) {
                      return;
                    }
                    if (thumb.kind === 'existing') {
                      onRemoveExisting(thumb.proof);
                    } else {
                      onRemoveNew(thumb.photoIndex);
                    }
                  }}
                  hitSlop={8}
                  accessibilityRole="button"
                  accessibilityLabel={`Remove bill photo ${thumbIndex + 1}`}
                  testID={`remove-bill-photo-${thumbIndex + 1}`}
                  style={({ pressed }) => [
                    styles.removeThumb,
                    pressed ? styles.removeThumbPressed : null,
                  ]}
                >
                  <Ionicons name="close" size={14} color="#FFFFFF" />
                </Pressable>
              </View>
            );
          })}
        </ScrollView>
      ) : null}

      <View style={styles.pickRow}>
        <Pressable
          onPress={() => onPick('camera')}
          disabled={buttonsDisabled}
          accessibilityRole="button"
          accessibilityLabel="Take bill photo"
          testID="take-bill-photo-button"
          style={({ pressed }) => [
            styles.pickButton,
            pressed && !buttonsDisabled ? styles.pickButtonPressed : null,
            buttonsDisabled ? styles.pickButtonDisabled : null,
          ]}
        >
          {pickingSource === 'camera' ? (
            <ActivityIndicator size="small" color="#D71920" />
          ) : (
            <Ionicons name="camera-outline" size={17} color="#B3141A" />
          )}
          <Text allowFontScaling={false} style={styles.pickButtonText}>
            Take photo
          </Text>
        </Pressable>
        <Pressable
          onPress={() => onPick('gallery')}
          disabled={buttonsDisabled}
          accessibilityRole="button"
          accessibilityLabel="Choose bill photo from gallery"
          testID="choose-bill-photo-button"
          style={({ pressed }) => [
            styles.pickButton,
            pressed && !buttonsDisabled ? styles.pickButtonPressed : null,
            buttonsDisabled ? styles.pickButtonDisabled : null,
          ]}
        >
          {pickingSource === 'gallery' ? (
            <ActivityIndicator size="small" color="#D71920" />
          ) : (
            <Ionicons name="image-outline" size={17} color="#B3141A" />
          )}
          <Text allowFontScaling={false} style={styles.pickButtonText}>
            Choose from gallery
          </Text>
        </Pressable>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  card: {
    padding: 14,
    gap: 9,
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
  header: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  title: { flex: 1, color: '#0F172A', fontFamily: fonts.bold, fontSize: 13.5 },
  countBadge: {
    paddingHorizontal: 9,
    paddingVertical: 3,
    borderRadius: 999,
    backgroundColor: '#FDECEC',
  },
  countBadgeWarning: { backgroundColor: '#FEF3C7' },
  countBadgeText: { color: '#B3141A', fontFamily: fonts.bold, fontSize: 10.5 },
  countBadgeTextWarning: { color: '#B45309' },
  helper: { color: '#64748B', fontFamily: fonts.regular, fontSize: 11.5, lineHeight: 16 },
  requiredRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    paddingHorizontal: 10,
    paddingVertical: 8,
    borderRadius: 9,
    borderWidth: 1,
    borderColor: '#FDE68A',
    backgroundColor: '#FEF3C7',
  },
  requiredText: {
    flex: 1,
    color: '#B45309',
    fontFamily: fonts.bold,
    fontSize: 11.5,
    lineHeight: 15.5,
  },
  thumbsRow: { gap: 10, paddingVertical: 2, paddingRight: 4 },
  thumbWrap: {
    width: 92,
    height: 92,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#EEF2F6',
    overflow: 'hidden',
  },
  thumbPressable: { width: '100%', height: '100%' },
  thumbPressed: { opacity: 0.82 },
  thumbImage: { width: '100%', height: '100%' },
  removeThumb: {
    position: 'absolute',
    top: 5,
    right: 5,
    zIndex: 2,
    width: 22,
    height: 22,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 11,
    backgroundColor: 'rgba(17,18,20,0.74)',
  },
  removeThumbPressed: { opacity: 0.75 },
  pickRow: { flexDirection: 'row', gap: 10, marginTop: 2 },
  pickButton: {
    flex: 1,
    minHeight: 44,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    paddingHorizontal: 8,
    paddingVertical: 8,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#CBD5E1',
    backgroundColor: '#FFFFFF',
  },
  pickButtonPressed: { backgroundColor: '#FDECEC', borderColor: '#F3B4B7' },
  pickButtonDisabled: { opacity: 0.5 },
  pickButtonText: {
    flexShrink: 1,
    color: '#B3141A',
    fontFamily: fonts.bold,
    fontSize: 11.5,
    textAlign: 'center',
  },
});
