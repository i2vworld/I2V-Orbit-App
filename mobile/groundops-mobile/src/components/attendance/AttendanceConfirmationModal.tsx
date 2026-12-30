import {
  ActivityIndicator,
  Modal,
  Pressable,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { fonts } from '../../constants/theme';

export type AttendanceActionMode = 'start' | 'end';

interface AttendanceConfirmationModalProps {
  visible: boolean;
  mode: AttendanceActionMode;
  submitting: boolean;
  error: string | null;
  onCancel: () => void;
  onConfirm: () => void;
}

export default function AttendanceConfirmationModal({
  visible,
  mode,
  submitting,
  error,
  onCancel,
  onConfirm,
}: AttendanceConfirmationModalProps) {
  const start = mode === 'start';
  return (
    <Modal
      visible={visible}
      transparent
      animationType="fade"
      statusBarTranslucent
      onRequestClose={() => {
        if (!submitting) {
          onCancel();
        }
      }}
    >
      <View style={styles.overlay}>
        <Pressable
          style={StyleSheet.absoluteFill}
          onPress={() => {
            if (!submitting) {
              onCancel();
            }
          }}
          accessibilityRole="button"
          accessibilityLabel="Dismiss confirmation"
        />
        <View
          style={styles.modal}
          testID="attendance-confirmation-modal"
          accessibilityViewIsModal
        >
          <Text allowFontScaling={false} style={styles.title}>
            {start ? 'Confirm Start Work' : 'Confirm End Work'}
          </Text>
          <Text allowFontScaling={false} style={styles.message}>
            {start
              ? 'Are you sure you want to start work?'
              : 'Are you sure you want to end work?'}
          </Text>

          {error ? (
            <Text allowFontScaling={false} style={styles.error} accessibilityRole="alert">
              {error}
            </Text>
          ) : null}

          <View style={styles.actions}>
            <Pressable
              onPress={onCancel}
              disabled={submitting}
              accessibilityRole="button"
              accessibilityLabel="Cancel"
              testID="confirmation-cancel"
              style={({ pressed }) => [
                styles.button,
                styles.cancel,
                pressed && !submitting ? styles.cancelPressed : null,
                submitting ? styles.disabled : null,
              ]}
            >
              <Text allowFontScaling={false} style={styles.cancelText}>
                Cancel
              </Text>
            </Pressable>
            <Pressable
              onPress={onConfirm}
              disabled={submitting}
              accessibilityRole="button"
              accessibilityLabel={start ? 'Confirm start work' : 'Confirm end work'}
              testID="confirmation-submit"
              style={({ pressed }) => [
                styles.button,
                styles.confirm,
                pressed && !submitting ? styles.confirmPressed : null,
                submitting ? styles.disabled : null,
              ]}
            >
              {submitting ? (
                <ActivityIndicator size="small" color="#FFFFFF" />
              ) : (
                <Text allowFontScaling={false} style={styles.confirmText}>
                  {start ? 'Start work' : 'End work'}
                </Text>
              )}
            </Pressable>
          </View>
        </View>
      </View>
    </Modal>
  );
}

const styles = StyleSheet.create({
  overlay: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 24,
    backgroundColor: 'rgba(0,0,0,0.45)',
  },
  modal: {
    width: '100%',
    maxWidth: 315,
    zIndex: 1,
    paddingHorizontal: 22,
    paddingTop: 24,
    paddingBottom: 22,
    borderRadius: 24,
    backgroundColor: '#FDECEC',
    shadowColor: '#000000',
    shadowOffset: { width: 0, height: 12 },
    shadowOpacity: 0.2,
    shadowRadius: 24,
    elevation: 10,
  },
  title: {
    color: '#0F2430',
    fontFamily: fonts.bold,
    fontSize: 25,
    lineHeight: 31,
  },
  message: {
    marginTop: 18,
    color: '#1E293B',
    fontFamily: fonts.regular,
    fontSize: 15.5,
    lineHeight: 22,
  },
  error: {
    marginTop: 14,
    color: '#B3141A',
    fontFamily: fonts.regular,
    fontSize: 12.5,
    lineHeight: 17,
  },
  actions: {
    marginTop: 30,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
  },
  button: {
    minHeight: 48,
    paddingHorizontal: 18,
    borderRadius: 9,
    alignItems: 'center',
    justifyContent: 'center',
  },
  cancel: {
    minWidth: 82,
    backgroundColor: '#FFFFFF',
  },
  cancelPressed: {
    backgroundColor: '#EEF2F6',
  },
  confirm: {
    minWidth: 112,
    backgroundColor: '#0F2430',
  },
  confirmPressed: {
    backgroundColor: '#1E293B',
  },
  disabled: {
    opacity: 0.62,
  },
  cancelText: {
    color: '#0F172A',
    fontFamily: fonts.bold,
    fontSize: 16,
  },
  confirmText: {
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 16,
  },
});
