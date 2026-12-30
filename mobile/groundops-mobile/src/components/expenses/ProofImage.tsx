import Ionicons from '@expo/vector-icons/Ionicons';
import { useEffect, useState } from 'react';
import {
  Image,
  StyleSheet,
  View,
  type ImageProps,
  type ImageStyle,
  type StyleProp,
  type ViewStyle,
} from 'react-native';
import { resolveProofUrl } from '../../services/api/expenseService';

interface ProofImageProps {
  /** Proof path returned by the API (relative) or a local/data URI. */
  path: string;
  /** Bearer token sent as an Authorization header for protected proof endpoints. */
  token: string | null;
  style?: StyleProp<ImageStyle>;
  resizeMode?: ImageProps['resizeMode'];
  placeholderTone?: 'light' | 'dark';
  accessibilityLabel?: string;
}

export default function ProofImage({
  path,
  token,
  style,
  resizeMode = 'cover',
  placeholderTone = 'light',
  accessibilityLabel = 'Bill photo',
}: ProofImageProps) {
  const [failed, setFailed] = useState(false);
  const resolved = resolveProofUrl(path);

  useEffect(() => {
    setFailed(false);
  }, [resolved, token]);

  if (!resolved || failed) {
    return (
      <View
        style={[
          styles.placeholder,
          placeholderTone === 'dark' ? styles.placeholderDark : null,
          style as StyleProp<ViewStyle>,
        ]}
        accessibilityLabel={`${accessibilityLabel} unavailable`}
      >
        <Ionicons
          name="image-outline"
          size={22}
          color={placeholderTone === 'dark' ? '#64748B' : '#94A3B8'}
        />
      </View>
    );
  }

  const isRemote = /^https?:/i.test(resolved);
  const source = isRemote && token
    ? { uri: resolved, headers: { Authorization: `Bearer ${token}` } }
    : { uri: resolved };

  return (
    <Image
      source={source}
      style={style}
      resizeMode={resizeMode}
      onError={() => setFailed(true)}
      accessibilityLabel={accessibilityLabel}
    />
  );
}

const styles = StyleSheet.create({
  placeholder: {
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: '#EEF2F6',
  },
  placeholderDark: {
    backgroundColor: '#0F172A',
  },
});
