import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import DirectoryListScreen from '../../components/directory/DirectoryListScreen';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { getDealers } from '../../services/api/directoryService';

type Props = NativeStackScreenProps<AppStackParamList, 'Dealers'>;

export default function DealersScreen({ navigation }: Props) {
  return (
    <DirectoryListScreen
      title="Dealers"
      emptyText="No dealer records are visible for this account."
      onBack={() => navigation.goBack()}
      load={getDealers}
    />
  );
}