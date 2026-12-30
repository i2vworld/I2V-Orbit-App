import Ionicons from '@expo/vector-icons/Ionicons';
import { useEffect, useState } from 'react';
import {
  ActivityIndicator,
  KeyboardAvoidingView,
  Modal,
  Platform,
  Pressable,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { fonts } from '../../constants/theme';
import type { LeaveApprovalMode } from '../../types/leaveApproval.types';

interface LeaveApprovalModalProps {
  visible: boolean;
  mode: LeaveApprovalMode;
  employeeName: string;
  dateRange: string;
  submitting: boolean;
  onCancel: () => void;
  onConfirm: (remarks: string) => void;
}

export default function LeaveApprovalModal({
  visible,
  mode,
  employeeName,
  dateRange,
  submitting,
  onCancel,
  onConfirm,
}: LeaveApprovalModalProps) {
  const [remarks, setRemarks] = useState('');
  const [error, setError] = useState<string | null>(null);
  const isApprove = mode === 'approve';

  useEffect(() => {
    if (visible) {
      setRemarks('');
      setError(null);
    }
  }, [visible, mode]);

  const submit = () => {
    if (submitting) {
      return;
    }
    const trimmed = remarks.trim();
    if (!isApprove && !trimmed) {
      setError('Remarks are required when rejecting a leave request.');
      return;
    }
    setError(null);
    onConfirm(trimmed);
  };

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
      <KeyboardAvoidingView
        style={styles.overlay}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      >
        <Pressable
          style={StyleSheet.absoluteFill}
          onPress={() => {
            if (!submitting) {
              onCancel();
            }
          }}
          accessibilityRole="button"
          accessibilityLabel={isApprove ? 'Dismiss approve leave' : 'Dismiss reject leave'}
        />
        <View style={styles.card} testID="leave-approval-modal" accessibilityViewIsModal>
          <View
            style={[
              styles.iconWrap,
              isApprove ? styles.iconWrapApprove : styles.iconWrapReject,
            ]}
          >
            <Ionicons
              name={isApprove ? 'checkmark-circle' : 'close-circle'}
              size={26}
              color={isApprove ? '#15803D' : '#B3141A'}
            />
          </View>
          <Text allowFontScaling={false} style={styles.title}>
            {isApprove ? 'Approve leave' : 'Reject leave'}
          </Text>
          <Text allowFontScaling={false} style={styles.message}>
            {isApprove
              ? 'Are you sure you want to approve this leave request? You can add an optional remark below.'
              : 'Are you sure you want to reject this leave request? Please add a remark explaining why.'}
          </Text>

          <View style={styles.summary}>
            <View style={styles.summaryIcon}>
              <Ionicons name="person-outline" size={15} color="#475569" />
            </View>
            <View style={styles.summaryBody}>
              <Text allowFontScaling={false} style={styles.summaryName} numberOfLines={1}>
                {employeeName}
              </Text>
              <Text allowFontScaling={false} style={styles.summaryDates} numberOfLines={1}>
                {dateRange}
              </Text>
            </View>
          </View>

          <Text allowFontScaling={false} style={styles.label}>
            Remarks {isApprove ? '(optional)' : '*'}
          </Text>
          <TextInput
            value={remarks}
            onChangeText={(value) => {
              setRemarks(value);
              if (error) {
                setError(null);
              }
            }}
            editable={!submitting}
            multiline
            maxLength={500}
            allowFontScaling={false}
            placeholder={isApprove ? 'Add remarks (optional)' : 'Enter reason for rejection'}
            placeholderTextColor="#94A3B8"
            textAlignVertical="top"
            style={[styles.input, !isApprove && error ? styles.inputError : null]}
            accessibilityLabel="Leave approval remarks"
            testID="leave-approval-remarks"
          />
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
              testID="leave-approval-cancel"
              style={({ pressed }) => [
                styles.button,
                styles.cancelButton,
                pressed && !submitting ? styles.cancelPressed : null,
                submitting ? styles.disabled : null,
              ]}
            >
              <Text allowFontScaling={false} style={styles.cancelText}>
                Cancel
              </Text>
            </Pressable>
            <Pressable
              onPress={submit}
              disabled={submitting}
              accessibilityRole="button"
              accessibilityLabel={isApprove ? 'Confirm approve leave' : 'Confirm reject leave'}
              testID="leave-approval-confirm"
              style={({ pressed }) => [
                styles.button,
                isApprove ? styles.confirmApprove : styles.confirmReject,
                pressed && !submitting ? styles.confirmPressed : null,
                submitting ? styles.disabled : null,
              ]}
            >
              {submitting ? (
                <ActivityIndicator size="small" color="#FFFFFF" />
              ) : (
                <Text allowFontScaling={false} style={styles.confirmText}>
                  {isApprove ? 'Approve' : 'Reject'}
                </Text>
              )}
            </Pressable>
          </View>
        </View>
      </KeyboardAvoidingView>
    </Modal>
  );
}

