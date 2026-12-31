import Ionicons from '@expo/vector-icons/Ionicons';
import { useEffect, useState } from 'react';
import {
  Modal,
  Pressable,
  StyleSheet,
  Text,
  View,
  useWindowDimensions,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { fonts } from '../../constants/theme';
import ProofImage from './ProofImage';

interface BillPhotoViewerProps {
  visible: boolean;
  proofs: string[];
  initialIndex?: number;
  token: string | null;
  /** Optional noun shown in the viewer header (defaults to "Bill photo"). */
  label?: string;
  onClose: () => void;
}

export default function BillPhotoViewer({
  visible,
  proofs,
  initialIndex = 0,
  token,
  label = 'Bill photo',
  onClose,
}: BillPhotoViewerProps) {
  const { width, height } = useWindowDimensions();
  const [index, setIndex] = useState(initialIndex);
  const lastIndex = Math.max(proofs.length - 1, 0);

  useEffect(() => {
    if (visible) {
      setIndex(Math.min(Math.max(initialIndex, 0), lastIndex));
    }
  }, [visible, initialIndex, lastIndex]);

  const safeIndex = Math.min(Math.max(index, 0), lastIndex);
  const current = proofs[safeIndex];
  const stageWidth = Math.max(width - 24, 120);
  const stageHeight = Math.max(height - 210, 200);
  const hasMultiple = proofs.length > 1;

  return (
    <Modal
      visible={visible}
      animationType="fade"
      statusBarTranslucent
      onRequestClose={onClose}
    >
      <SafeAreaView style={styles.safeArea} edges={['top', 'bottom', 'left', 'right']}>
        <View style={styles.topBar}>
          <Text allowFontScaling={false} style={styles.counter}>
            {hasMultiple ? `${safeIndex + 1} / ${proofs.length}` : label}
          </Text>
          <Pressable
            onPress={onClose}
            hitSlop={10}
            accessibilityRole="button"
            accessibilityLabel={`Close ${label.toLowerCase()}`}
            testID="close-bill-viewer"
            style={({ pressed }) => [styles.closeButton, pressed ? styles.buttonPressed : null]}
          >
            <Ionicons name="close" size={22} color="#FFFFFF" />
          </Pressable>
        </View>

        <View style={styles.stage}>
          {current ? (
            <ProofImage
              path={current}
              token={token}
              resizeMode="contain"
              placeholderTone="dark"
              style={{ width: stageWidth, height: stageHeight, borderRadius: 8 }}
              accessibilityLabel={`${label} preview`}
            />
          ) : (
            <Text allowFontScaling={false} style={styles.emptyText}>
              No {label.toLowerCase()} to display.
            </Text>
          )}
        </View>

        {hasMultiple ? (
          <View style={styles.navRow}>
            <Pressable
              onPress={() => setIndex((value) => Math.max(0, value - 1))}
              disabled={safeIndex <= 0}
              accessibilityRole="button"
              accessibilityLabel="Previous bill photo"
              style={({ pressed }) => [
                styles.navButton,
                safeIndex <= 0 ? styles.navButtonDisabled : null,
                pressed && safeIndex > 0 ? styles.buttonPressed : null,
              ]}
            >
              <Ionicons name="chevron-back" size={22} color="#FFFFFF" />
            </Pressable>
            <Pressable
              onPress={() => setIndex((value) => Math.min(lastIndex, value + 1))}
              disabled={safeIndex >= lastIndex}
              accessibilityRole="button"
              accessibilityLabel="Next bill photo"
              style={({ pressed }) => [
                styles.navButton,
                safeIndex >= lastIndex ? styles.navButtonDisabled : null,
                pressed && safeIndex < lastIndex ? styles.buttonPressed : null,
              ]}
            >
              <Ionicons name="chevron-forward" size={22} color="#FFFFFF" />
            </Pressable>
          </View>
        ) : null}
      </SafeAreaView>
    </Modal>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#0F172A' },
  topBar: {
    minHeight: 54,
    paddingHorizontal: 16,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  counter: {
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 13.5,
    letterSpacing: 0.3,
  },
  closeButton: {
    width: 38,
    height: 38,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 19,
    backgroundColor: 'rgba(255,255,255,0.16)',
  },
  buttonPressed: { opacity: 0.7 },
  stage: { flex: 1, alignItems: 'center', justifyContent: 'center' },
  emptyText: { color: '#CBD5E1', fontFamily: fonts.regular, fontSize: 13 },
  navRow: {
    minHeight: 64,
    paddingHorizontal: 24,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  navButton: {
    width: 44,
    height: 44,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 22,
    backgroundColor: 'rgba(255,255,255,0.16)',
  },
  navButtonDisabled: { opacity: 0.3 },
});
