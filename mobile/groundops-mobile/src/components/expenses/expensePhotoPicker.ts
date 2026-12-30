import * as ImagePicker from 'expo-image-picker';
import { Platform } from 'react-native';
import type { LocalBillPhoto } from '../../types/expense.types';

export const MAX_BILL_PHOTO_BYTES = 10 * 1024 * 1024;

export type BillPhotoSource = 'camera' | 'gallery';

export type PickBillPhotoResult =
  | { status: 'cancelled' }
  | { status: 'error'; message: string }
  | { status: 'picked'; photo: LocalBillPhoto };

const SUPPORTED_MIME_TYPES = new Set(['image/jpeg', 'image/jpg', 'image/png', 'image/webp']);

function extensionForMime(mimeType: string): string {
  if (mimeType === 'image/png') {
    return 'png';
  }
  if (mimeType === 'image/webp') {
    return 'webp';
  }
  return 'jpg';
}

function mimeFromName(name: string): string {
  const lower = name.toLowerCase();
  if (lower.endsWith('.png')) {
    return 'image/png';
  }
  if (lower.endsWith('.webp')) {
    return 'image/webp';
  }
  return '';
}

function resolveAssetMime(asset: ImagePicker.ImagePickerAsset): string {
  const raw = (asset.mimeType ?? '').trim().toLowerCase();
  if (raw) {
    return raw === 'image/jpg' ? 'image/jpeg' : raw;
  }
  const fromName = mimeFromName(asset.fileName ?? '') || mimeFromName(asset.uri ?? '');
  return fromName || 'image/jpeg';
}

/**
 * Picks or captures one bill photo using the expo-image-picker SDK 58 API
 * (`mediaTypes: ['images']`, `canceled` + `assets[]` result shape).
 */
export async function pickBillPhoto(source: BillPhotoSource): Promise<PickBillPhotoResult> {
  if (source === 'camera' && Platform.OS !== 'web') {
    try {
      const permission = await ImagePicker.requestCameraPermissionsAsync();
      if (!permission.granted) {
        return {
          status: 'error',
          message:
            permission.canAskAgain === false
              ? 'Camera permission is blocked. Enable camera access in app settings and try again.'
              : 'Camera permission is required to take a bill photo.',
        };
      }
    } catch {
      return { status: 'error', message: 'Camera permission could not be requested. Try again.' };
    }
  }

  let result: ImagePicker.ImagePickerResult;
  try {
    const options: ImagePicker.ImagePickerOptions = {
      mediaTypes: ['images'],
      allowsEditing: false,
      quality: 0.8,
    };
    result =
      source === 'camera'
        ? await ImagePicker.launchCameraAsync(options)
        : await ImagePicker.launchImageLibraryAsync(options);
  } catch {
    return {
      status: 'error',
      message:
        source === 'camera'
          ? 'The camera could not be opened. Try again.'
          : 'The gallery could not be opened. Try again.',
    };
  }

  if (result.canceled || !result.assets?.length) {
    return { status: 'cancelled' };
  }

  const asset = result.assets[0];
  const mimeType = resolveAssetMime(asset);
  if (!SUPPORTED_MIME_TYPES.has(mimeType)) {
    return {
      status: 'error',
      message: 'Only JPEG, PNG or WEBP bill photos can be attached.',
    };
  }
  const normalizedMime = mimeType === 'image/jpg' ? 'image/jpeg' : mimeType;
  if (typeof asset.fileSize === 'number' && asset.fileSize > MAX_BILL_PHOTO_BYTES) {
    return { status: 'error', message: 'Each bill photo must be 10 MB or smaller.' };
  }
  const baseName = (asset.fileName ?? '').trim();
  const fileName = baseName || `bill-${Date.now()}.${extensionForMime(normalizedMime)}`;
  return {
    status: 'picked',
    photo: {
      uri: asset.uri,
      fileName,
      mimeType: normalizedMime,
      size: asset.fileSize,
      file: asset.file,
    },
  };
}
