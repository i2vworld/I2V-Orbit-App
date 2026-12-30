import Ionicons from '@expo/vector-icons/Ionicons';
import MaterialCommunityIcons from '@expo/vector-icons/MaterialCommunityIcons';
import DateTimePicker, { type DateTimePickerEvent } from '@react-native-community/datetimepicker';
import * as ImagePicker from 'expo-image-picker';
import { useEffect, useMemo, useRef, useState } from 'react';
import {
  ActivityIndicator,
  Animated,
  Easing,
  Image,
  KeyboardAvoidingView,
  Modal,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
  useWindowDimensions,
} from 'react-native';
import { SafeAreaView, useSafeAreaInsets } from 'react-native-safe-area-context';
import ActivityHeader from '../activities/ActivityHeader';
import FarmerOptionModal, { type PickerOption } from '../farmerMeeting/FarmerOptionModal';
import { fonts } from '../../constants/theme';
import { useToast } from '../../contexts/ToastContext';
import { ApiError } from '../../services/api/apiClient';
import { submitFarmerEngagementActivity } from '../../services/api/workspaceService';
import { savePendingExpensePrompt } from '../../services/storage/pendingExpensePromptStorage';
import ActivitySavingOverlay from './ActivitySavingOverlay';
import ActivitySuccessModal from './ActivitySuccessModal';
import PhotoFailureOverlay from './PhotoFailureOverlay';
import PhotoProcessingOverlay from './PhotoProcessingOverlay';
import PhotoStampingStage, { type PhotoStamperHandle } from './PhotoStampingStage';
import {
  PhotoCaptureError,
  ensureLocationAccess,
  prepareCaptureMetadata,
  toPhotoCaptureError,
  type PendingPhotoCapture,
  type PhotoCaptureErrorCode,
  type PhotoCaptureStage,
} from '../../services/capture/photoCaptureService';
import type {
  FarmerMeetingFotOption,
  FarmerMeetingOption,
  LocalFarmerMeetingPhoto,
  PhotoCaptureMetadata,
} from '../../types/workspace.types';

export interface FarmerEngagementActivityFormProps {
  activityId: string;
  activityName: string;
  activityCategory: string;
  loggedInUser: string;
  assignedFOT: FarmerMeetingFotOption | null;
  availableFots: FarmerMeetingFotOption[];
  availableBrands: FarmerMeetingOption[];
  availableCrops: FarmerMeetingOption[];
  optionsLoading: boolean;
  optionsError: string | null;
  fotAssignmentMessage: string | null;
  onReloadOptions: () => void;
  onBack: () => void;
  onSaved: () => void;
}

const ALLOWED_MIME = ['image/jpeg', 'image/jpg', 'image/png', 'image/webp'];
const MAX_PHOTO_BYTES = 10 * 1024 * 1024;
const MAX_SOURCE_PHOTO_BYTES = 30 * 1024 * 1024;
const SLOT_COUNT = 5;

type PhotoSlotStatus =
  | 'empty'
  | 'capturing'
  | 'processing-location'
  | 'processing-timestamp'
  | 'stamping-image'
  | 'completed'
  | 'failed';

interface PhotoSlot {
  photo: LocalFarmerMeetingPhoto | null;
  status: PhotoSlotStatus;
  pending: PendingPhotoCapture | null;
  metadata: PhotoCaptureMetadata | null;
  error: string | null;
  errorCode: PhotoCaptureErrorCode | null;
}

const EMPTY_PHOTO_SLOT: PhotoSlot = {
  photo: null,
  status: 'empty',
  pending: null,
  metadata: null,
  error: null,
  errorCode: null,
};

function isPhotoBusyStatus(status: PhotoSlotStatus): boolean {
  return status === 'capturing'
    || status === 'processing-location'
    || status === 'processing-timestamp'
    || status === 'stamping-image';
}

function createEmptyPhotoSlots(): PhotoSlot[] {
  return Array.from({ length: SLOT_COUNT }, () => ({ ...EMPTY_PHOTO_SLOT }));
}

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'The activity could not be saved.';
}

function today(): Date {
  const now = new Date();
  return new Date(now.getFullYear(), now.getMonth(), now.getDate());
}

