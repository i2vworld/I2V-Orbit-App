import Ionicons from '@expo/vector-icons/Ionicons';
import {
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { fonts } from '../../constants/theme';
import type { ExpenseItemDraft } from '../../types/expense.types';
import type { ExpenseTypeOption } from '../../types/workspace.types';

interface ExpenseItemCardProps {
  item: ExpenseItemDraft;
  index: number;
  count: number;
  options: ExpenseTypeOption[];
  disabled?: boolean;
  onChange: (key: string, patch: Partial<Omit<ExpenseItemDraft, 'key'>>) => void;
  onRemove: (key: string) => void;
}

export default function ExpenseItemCard({
  item,
  index,
  count,
  options,
  disabled = false,
  onChange,
  onRemove,
}: ExpenseItemCardProps) {
  const selectedType = options.find((type) => type.id === item.expenseTypeId) ?? null;
  const subTypes = selectedType?.subTypes ?? [];
  const canRemove = count > 1 && !disabled;
  const typeTestId = (id: string) =>
    (index === 0 ? `expense-type-${id}` : `expense-type-${index + 1}-${id}`);
  const subTypeTestId = (id: string) =>
    (index === 0 ? `expense-subtype-${id}` : `expense-subtype-${index + 1}-${id}`);

  const selectType = (type: ExpenseTypeOption) => {
    if (disabled) {
      return;
    }
    const hasSelectedSubType =
      type.id === item.expenseTypeId
      && type.subTypes.some((subType) => subType.id === item.expenseSubTypeId);
    if (hasSelectedSubType) {
      return;
    }
    onChange(item.key, {
      expenseTypeId: type.id,
      expenseSubTypeId: type.subTypes[0]?.id ?? '',
    });
  };

  return (
    <View style={styles.card} testID={`expense-item-card-${index + 1}`}>
      <View style={styles.header}>
        <View style={styles.indexBadge}>
          <Text allowFontScaling={false} style={styles.indexBadgeText}>
            ITEM {index + 1}
          </Text>
        </View>
        <View style={styles.headerSpacer} />
        {canRemove ? (
          <Pressable
            onPress={() => onRemove(item.key)}
            hitSlop={10}
            accessibilityRole="button"
            accessibilityLabel={`Remove expense item ${index + 1}`}
            testID={`remove-expense-item-${index + 1}`}
            style={({ pressed }) => [
              styles.removeButton,
              pressed ? styles.removeButtonPressed : null,
            ]}
          >
            <Ionicons name="trash-outline" size={14} color="#B3141A" />
            <Text allowFontScaling={false} style={styles.removeText}>
              Remove
            </Text>
          </Pressable>
        ) : null}
      </View>

      <Text allowFontScaling={false} style={styles.label}>
        Expense type{' '}
        <Text allowFontScaling={false} style={styles.required}>
          *
        </Text>
      </Text>
      {options.length === 0 ? (
        <Text allowFontScaling={false} style={styles.hint}>
          No expense types are available.
        </Text>
      ) : (
        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          keyboardShouldPersistTaps="handled"
          contentContainerStyle={styles.chipsRow}
        >
          {options.map((type) => {
            const selected = type.id === item.expenseTypeId;
            return (
              <Pressable
                key={type.id}
                onPress={() => selectType(type)}
                disabled={disabled}
                accessibilityRole="button"
                accessibilityState={{ selected, disabled }}
                accessibilityLabel={type.name}
                testID={typeTestId(type.id)}
                style={({ pressed }) => [
                  styles.chip,
                  selected ? styles.chipSelected : null,
                  pressed && !disabled ? styles.chipPressed : null,
                ]}
              >
                <Text
                  allowFontScaling={false}
                  style={[styles.chipText, selected ? styles.chipTextSelected : null]}
                >
                  {type.name}
                </Text>
              </Pressable>
            );
          })}
        </ScrollView>
      )}

      <Text allowFontScaling={false} style={styles.label}>
        Expense sub type{' '}
        <Text allowFontScaling={false} style={styles.required}>
          *
        </Text>
      </Text>
      {!selectedType ? (
        <Text allowFontScaling={false} style={styles.hint}>
          Select an expense type to see sub types.
        </Text>
      ) : subTypes.length === 0 ? (
        <Text allowFontScaling={false} style={styles.hint}>
          No sub types are configured for this expense type.
        </Text>
      ) : (
        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          keyboardShouldPersistTaps="handled"
          contentContainerStyle={styles.chipsRow}
        >
          {subTypes.map((subType) => {
            const selected = subType.id === item.expenseSubTypeId;
            return (
              <Pressable
                key={subType.id}
                onPress={() => {
                  if (!disabled) {
                    onChange(item.key, { expenseSubTypeId: subType.id });
                  }
                }}
                disabled={disabled}
                accessibilityRole="button"
                accessibilityState={{ selected, disabled }}
                accessibilityLabel={subType.name}
                testID={subTypeTestId(subType.id)}
                style={({ pressed }) => [
                  styles.chip,
                  selected ? styles.chipSelected : null,
                  pressed && !disabled ? styles.chipPressed : null,
                ]}
              >
                <Text
                  allowFontScaling={false}
                  style={[styles.chipText, selected ? styles.chipTextSelected : null]}
                >
                  {subType.name}
                </Text>
              </Pressable>
            );
          })}
        </ScrollView>
      )}

      <Text allowFontScaling={false} style={styles.label}>
        Amount{' '}
        <Text allowFontScaling={false} style={styles.required}>
          *
        </Text>
      </Text>
      <View style={styles.amountField}>
        <Text allowFontScaling={false} style={styles.amountSymbol}>
          ₹
        </Text>
        <TextInput
          value={item.amount}
          onChangeText={(value) => {
            if (!disabled) {
              onChange(item.key, { amount: value });
            }
          }}
          editable={!disabled}
          keyboardType="decimal-pad"
          placeholder="0.00"
          placeholderTextColor="#94A3B8"
          allowFontScaling={false}
          maxLength={12}
          style={styles.amountInput}
          accessibilityLabel={`Amount for expense item ${index + 1}`}
          testID={`expense-amount-input-${index + 1}`}
        />
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  card: {
    padding: 14,
    gap: 8,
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
  header: { flexDirection: 'row', alignItems: 'center', marginBottom: 2 },
  indexBadge: {
    paddingHorizontal: 9,
    paddingVertical: 4,
    borderRadius: 999,
    backgroundColor: '#FDECEC',
  },
  indexBadgeText: {
    color: '#B3141A',
    fontFamily: fonts.bold,
    fontSize: 10,
    letterSpacing: 0.6,
  },
  headerSpacer: { flex: 1 },
  removeButton: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    paddingHorizontal: 9,
    paddingVertical: 5,
    borderRadius: 8,
    backgroundColor: '#FDECEC',
  },
  removeButtonPressed: { opacity: 0.75 },
  removeText: { color: '#B3141A', fontFamily: fonts.bold, fontSize: 11 },
  label: { marginTop: 3, color: '#1E293B', fontFamily: fonts.bold, fontSize: 12 },
  required: { color: '#D71920' },
  chipsRow: { gap: 8, paddingRight: 6, paddingVertical: 2 },
  chip: {
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 18,
    borderWidth: 1,
    borderColor: '#CBD5E1',
    backgroundColor: '#FFFFFF',
  },
  chipPressed: { opacity: 0.78 },
  chipSelected: { borderColor: '#D71920', backgroundColor: '#FDECEC' },
  chipText: { color: '#475569', fontFamily: fonts.regular, fontSize: 12 },
  chipTextSelected: { color: '#D71920', fontFamily: fonts.bold },
  hint: {
    color: '#94A3B8',
    fontFamily: fonts.regular,
    fontSize: 12,
    lineHeight: 17,
    paddingVertical: 3,
  },
  amountField: {
    minHeight: 46,
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 12,
    borderRadius: 9,
    borderWidth: 1,
    borderColor: '#CBD5E1',
    backgroundColor: '#FFFFFF',
  },
  amountSymbol: {
    marginRight: 6,
    color: '#1E293B',
    fontFamily: fonts.bold,
    fontSize: 14.5,
  },
  amountInput: {
    flex: 1,
    paddingVertical: 10,
    color: '#0F172A',
    fontFamily: fonts.bold,
    fontSize: 15,
  },
});
