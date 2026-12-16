import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import DirectoryListScreen from '../../components/directory/DirectoryListScreen';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { getFarmers } from '../../services/api/directoryService';

type Props = NativeStackScreenProps<AppStackParamList, 'Farmers'>;

export default function FarmersScreen({ navigation }: Props) {
  return (
    <DirectoryListScreen
      title="Farmers"
      emptyText="No farmer records are visible for this account."
      onBack={() => navigation.goBack()}
      load={getFarmers}
    />
  );
}