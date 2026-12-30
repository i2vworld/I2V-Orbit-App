import Ionicons from '@expo/vector-icons/Ionicons';
import { useEffect, useMemo, useState } from 'react';
import {
  FlatList,
  Modal,
  Pressable,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { fonts } from '../../constants/theme';

export interface PickerOption {
  id: string;
  name: string;
}

interface FarmerOptionModalProps {
  visible: boolean;
  title: string;
  options: PickerOption[];
  selectedId: string | null;
  loading?: boolean;
  onClose: () => void;
  onSelect: (option: PickerOption) => void;
}

export default function FarmerOptionModal({
  visible,
  title,
  options,
  selectedId,
  loading = false,
  onClose,
  onSelect,
}: FarmerOptionModalProps) {
  const [search, setSearch] = useState('');

  useEffect(() => {
    if (visible) {
      setSearch('');
    }
  }, [visible]);

  const visibleOptions = useMemo(() => {
    const needle = search.trim().toLowerCase();
    if (!needle) {
      return options;
    }
    return options.filter((option) => option.name.toLowerCase().includes(needle));
  }, [options, search]);

  return (
    <Modal visible={visible} transparent animationType="slide" onRequestClose={onClose}>
      <View style={styles.overlay}>
        <Pressable style={StyleSheet.absoluteFill} onPress={onClose} accessibilityLabel="Close picker" />
        <View style={styles.sheet}>
          <View style={styles.sheetHeader}>
            <Text allowFontScaling={false} style={styles.title}>
              {title}
            </Text>
            <Pressable onPress={onClose} accessibilityRole="button" accessibilityLabel="Close picker" style={styles.close}>
              <Ionicons name="close" size={21} color="#0F172A" />
            </Pressable>
          </View>
          <View style={styles.searchWrap}>
            <Ionicons name="search-outline" size={18} color="#64748B" />
            <TextInput
              allowFontScaling={false}
              value={search}
              onChangeText={setSearch}
              placeholder={`Search ${title.toLowerCase()}`}
              placeholderTextColor="#94A3B8"
              style={styles.searchInput}
              autoCorrect={false}
            />
          </View>
          {loading ? (
            <Text style={styles.stateText}>Loading...</Text>
          ) : (
            <FlatList
              data={visibleOptions}
              keyExtractor={(item) => item.id}
              keyboardShouldPersistTaps="handled"
              contentContainerStyle={styles.list}
              renderItem={({ item }) => {
                const selected = item.id === selectedId;
                return (
                  <Pressable
                    onPress={() => {
                      onSelect(item);
                      onClose();
                    }}
                    accessibilityRole="button"
                    accessibilityLabel={item.name}
                    style={[styles.option, selected ? styles.optionSelected : null]}
                  >
                    <Text allowFontScaling={false} style={[styles.optionText, selected ? styles.optionTextSelected : null]}>
                      {item.name}
                    </Text>
                    {selected ? <Ionicons name="checkmark" size={19} color="#D71920" /> : null}
                  </Pressable>
                );
              }}
              ListEmptyComponent={<Text style={styles.stateText}>No options found</Text>}
            />
          )}
        </View>
      </View>
    </Modal>
  );
}

const styles = StyleSheet.create({
  overlay: { flex: 1, justifyContent: 'flex-end', backgroundColor: 'rgba(0,0,0,0.42)' },
  sheet: {
    maxHeight: '78%',
    paddingTop: 16,
    paddingBottom: 18,
    borderTopLeftRadius: 20,
    borderTopRightRadius: 20,
    backgroundColor: '#FFFFFF',
  },
  sheetHeader: {
    paddingHorizontal: 18,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  title: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 18 },
  close: {
    width: 34,
    height: 34,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 17,
    backgroundColor: '#EEF2F6',
  },
  searchWrap: {
    minHeight: 44,
    marginHorizontal: 18,
    marginTop: 12,
    paddingHorizontal: 12,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#CBD5E1',
    backgroundColor: '#F3F5F8',
  },
  searchInput: { flex: 1, color: '#0F172A', fontFamily: fonts.regular, fontSize: 14 },
  list: { paddingHorizontal: 10, paddingTop: 8 },
  option: {
    minHeight: 48,
    paddingHorizontal: 12,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    borderRadius: 9,
  },
  optionSelected: { backgroundColor: '#FDECEC' },
  optionText: { flex: 1, color: '#1E293B', fontFamily: fonts.regular, fontSize: 15 },
  optionTextSelected: { color: '#B3141A', fontFamily: fonts.bold },
  stateText: {
    paddingVertical: 28,
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 13,
    textAlign: 'center',
  },
});