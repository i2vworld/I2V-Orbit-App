import { Alert, Linking } from 'react-native';
import { KYC_URL } from '../config/environment';

/**
 * Opens the I2V KYC page in the device browser (or in-app browser when the
 * platform handles https links). Used by the login KYC button and side menu.
 */
export async function openKycLink(): Promise<void> {
  try {
    await Linking.openURL(KYC_URL);
  } catch {
    Alert.alert('KYC Link', 'The KYC link could not be opened.');
  }
}