const styles = StyleSheet.create({
  overlay: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 22,
    backgroundColor: 'rgba(12,10,18,0.55)',
  },
  card: {
    width: '100%',
    maxWidth: 340,
    zIndex: 1,
    paddingHorizontal: 20,
    paddingTop: 20,
    paddingBottom: 18,
    borderRadius: 18,
    backgroundColor: '#FFFFFF',
    shadowColor: '#000000',
    shadowOffset: { width: 0, height: 12 },
    shadowOpacity: 0.24,
    shadowRadius: 24,
    elevation: 12,
  },
  iconWrap: {
    width: 46,
    height: 46,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 23,
    marginBottom: 10,
  },
  iconWrapApprove: { backgroundColor: '#DCFCE7' },
  iconWrapReject: { backgroundColor: '#FDECEC' },
  title: {
    color: '#0F172A',
    fontFamily: fonts.bold,
    fontSize: 18,
    lineHeight: 23,
  },
  message: {
    marginTop: 6,
    color: '#475569',
    fontFamily: fonts.regular,
    fontSize: 13,
    lineHeight: 18.5,
  },
  summary: {
    marginTop: 12,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    paddingHorizontal: 11,
    paddingVertical: 9,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#DBEAFE',
  },
  summaryIcon: {
    width: 30,
    height: 30,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 15,
    backgroundColor: '#FFFFFF',
  },
  summaryBody: { flex: 1 },
  summaryName: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 13 },
  summaryDates: {
    marginTop: 2,
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 11.5,
  },
  label: {
    marginTop: 14,
    marginBottom: 6,
    color: '#1E293B',
    fontFamily: fonts.bold,
    fontSize: 12,
  },
  input: {
    minHeight: 88,
    paddingHorizontal: 12,
    paddingVertical: 10,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#CBD5E1',
    backgroundColor: '#F3F5F8',
    color: '#0F172A',
    fontFamily: fonts.regular,
    fontSize: 13.5,
    lineHeight: 19,
  },
  inputError: { borderColor: '#D71920' },
  error: {
    marginTop: 6,
    color: '#B3141A',
    fontFamily: fonts.regular,
    fontSize: 11.5,
    lineHeight: 16,
  },
  actions: {
    marginTop: 18,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
  },
  button: {
    flex: 1,
    minHeight: 46,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 12,
  },
  cancelButton: {
    borderWidth: 1,
    borderColor: '#CBD5E1',
    backgroundColor: '#FFFFFF',
  },
  cancelPressed: { backgroundColor: '#EEF2F6' },
  confirmApprove: { backgroundColor: '#16A34A' },
  confirmReject: { backgroundColor: '#D71920' },
  confirmPressed: { opacity: 0.86 },
  disabled: { opacity: 0.62 },
  cancelText: { color: '#1E293B', fontFamily: fonts.bold, fontSize: 14 },
  confirmText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 14 },
});
