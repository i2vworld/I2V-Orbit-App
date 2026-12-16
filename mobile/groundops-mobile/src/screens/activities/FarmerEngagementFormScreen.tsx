import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useCallback, useEffect, useState } from 'react';
import FarmerEngagementActivityForm from '../../components/farmerEngagement/FarmerEngagementActivityForm';
import {
  FARMER_ENGAGEMENT_CATEGORY_CODE,
  FARMER_ENGAGEMENT_CATEGORY_ID,
} from '../../constants/farmerEngagementActivities';
import { useAuth } from '../../contexts/AuthContext';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import { getFarmerEngagementOptions } from '../../services/api/workspaceService';
import type { FarmerMeetingOptions } from '../../types/workspace.types';

type Props = NativeStackScreenProps<AppStackParamList, 'FarmerEngagementForm'>;

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'Form options could not be loaded.';
}

export default function FarmerEngagementFormScreen({ navigation, route }: Props) {
  const { activityId, activityName, activityCategory } = route.params;
  const { session, permissions } = useAuth();
  const [options, setOptions] = useState<FarmerMeetingOptions | null>(null);
  const [optionsLoading, setOptionsLoading] = useState(true);
  const [optionsError, setOptionsError] = useState<string | null>(null);

  const loadOptions = useCallback(async () => {
    setOptionsLoading(true);
    setOptionsError(null);
    try {
      setOptions(await getFarmerEngagementOptions());
    } catch (error) {
      setOptionsError(messageFor(error));
    } finally {
      setOptionsLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadOptions();
  }, [loadOptions]);

  const assignedFOT = options?.fots.length === 1 ? options.fots[0] : null;

  return (
    <FarmerEngagementActivityForm
      activityId={activityId}
      activityName={activityName}
      activityCategory={activityCategory}
      loggedInUser={session?.username ?? permissions?.username ?? ''}
      assignedFOT={assignedFOT}
      availableFots={options?.fots ?? []}
      availableBrands={options?.brands ?? []}
      availableCrops={options?.crops ?? []}
      optionsLoading={optionsLoading}
      optionsError={optionsError}
      fotAssignmentMessage={options?.fotAssignmentMessage ?? null}
      onReloadOptions={() => { void loadOptions(); }}
      onBack={() => navigation.goBack()}
      onSaved={() => {
        navigation.popTo('ActivityItems', {
          categoryId: FARMER_ENGAGEMENT_CATEGORY_ID,
          categoryCode: FARMER_ENGAGEMENT_CATEGORY_CODE,
          categoryName: activityCategory,
          resetKey: Date.now(),
        });
      }}
    />
  );
}