function isoDate(date: Date): string {
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${date.getFullYear()}-${month}-${day}`;
}

function displayDate(date: Date): string {
  return date.toLocaleDateString('en-US', { month: 'short', day: '2-digit', year: 'numeric' });
}

function parseIsoDate(value: string): Date | null {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value.trim());
  if (!match) {
    return null;
  }
  const parsed = new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3]));
  return Number.isNaN(parsed.getTime()) ? null : parsed;
}

function formatFotName(value: string): string {
  if (value && value === value.toUpperCase()) {
    return value.toLowerCase().replace(/\b[a-z]/g, (char) => char.toUpperCase());
  }
  return value;
}

function newRequestId(username: string): string {
  const safeUser = username.replace(/[^A-Za-z0-9_-]/g, '').slice(0, 12) || 'USER';
  return `FE${safeUser}${Date.now()}${Math.floor(Math.random() * 1000000)}`;
}

function SavingButtonSpinner() {
  const spin = useRef(new Animated.Value(0)).current;

  useEffect(() => {
    const loop = Animated.loop(
      Animated.timing(spin, {
        toValue: 1,
        duration: 850,
        easing: Easing.linear,
        useNativeDriver: Platform.OS !== 'web',
      }),
    );
    loop.start();
    return () => loop.stop();
  }, [spin]);

  const rotate = spin.interpolate({
    inputRange: [0, 1],
    outputRange: ['0deg', '360deg'],
  });

  return (
    <Animated.View
      testID="saving-button-spinner"
      style={[styles.buttonSpinner, { transform: [{ rotate }] }]}
    />
  );
}

export default function FarmerEngagementActivityForm({
  activityId,
  activityName,
  activityCategory,
  loggedInUser,
  assignedFOT,
  availableFots,
  availableBrands,
  availableCrops,
  optionsLoading,
  optionsError,
  fotAssignmentMessage,
  onReloadOptions,
  onBack,
  onSaved,
}: FarmerEngagementActivityFormProps) {
  const { showError } = useToast();
  const insets = useSafeAreaInsets();
  const { width: windowWidth } = useWindowDimensions();
  const captureSize = Math.min(windowWidth * 0.469, 300);
  const [fot, setFot] = useState<FarmerMeetingFotOption | null>(assignedFOT);
  const [activityDate, setActivityDate] = useState(today());
  const [datePickerOpen, setDatePickerOpen] = useState(false);
  const [webDateText, setWebDateText] = useState(isoDate(today()));
  const [webDateOpen, setWebDateOpen] = useState(false);
  const [brand, setBrand] = useState<PickerOption | null>(null);
  const [crop, setCrop] = useState<PickerOption | null>(null);
  const [locationVillage, setLocationVillage] = useState('');
  const [farmersCount, setFarmersCount] = useState('');
  const [remarks, setRemarks] = useState('');
  const [picker, setPicker] = useState<'fot' | 'brand' | 'crop' | null>(null);
  const [photoSlots, setPhotoSlots] = useState<PhotoSlot[]>(createEmptyPhotoSlots);
  const photoSlotsRef = useRef<PhotoSlot[]>(photoSlots);
  const [activePhotoIndex, setActivePhotoIndex] = useState<number | null>(null);
  const stamperRef = useRef<PhotoStamperHandle>(null);
  const captureLockRef = useRef(false);
  const [submitting, setSubmitting] = useState(false);
  const [savedActivityId, setSavedActivityId] = useState<string | null>(null);
  const submitLockRef = useRef(false);
  const clientRequestId = useRef(newRequestId(loggedInUser)).current;

  useEffect(() => {
    if (assignedFOT) {
      if (!fot || fot.id !== assignedFOT.id) {
        setFot(assignedFOT);
      }
      return;
    }
    if (fot && !availableFots.some((item) => item.id === fot.id)) {
      setFot(null);
    }
  }, [assignedFOT, availableFots, fot]);

  const openDatePicker = () => {
    if (Platform.OS === 'web') {
      setWebDateText(isoDate(activityDate));
      setWebDateOpen(true);
    } else {
      setDatePickerOpen(true);
    }
  };

  const onNativeDateChange = (event: DateTimePickerEvent, selected?: Date) => {
    if (Platform.OS === 'android') {
      setDatePickerOpen(false);
    }
    if (event.type === 'set' && selected) {
      setActivityDate(selected);
    }
  };

  const replacePhotoSlot = (index: number, nextSlot: PhotoSlot) => {
    const next = photoSlotsRef.current.map((slot, slotIndex) => (
      slotIndex === index ? nextSlot : slot
    ));
    photoSlotsRef.current = next;
    setPhotoSlots(next);
  };

  const patchPhotoSlot = (index: number, patch: Partial<PhotoSlot>) => {
    const current = photoSlotsRef.current[index];
    if (!current) {
      return;
    }
    replacePhotoSlot(index, { ...current, ...patch });
  };

  const failBeforeProcessing = (
    index: number,
    previous: PhotoSlot,
    message: string,
    errorCode: PhotoCaptureErrorCode,
  ) => {
    if (previous.photo) {
      replacePhotoSlot(index, previous);
    } else {
      replacePhotoSlot(index, {
        photo: null,
        status: 'failed',
        pending: null,
        metadata: null,
        error: message,
        errorCode,
      });
    }
    showError(message, 'Photo not captured');
  };

  const processPendingPhoto = async (index: number, pending: PendingPhotoCapture) => {
    patchPhotoSlot(index, {
      photo: null,
      status: 'processing-location',
      pending,
      metadata: null,
      error: null,
      errorCode: null,
    });
    try {
      await ensureLocationAccess();
      const metadata = await prepareCaptureMetadata(pending, (stage: PhotoCaptureStage) => {
        patchPhotoSlot(index, { status: stage, error: null, errorCode: null });
      });
      patchPhotoSlot(index, { status: 'stamping-image' });
      const stamper = stamperRef.current;
      if (!stamper) {
        throw new PhotoCaptureError('STAMP_FAILED', 'Photo stamping is not ready. Retry processing.');
      }
      const stamped = await stamper.stamp({
        uri: pending.originalUri,
        width: pending.originalWidth,
        height: pending.originalHeight,
        metadata,
      });
      let blob: Blob | undefined;
      let size: number | undefined;
      if (Platform.OS === 'web') {
        const response = await fetch(stamped.uri);
        if (!response.ok) {
          throw new PhotoCaptureError(
            'STAMP_FAILED',
            'The stamped photo could not be read. Retry processing.',
          );
        }
        blob = await response.blob();
        size = blob.size;
        if (size > MAX_PHOTO_BYTES) {
          throw new PhotoCaptureError(
            'STAMP_FAILED',
            'The stamped photo is larger than 10 MB. Retry processing.',
          );
        }
      }
      const stampedPhoto: LocalFarmerMeetingPhoto = {
        uri: stamped.uri,
        fileName: `activity-${activityId}-${index + 1}-${pending.capturedAtMs}.jpg`,
        mimeType: 'image/jpeg',
        size,
        width: stamped.width,
        height: stamped.height,
        file: blob,
        captureMetadata: metadata,
      };
      replacePhotoSlot(index, {
        photo: stampedPhoto,
        status: 'completed',
        pending: null,
        metadata,
        error: null,
        errorCode: null,
      });
    } catch (error) {
      const captureError = toPhotoCaptureError(error, 'STAMP_FAILED');
      patchPhotoSlot(index, {
        photo: null,
        status: 'failed',
        pending,
        metadata: null,
        error: captureError.message,
        errorCode: captureError.code,
      });
      showError(captureError.message, 'Photo not stamped');
    }
  };

  const capturePhoto = async (index: number) => {
    if (captureLockRef.current || submitLockRef.current) {
      return;
    }
    captureLockRef.current = true;
    setActivePhotoIndex(index);
    const previous = photoSlotsRef.current[index];
    try {
      try {
        await ensureLocationAccess();
      } catch (error) {
        const captureError = toPhotoCaptureError(error, 'LOCATION_UNAVAILABLE');
        failBeforeProcessing(index, previous, captureError.message, captureError.code);
        return;
      }
      patchPhotoSlot(index, { status: 'capturing', error: null, errorCode: null });
      let result: ImagePicker.ImagePickerResult;
      try {
        if (Platform.OS !== 'web') {
          const permission = await ImagePicker.requestCameraPermissionsAsync();
          if (!permission.granted) {
            failBeforeProcessing(
              index,
              previous,
              'Camera permission is required to capture this photo.',
              'CAPTURE_INVALID',
            );
            return;
          }
        }
        result = await ImagePicker.launchCameraAsync({
          mediaTypes: ['images'],
          allowsEditing: false,
          quality: 0.75,
        });
      } catch {
        failBeforeProcessing(
          index,
          previous,
          'The camera could not be opened. Try again.',
          'CAPTURE_INVALID',
        );
        return;
      }
      if (result.canceled || !result.assets?.length) {
        replacePhotoSlot(index, previous);
        return;
      }
      const capturedAtMs = Date.now();
      const asset = result.assets[0];
      const mime = (asset.mimeType || 'image/jpeg').toLowerCase();
      if (!ALLOWED_MIME.includes(mime)) {
        failBeforeProcessing(
          index,
          previous,
          'The captured image must be a JPEG, PNG or WEBP photo.',
          'CAPTURE_INVALID',
        );
        return;
      }
      if (asset.fileSize && asset.fileSize > MAX_SOURCE_PHOTO_BYTES) {
        failBeforeProcessing(
          index,
          previous,
          'The captured photo is too large to process. Retake at standard camera quality.',
          'CAPTURE_INVALID',
        );
        return;
      }
      const pending: PendingPhotoCapture = {
        originalUri: asset.uri,
        originalFileName: asset.fileName || `activity-photo-${index + 1}.jpg`,
        originalMimeType: mime,
        originalWidth: asset.width || 1080,
        originalHeight: asset.height || 1080,
        originalSize: asset.fileSize,
        capturedAtMs,
      };
      await processPendingPhoto(index, pending);
    } catch (error) {
      const captureError = toPhotoCaptureError(error, 'CAPTURE_INVALID');
      failBeforeProcessing(index, previous, captureError.message, captureError.code);
    } finally {
      captureLockRef.current = false;
      setActivePhotoIndex(null);
    }
  };

  const retryPhoto = async (index: number) => {
    if (captureLockRef.current || submitLockRef.current) {
      return;
    }
    const slot = photoSlotsRef.current[index];
    if (!slot) {
      return;
    }
    if (!slot.pending) {
      void capturePhoto(index);
      return;
    }
    captureLockRef.current = true;
    setActivePhotoIndex(index);
    try {
      await processPendingPhoto(index, slot.pending);
    } finally {
      captureLockRef.current = false;
      setActivePhotoIndex(null);
    }
  };

  const removePhoto = (index: number) => {
    if (captureLockRef.current || submitLockRef.current) {
      return;
    }
    replacePhotoSlot(index, { ...EMPTY_PHOTO_SLOT });
  };

  const validate = (): string | null => {
    if (availableFots.length === 0) {
      return fotAssignmentMessage
        || 'No FOT is assigned to your account. Contact your administrator.';
    }
    if (!fot) return 'Select FOT.';
    if (!isoDate(activityDate)) return 'Select Date of activity.';
    if (!brand) return 'Select Brand.';
    if (!crop) return 'Select Crop.';
    if (!locationVillage.trim()) return 'Enter Location/Village.';
    const count = Number(farmersCount.trim());
    if (!farmersCount.trim() || !Number.isInteger(count) || count <= 0) {
      return 'Enter a positive number of farmers attended.';
    }
    const slots = photoSlotsRef.current;
    if (captureLockRef.current || activePhotoIndex !== null || slots.some((slot) => isPhotoBusyStatus(slot.status))) {
      return 'Wait for photo processing to finish.';
    }
    if (slots.some((slot) => slot.status === 'failed')) {
      return 'Retry or remove the failed photo before saving.';
    }
    const present = slots.filter((slot) => slot.photo !== null && slot.photo.captureMetadata !== undefined).length;
    if (present < 1) {
      return 'Add at least one photo before saving.';
    }
    return null;
  };

  const save = async () => {
    if (submitLockRef.current) {
      return;
    }
    if (captureLockRef.current) {
      showError('Wait for photo processing to finish.', 'Activity not saved');
      return;
    }
    const validation = validate();
    if (validation) {
      showError(validation, 'Activity not saved');
      return;
    }
    const completedPhotos = photoSlotsRef.current
      .map((slot) => slot.photo)
      .filter((photo): photo is LocalFarmerMeetingPhoto => (
        photo !== null && photo.captureMetadata !== undefined
      ));
    submitLockRef.current = true;
    setSubmitting(true);
    try {
      const result = await submitFarmerEngagementActivity(
        {
          activityId,
          fotId: fot!.id,
          activityDate: isoDate(activityDate),
          brandId: brand!.id,
          cropId: crop!.id,
          locationVillage: locationVillage.trim(),
          farmersCount: farmersCount.trim(),
          remarks: remarks.trim(),
          clientRequestId,
        },
        completedPhotos,
      );
      try {
        await savePendingExpensePrompt({
          username: loggedInUser,
          activityId: result.id,
          activityName,
          activityCategory,
          createdAt: new Date().toISOString(),
        });
      } catch {
        // The backend already persisted the activity; a storage failure must not
        // turn a successful submission into a retry that could duplicate it.
      }
      setSavedActivityId(result.id);
    } catch (error) {
      submitLockRef.current = false;
      setSubmitting(false);
      showError(messageFor(error), 'Activity not saved');
    }
  };

  const completeSuccessFlow = () => {
    setSavedActivityId(null);
    setSubmitting(false);
    submitLockRef.current = false;
    onSaved();
  };

  const fotOptions = useMemo<PickerOption[]>(
    () => availableFots.map((item) => ({ id: item.id, name: formatFotName(item.name) })),
    [availableFots],
  );
  const brandOptions = useMemo<PickerOption[]>(
    () => availableBrands.map((item) => ({ id: item.id, name: item.name })),
    [availableBrands],
  );
  const cropOptions = useMemo<PickerOption[]>(
    () => availableCrops.map((item) => ({ id: item.id, name: item.name })),
    [availableCrops],
  );

  const addedPhotoCount = photoSlots.filter((slot) => slot.photo !== null).length;
  const photoOperationActive = activePhotoIndex !== null;

  const renderSelect = (
    label: string,
    value: string | null,
    onPress: () => void,
    optionsConfig?: { placeholder?: string },
  ) => (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel={label}
      style={({ pressed }) => [styles.inlineField, pressed ? styles.fieldPressed : null]}
    >
      <Text allowFontScaling={false} style={[styles.inlineText, value ? styles.valueText : null]} numberOfLines={1}>
        {value || optionsConfig?.placeholder || `${label} *`}
      </Text>
      <Ionicons name="caret-down" size={15} color="#0F172A" />
    </Pressable>
  );

  return (
    <SafeAreaView
      style={[styles.safeArea, Platform.OS === 'web' ? styles.webStatusBar : null]}
      edges={['top', 'left', 'right']}
      testID="farmer-engagement-form-screen"
    >
      <ActivityHeader title={activityName} subtitle={activityCategory} onBack={onBack} centered compact />
      <KeyboardAvoidingView
        style={styles.flex}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      >
        <View style={styles.body}>
          <ScrollView
            contentContainerStyle={styles.scrollContent}
            keyboardShouldPersistTaps="handled"
            showsVerticalScrollIndicator={false}
          >
            {optionsError ? (
              <View style={styles.errorBanner}>
                <Text style={styles.errorText}>{optionsError}</Text>
                <Pressable onPress={onReloadOptions} accessibilityRole="button" accessibilityLabel="Retry options" style={styles.retry}>
                  <Text style={styles.retryText}>Retry</Text>
                </Pressable>
              </View>
            ) : optionsLoading ? (
              <View style={styles.loadingRow}>
                <ActivityIndicator size="small" color="#D71920" />
                <Text style={styles.loadingText}>Loading form options...</Text>
              </View>
            ) : null}

            {!optionsLoading && !optionsError && availableFots.length === 0 ? (
              <View style={styles.assignmentBanner}>
                <Ionicons name="alert-circle-outline" size={18} color="#B45309" />
                <Text style={styles.assignmentText}>
                  {fotAssignmentMessage
                    || 'No FOT is assigned to your account. Contact your administrator.'}
                </Text>
              </View>
            ) : null}

            <Pressable
              onPress={() => setPicker('fot')}
              disabled={optionsLoading || availableFots.length === 0}
              accessibilityRole="button"
              accessibilityLabel="FOT"
              testID="farmer-engagement-fot"
              style={({ pressed }) => [
                styles.floatingField,
                pressed ? styles.fieldPressed : null,
                optionsLoading || availableFots.length === 0 ? styles.fieldDisabled : null,
              ]}
            >
              <Text allowFontScaling={false} style={styles.floatingLabel}>
                FOT <Text style={styles.star}>*</Text>
              </Text>
              <View style={styles.fieldRow}>
                <Text allowFontScaling={false} style={[styles.valueText, styles.flexText]} numberOfLines={1}>
                  {fot
                    ? formatFotName(fot.name)
                    : !optionsLoading && !optionsError && availableFots.length === 0
                      ? 'No FOT assigned'
                      : ''}
                </Text>
                <Ionicons name="caret-down" size={15} color="#0F172A" />
              </View>
            </Pressable>

            <Pressable
              onPress={openDatePicker}
              accessibilityRole="button"
              accessibilityLabel="Date of activity"
              testID="farmer-engagement-date"
              style={({ pressed }) => [styles.floatingField, pressed ? styles.fieldPressed : null]}
            >
              <Text allowFontScaling={false} style={styles.floatingLabel}>
                Date of activity <Text style={styles.star}>*</Text>
              </Text>
              <View style={styles.fieldRow}>
                <Ionicons name="calendar-outline" size={23} color="#475569" />
                <Text allowFontScaling={false} style={[styles.valueText, styles.dateText]}>
                  {displayDate(activityDate)}
                </Text>
              </View>
            </Pressable>

            {renderSelect('Brand', brand?.name ?? null, () => setPicker('brand'))}
            {renderSelect('Crop', crop?.name ?? null, () => setPicker('crop'))}

            <View style={styles.iconField}>
              <Ionicons name="people-outline" size={23} color="#475569" />
              <TextInput
                allowFontScaling={false}
                value={locationVillage}
                onChangeText={setLocationVillage}
                placeholder="Location/Village *"
                placeholderTextColor="#1E293B"
                maxLength={200}
                style={[
                  styles.inlineText,
                  styles.iconText,
                  styles.input,
                  locationVillage ? styles.valueText : null,
                ]}
                testID="farmer-engagement-location"
              />
            </View>

            <View style={styles.iconField}>
              <Ionicons name="people-outline" size={23} color="#475569" />
              <TextInput
                allowFontScaling={false}
                value={farmersCount}
                onChangeText={(value) => setFarmersCount(value.replace(/[^0-9]/g, ''))}
                placeholder="Number of farmers attended *"
                placeholderTextColor="#1E293B"
                keyboardType="number-pad"
                style={[styles.inlineText, styles.iconText, styles.input, farmersCount ? styles.valueText : null]}
                testID="farmer-engagement-farmers-count"
              />
            </View>

            <TextInput
              allowFontScaling={false}
              value={remarks}
              onChangeText={setRemarks}
              placeholder="Remarks"
              placeholderTextColor="#1E293B"
              multiline
              style={styles.remarksInput}
              textAlignVertical="top"
              testID="farmer-engagement-remarks"
            />

            <View style={styles.photoSections}>
              {photoSlots.map((slot, index) => {
                const photo = slot.photo;
                const pending = slot.pending;
                const processing = isPhotoBusyStatus(slot.status);
                const failed = slot.status === 'failed';
                const previewUri = photo?.uri ?? pending?.originalUri ?? null;
                return (
                  <View key={`photo-section-${index + 1}`} style={styles.photoSection}>
                    <View style={styles.photoTitleRow}>
                      <Text allowFontScaling={false} style={styles.photoTitle}>
                        {index === 0 ? (
                          <>Photo <Text style={styles.star}>*</Text></>
                        ) : (
                          'Photo'
                        )}
                      </Text>
                      {index === 0 ? (
                        <Text
                          allowFontScaling={false}
                          testID="farmer-engagement-photo-counter"
                          style={styles.photoCounter}
                        >
                          {addedPhotoCount} of 5 photos added
                        </Text>
                      ) : null}
                    </View>
                    <Pressable
                      onPress={() => { void capturePhoto(index); }}
                      disabled={processing || failed || photoOperationActive || submitting}
                      accessibilityRole="button"
                      accessibilityLabel={
                        index === 0
                          ? 'Photo 1 required, tap to capture'
                          : `Photo ${index + 1}, tap to capture`
                      }
                      testID={`farmer-engagement-photo-${index + 1}`}
                      style={[
                        styles.captureArea,
                        { width: captureSize, height: captureSize },
                        previewUri ? styles.captureFilled : null,
                      ]}
                    >
                      {previewUri ? (
                        <Image
                          source={{ uri: previewUri }}
                          style={styles.captureImage}
                          resizeMode="contain"
                        />
                      ) : null}
                      {!previewUri && !failed ? (
                        <View pointerEvents="none" style={styles.captureEmpty}>
                          <View style={styles.cameraCircle}>
                            <MaterialCommunityIcons
                              name="camera-plus-outline"
                              size={32}
                              color="#0F2430"
                            />
                          </View>
                          <Text allowFontScaling={false} style={styles.captureTitle}>
                            Tap to capture
                          </Text>
                          <Text allowFontScaling={false} style={styles.captureSubtitle}>
                            Camera will open
                          </Text>
                        </View>
                      ) : null}
                      {!processing && !failed ? (
                        <>
                          <View pointerEvents="none" style={StyleSheet.absoluteFill}>
                            <View style={[styles.cornerMark, styles.cornerTopLeft]} />
                            <View style={[styles.cornerMark, styles.cornerTopRight]} />
                            <View style={[styles.cornerMark, styles.cornerBottomLeft]} />
                            <View style={[styles.cornerMark, styles.cornerBottomRight]} />
                          </View>
                          {photo ? (
                            <View pointerEvents="none" style={styles.retakePill}>
                              <Ionicons name="camera-outline" size={14} color="#FFFFFF" />
                              <Text allowFontScaling={false} style={styles.retakeText}>Tap to retake</Text>
                            </View>
                          ) : null}
                        </>
                      ) : null}
                      {processing ? (
                        <PhotoProcessingOverlay
                          testID={`farmer-engagement-photo-processing-${index + 1}`}
                        />
                      ) : null}
                      {failed ? (
                        <PhotoFailureOverlay
                          message={slot.error || 'Photo processing failed. Retry processing.'}
                          onRetry={() => { void retryPhoto(index); }}
                          onRemove={() => removePhoto(index)}
                          testIDPrefix={`farmer-engagement-photo-${index + 1}`}
                        />
                      ) : null}
                    </Pressable>
                  </View>
                );
              })}
            </View>
          </ScrollView>

          <View style={[styles.savePanel, { paddingBottom: Math.max(insets.bottom, 17) }]}>
            <Pressable
              onPress={() => { void save(); }}
              disabled={submitting || availableFots.length === 0 || photoOperationActive}
              accessibilityRole="button"
              accessibilityLabel="Save activity"
              testID="farmer-engagement-save"
              style={[
                styles.saveButton,
                submitting
                  ? styles.saveLoading
                  : availableFots.length === 0 || photoOperationActive
                    ? styles.saveDisabled
                    : null,
              ]}
            >
              {submitting ? (
                <View style={styles.savingRow}>
                  <SavingButtonSpinner />
                  <Text allowFontScaling={false} style={styles.saveText}>Saving...</Text>
                </View>
              ) : (
                <Text allowFontScaling={false} style={styles.saveText}>Save</Text>
              )}
            </Pressable>
          </View>
        </View>
      </KeyboardAvoidingView>
      {Platform.OS === 'web' ? <View style={styles.webNavBar} /> : null}

      <ActivitySavingOverlay visible={submitting} />
      <ActivitySuccessModal
        visible={savedActivityId !== null}
        onComplete={completeSuccessFlow}
      />
      <PhotoStampingStage ref={stamperRef} />

      <FarmerOptionModal
        visible={picker === 'fot'}
        title="FOT"
        options={fotOptions}
        selectedId={fot?.id ?? null}
        loading={optionsLoading}
        onClose={() => setPicker(null)}
        onSelect={(option) => {
          const selected = availableFots.find((item) => item.id === option.id) ?? null;
          if (selected) {
            setFot(selected);
          }
        }}
      />
      <FarmerOptionModal
        visible={picker === 'brand'}
        title="Brand"
        options={brandOptions}
        selectedId={brand?.id ?? null}
        loading={optionsLoading}
        onClose={() => setPicker(null)}
        onSelect={setBrand}
      />
      <FarmerOptionModal
        visible={picker === 'crop'}
        title="Crop"
        options={cropOptions}
        selectedId={crop?.id ?? null}
        loading={optionsLoading}
        onClose={() => setPicker(null)}
        onSelect={setCrop}
      />


      {datePickerOpen && Platform.OS !== 'web' ? (
        <DateTimePicker
          value={activityDate}
          mode="date"
          display="default"
          onChange={onNativeDateChange}
        />
      ) : null}

      <Modal visible={webDateOpen} transparent animationType="fade" onRequestClose={() => setWebDateOpen(false)}>
        <View style={styles.modalOverlay}>
          <View style={styles.dateModal}>
            <Text style={styles.modalTitle}>Date of activity</Text>
            <TextInput
              value={webDateText}
              onChangeText={setWebDateText}
              placeholder="YYYY-MM-DD"
              style={styles.dateModalInput}
              autoFocus
            />
            <View style={styles.modalActions}>
              <Pressable onPress={() => setWebDateOpen(false)} style={styles.modalCancel}>
                <Text style={styles.modalCancelText}>Cancel</Text>
              </Pressable>
              <Pressable
                onPress={() => {
                  const parsed = parseIsoDate(webDateText);
                  if (!parsed) {
                    showError('Use YYYY-MM-DD format.', 'Invalid date');
                    return;
                  }
                  setActivityDate(parsed);
                  setWebDateOpen(false);
                }}
                style={styles.modalConfirm}
              >
                <Text style={styles.modalConfirmText}>Apply</Text>
              </Pressable>
            </View>
          </View>
        </View>
      </Modal>

    </SafeAreaView>
  );
}

const BODY_BG = '#F3F5F8';
const BORDER = '#E2E8F0';

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#FFFFFF' },
  webStatusBar: { paddingTop: 43 },
  flex: { flex: 1 },
  body: { flex: 1, backgroundColor: BODY_BG },
  scrollContent: { paddingHorizontal: 17.5, paddingTop: 14.5, paddingBottom: 26 },
  errorBanner: {
    marginBottom: 10,
    padding: 10,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#F3B4B7',
    backgroundColor: '#FDECEC',
  },
  errorText: { flex: 1, color: '#B3141A', fontFamily: fonts.regular, fontSize: 11.5 },
  assignmentBanner: {
    marginBottom: 12,
    padding: 11,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 9,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#FDE68A',
    backgroundColor: '#FEF3C7',
  },
  assignmentText: { flex: 1, color: '#B45309', fontFamily: fonts.regular, fontSize: 12 },
  fieldDisabled: { opacity: 0.62 },
  retry: { paddingHorizontal: 10, paddingVertical: 6, borderRadius: 6, backgroundColor: '#FFFFFF' },
  retryText: { color: '#B3141A', fontFamily: fonts.bold, fontSize: 11 },
  loadingRow: { marginBottom: 10, flexDirection: 'row', alignItems: 'center', gap: 8 },
  loadingText: { color: '#64748B', fontFamily: fonts.regular, fontSize: 12 },
  floatingField: {
    height: 58,
    marginBottom: 9,
    paddingHorizontal: 17,
    justifyContent: 'center',
    borderRadius: 14,
    borderWidth: 1,
    borderColor: BORDER,
    backgroundColor: '#FFFFFF',
  },
  floatingLabel: {
    position: 'absolute',
    top: -9,
    left: 12,
    paddingHorizontal: 4,
    color: '#1E293B',
    fontFamily: fonts.regular,
    fontSize: 11.5,
    backgroundColor: BODY_BG,
  },
  fieldRow: { flexDirection: 'row', alignItems: 'center', gap: 18 },
  flexText: { flex: 1 },
  valueText: { color: '#1E293B', fontFamily: fonts.regular, fontSize: 17 },
  dateText: { marginLeft: 0 },
  star: { color: '#1E293B' },
  inlineField: {
    height: 58,
    marginBottom: 9,
    paddingHorizontal: 17,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 10,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: BORDER,
    backgroundColor: '#FFFFFF',
  },
  iconField: {
    height: 58,
    marginBottom: 9,
    paddingHorizontal: 17,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: BORDER,
    backgroundColor: '#FFFFFF',
  },
  inlineText: { flex: 1, color: '#1E293B', fontFamily: fonts.regular, fontSize: 16.5 },
  iconText: { marginLeft: 2 },
  input: { paddingVertical: 0 },
  fieldPressed: { backgroundColor: '#FFFFFF' },
  remarksInput: {
    height: 58,
    marginBottom: 9,
    paddingHorizontal: 17,
    paddingTop: 18,
    paddingBottom: 14,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: BORDER,
    backgroundColor: '#FFFFFF',
    color: '#1E293B',
    fontFamily: fonts.regular,
    fontSize: 16.5,
  },
  photoSections: { marginTop: 17 },
  photoSection: { marginBottom: 26.5 },
  photoTitleRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  photoTitle: {
    marginLeft: 3.5,
    color: '#1E293B',
    fontFamily: fonts.bold,
    fontSize: 15.5,
    lineHeight: 22,
  },
  photoCounter: {
    marginRight: 3.5,
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 12,
    lineHeight: 16,
  },
  captureArea: {
    alignSelf: 'center',
    marginTop: 9,
    borderRadius: 12,
    backgroundColor: '#F3F5F8',
    overflow: 'hidden',
  },
  captureFilled: { backgroundColor: '#0F172A' },
  captureImage: {
    position: 'absolute',
    top: 0,
    right: 0,
    bottom: 0,
    left: 0,
    width: '100%',
    height: '100%',
  },
  cornerMark: {
    position: 'absolute',
    width: 8,
    height: 8,
    borderColor: '#CBD5E1',
  },
  cornerTopLeft: { top: 2.5, left: 2.5, borderTopWidth: 1.25, borderLeftWidth: 1.25 },
  cornerTopRight: { top: 2.5, right: 2.5, borderTopWidth: 1.25, borderRightWidth: 1.25 },
  cornerBottomLeft: { bottom: 2.5, left: 2.5, borderBottomWidth: 1.25, borderLeftWidth: 1.25 },
  cornerBottomRight: { bottom: 2.5, right: 2.5, borderBottomWidth: 1.25, borderRightWidth: 1.25 },
  captureEmpty: {
    flex: 1,
    paddingTop: 2.1,
    alignItems: 'center',
    justifyContent: 'center',
  },
  cameraCircle: {
    width: 56.5,
    height: 56.5,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 28.25,
    backgroundColor: '#E2E8F0',
  },
  captureTitle: {
    marginTop: 11,
    color: '#1E293B',
    fontFamily: fonts.bold,
    fontSize: 15,
    lineHeight: 20,
  },
  captureSubtitle: {
    marginTop: 2,
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 12.5,
    lineHeight: 17,
  },
  retakePill: {
    position: 'absolute',
    bottom: 10,
    alignSelf: 'center',
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    paddingHorizontal: 11,
    paddingVertical: 6,
    borderRadius: 16,
    backgroundColor: 'rgba(20,24,32,0.68)',
  },
  retakeText: {
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 11.5,
  },
  savePanel: {
    paddingHorizontal: 16.5,
    paddingTop: 12,
    borderTopLeftRadius: 16,
    borderTopRightRadius: 16,
    backgroundColor: '#FFFFFF',
    shadowColor: '#000000',
    shadowOffset: { width: 0, height: -4 },
    shadowOpacity: 0.08,
    shadowRadius: 10,
    elevation: 8,
  },
  saveButton: {
    height: 55,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 14,
    backgroundColor: '#000000',
  },
  saveLoading: { backgroundColor: '#64748B' },
  saveDisabled: { opacity: 0.72 },
  savingRow: { flexDirection: 'row', alignItems: 'center', gap: 9 },
  buttonSpinner: {
    width: 23,
    height: 23,
    borderRadius: 11.5,
    borderWidth: 2.6,
    borderColor: 'transparent',
    borderTopColor: '#FFFFFF',
    borderRightColor: '#FFFFFF',
    borderBottomColor: '#FFFFFF',
  },
  saveText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 17 },
  webNavBar: { height: 48.5, backgroundColor: '#0F172A' },
  modalOverlay: { flex: 1, justifyContent: 'flex-end', backgroundColor: 'rgba(0,0,0,0.42)' },
  dateModal: {
    margin: 20,
    padding: 18,
    borderRadius: 16,
    backgroundColor: '#FFFFFF',
  },
  modalTitle: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 17 },
  dateModalInput: {
    marginTop: 14,
    minHeight: 46,
    paddingHorizontal: 12,
    borderRadius: 9,
    borderWidth: 1,
    borderColor: '#CBD5E1',
    color: '#0F172A',
    fontFamily: fonts.regular,
    fontSize: 15,
  },
  modalActions: { marginTop: 14, flexDirection: 'row', justifyContent: 'flex-end', gap: 10 },
  modalCancel: { paddingHorizontal: 14, paddingVertical: 10, borderRadius: 8, backgroundColor: '#EEF2F6' },
  modalCancelText: { color: '#1E293B', fontFamily: fonts.bold, fontSize: 13 },
  modalConfirm: { paddingHorizontal: 16, paddingVertical: 10, borderRadius: 8, backgroundColor: '#000000' },
  modalConfirmText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 13 },
});