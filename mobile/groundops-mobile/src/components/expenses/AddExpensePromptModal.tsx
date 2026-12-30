import { Modal, Pressable, StyleSheet, Text, View, useWindowDimensions } from 'react-native';
import { fonts } from '../../constants/theme';

interface AddExpensePromptModalProps {
  visible: boolean;
  onYes: () => void;
  onNo: () => void;
  busy?: boolean;
}

export default function AddExpensePromptModal({
  visible,
  onYes,
  onNo,
  busy = false,
}: AddExpensePromptModalProps) {
  const { width: windowWidth } = useWindowDimensions();
  const cardWidth = Math.min(Math.max(windowWidth * 0.789, 250), 360);

  return (
    <Modal
      visible={visible}
      transparent
      animationType="fade"
      statusBarTranslucent
      onRequestClose={() => {}}
    >
      <View style={styles.overlay}>
        <View
          testID="add-expense-prompt"
          accessibilityViewIsModal
          style={[styles.card, { width: cardWidth }]}
        >
          <Text allowFontScaling={false} style={styles.title}>
            Add Expense
          </Text>
          <Text allowFontScaling={false} style={styles.message}>
            Do you want to add expense for the completed activity?
          </Text>
          <Pressable
            onPress={onYes}
            disabled={busy}
            accessibilityRole="button"
            accessibilityLabel="Yes, Add Expense"
            testID="add-expense-yes"
            style={({ pressed }) => [
              styles.primaryButton,
              pressed ? styles.primaryPressed : null,
            ]}
          >
            <Text allowFontScaling={false} style={styles.primaryText}>
              Yes, Add Expense
            </Text>
          </Pressable>
          <Pressable
            onPress={onNo}
            disabled={busy}
            accessibilityRole="button"
            accessibilityLabel="No"
            testID="add-expense-no"
            style={({ pressed }) => [
              styles.secondaryButton,
              pressed ? styles.secondaryPressed : null,
            ]}
          >
            <Text allowFontScaling={false} style={styles.secondaryText}>
              No
            </Text>
          </Pressable>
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
    backgroundColor: 'rgba(0,0,0,0.55)',
  },
  card: {
    paddingHorizontal: 24.5,
    paddingTop: 23.2,
    paddingBottom: 30.8,
    borderRadius: 12,
    backgroundColor: '#FDECEC',
    shadowColor: '#000000',
    shadowOffset: { width: 0, height: 8 },
    shadowOpacity: 0.2,
    shadowRadius: 18,
    elevation: 14,
  },
  title: {
    color: '#0F172A',
    fontFamily: fonts.bold,
    fontSize: 15.5,
    lineHeight: 21,
    textAlign: 'left',
  },
  message: {
    marginTop: 14.8,
    color: '#0F172A',
    fontFamily: fonts.regular,
    fontSize: 15.5,
    lineHeight: 21,
    textAlign: 'left',
  },
  primaryButton: {
    height: 41,
    marginTop: 28,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 8,
    backgroundColor: '#000000',
  },
  primaryPressed: { opacity: 0.85 },
  primaryText: {
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 15.5,
    lineHeight: 19,
  },
  secondaryButton: {
    height: 41,
    marginTop: 16.5,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 8,
    borderWidth: 1.25,
    borderColor: '#0F172A',
    backgroundColor: '#FFFFFF',
  },
  secondaryPressed: { backgroundColor: '#FDECEC' },
  secondaryText: {
    color: '#0F172A',
    fontFamily: fonts.bold,
    fontSize: 15.5,
    lineHeight: 19,
  },
});
