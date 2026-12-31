import { Alert, Linking } from 'react-native';
import { TAMBOLA_URL } from '../config/environment';

/**
 * Opens the Tambola web app in the device browser. Used by the side menu
 * Tambola item and the Tambola screen.
 */
export async function openTambolaLink(): Promise<void> {
  try {
    await Linking.openURL(TAMBOLA_URL);
  } catch {
    Alert.alert('Tambola', 'The Tambola link could not be opened.');
  }
}
