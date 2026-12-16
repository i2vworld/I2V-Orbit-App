import type { MobilePermissions } from '../types/attendance.types';
import type { AppStackParamList } from '../navigation/AppNavigator';

export type FeatureIconSet = 'ion' | 'mc';
export type FeatureRoute = 'AddActivity' | 'Cpdemos' | 'SeedDemos' | 'Expenses' | 'Leaves';

export interface FeatureDefinition {
  featureId: string;
  label: string;
  route: FeatureRoute;
  iconSet: FeatureIconSet;
  icon: string;
  order: number;
  dashboard: boolean;
  drawer: boolean;
}

export const FEATURES = {
  addActivity: {
    featureId: 'FT0028',
    label: 'Add activity',
    route: 'AddActivity',
    iconSet: 'ion',
    icon: 'add-circle-outline',
    order: 0,
    dashboard: false,
    drawer: false,
  },
  cpDemo: {
    featureId: 'FT0029',
    label: 'CP Demo',
    route: 'Cpdemos',
    iconSet: 'ion',
    icon: 'flask-outline',
    order: 1,
    dashboard: true,
    drawer: false,
  },
  seedDemo: {
    featureId: 'FT0030',
    label: 'Seed Demo',
    route: 'SeedDemos',
    iconSet: 'mc',
    icon: 'seed-outline',
    order: 2,
    dashboard: true,
    drawer: false,
  },
  expenses: {
    featureId: 'FT0031',
    label: 'Expenses',
    route: 'Expenses',
    iconSet: 'ion',
    icon: 'wallet-outline',
    order: 3,
    dashboard: true,
    drawer: false,
  },
  leaves: {
    featureId: 'FT0032',
    label: 'Leaves',
    route: 'Leaves',
    iconSet: 'ion',
    icon: 'calendar-outline',
    order: 4,
    dashboard: true,
    drawer: false,
  },
} as const satisfies Record<string, FeatureDefinition>;

export const DASHBOARD_FEATURES: FeatureDefinition[] = [
  FEATURES.cpDemo,
  FEATURES.seedDemo,
  FEATURES.expenses,
  FEATURES.leaves,
];

export function isFeatureGranted(
  permissions: MobilePermissions | null,
  featureId: string,
): boolean {
  return Boolean(
    permissions?.permissions?.some(
      (feature) => feature.featureId === featureId && feature.granted,
    ),
  );
}

export function grantedDashboardFeatures(
  permissions: MobilePermissions | null,
): FeatureDefinition[] {
  return DASHBOARD_FEATURES.filter((feature) =>
    isFeatureGranted(permissions, feature.featureId),
  );
}