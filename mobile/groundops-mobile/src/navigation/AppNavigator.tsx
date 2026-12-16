import { createNativeStackNavigator } from '@react-navigation/native-stack';
import DashboardScreen from '../screens/dashboard/DashboardScreen';
import AttendanceHistoryScreen from '../screens/attendance/AttendanceHistoryScreen';
import LeavesScreen from '../screens/attendance/LeavesScreen';
import AddLeaveScreen from '../screens/attendance/AddLeaveScreen';
import CorrectionsScreen from '../screens/attendance/CorrectionsScreen';
import DealersScreen from '../screens/directory/DealersScreen';
import FarmersScreen from '../screens/directory/FarmersScreen';
import WeatherDetailsScreen from '../screens/tools/WeatherDetailsScreen';
import UtilitiesScreen from '../screens/tools/UtilitiesScreen';
import TambolaScreen from '../screens/tools/TambolaScreen';
import KycLinkScreen from '../screens/tools/KycLinkScreen';
import ChangePasswordScreen from '../screens/account/ChangePasswordScreen';
import RestoreDataScreen from '../screens/account/RestoreDataScreen';
import AddActivityScreen from '../screens/activities/AddActivityScreen';
import ActivityCategoryScreen from '../screens/activities/ActivityCategoryScreen';
import ActivityItemScreen from '../screens/activities/ActivityItemScreen';
import FarmerEngagementFormScreen from '../screens/activities/FarmerEngagementFormScreen';
import { CpdemosScreen, SeedDemosScreen } from '../screens/demos/DemoListScreen';
import AddDemoScreen from '../screens/demos/AddDemoScreen';
import ExpensesScreen from '../screens/expenses/ExpensesScreen';
import AddExpenseScreen from '../screens/expenses/AddExpenseScreen';
import { withFeatureGuard } from '../components/auth/FeatureGuard';
import { colors } from '../constants/theme';

export type AppStackParamList = {
  Home: undefined;
  AttendanceHistory: undefined;
  Leaves: undefined;
  AddLeave: undefined;
  Corrections: undefined;
  Dealers: undefined;
  Farmers: undefined;
  WeatherDetails: undefined;
  Utilities: undefined;
  Tambola: undefined;
  KycLink: undefined;
  ChangePassword: undefined;
  RestoreData: undefined;
  AddActivity: undefined;
  ActivityItems: {
    categoryId: string;
    categoryCode: string;
    categoryName: string;
    resetKey?: number;
  };
  ActivityForm: {
    categoryId: string;
    categoryCode: string;
    categoryName: string;
    itemId: string;
    itemCode: string;
    itemName: string;
  };
  FarmerEngagementForm: {
    activityId: string;
    activityName: string;
    activityCategory: string;
  };
  Cpdemos: undefined;
  SeedDemos: undefined;
  AddDemo: { source: 'CP' | 'SEED' };
  Expenses: undefined;
  AddExpense: {
    activityId?: string;
    activityName?: string;
    activityCategory?: string;
  } | undefined;
};

const Stack = createNativeStackNavigator<AppStackParamList>();

export default function AppNavigator() {
  return (
    <Stack.Navigator
      initialRouteName="Home"
      screenOptions={{
        headerShown: false,
        contentStyle: { backgroundColor: colors.background },
      }}
    >
      <Stack.Screen name="Home" component={DashboardScreen} />
      <Stack.Screen name="AttendanceHistory" component={AttendanceHistoryScreen} />
      <Stack.Screen
        name="Leaves"
        component={withFeatureGuard(LeavesScreen, 'FT0032')}
      />
      <Stack.Screen
        name="AddLeave"
        component={withFeatureGuard(AddLeaveScreen, 'FT0032')}
      />
      <Stack.Screen name="Corrections" component={CorrectionsScreen} />
      <Stack.Screen name="Dealers" component={DealersScreen} />
      <Stack.Screen name="Farmers" component={FarmersScreen} />
      <Stack.Screen name="WeatherDetails" component={WeatherDetailsScreen} />
      <Stack.Screen name="Utilities" component={UtilitiesScreen} />
      <Stack.Screen name="Tambola" component={TambolaScreen} />
      <Stack.Screen name="KycLink" component={KycLinkScreen} />
      <Stack.Screen name="ChangePassword" component={ChangePasswordScreen} />
      <Stack.Screen name="RestoreData" component={RestoreDataScreen} />
      <Stack.Screen
        name="AddActivity"
        component={withFeatureGuard(ActivityCategoryScreen, 'FT0028')}
      />
      <Stack.Screen
        name="ActivityItems"
        component={withFeatureGuard(ActivityItemScreen, 'FT0028')}
      />
      <Stack.Screen
        name="ActivityForm"
        component={withFeatureGuard(AddActivityScreen, 'FT0028')}
      />
      <Stack.Screen
        name="FarmerEngagementForm"
        component={withFeatureGuard(FarmerEngagementFormScreen, 'FT0028')}
      />
      <Stack.Screen
        name="Cpdemos"
        component={withFeatureGuard(CpdemosScreen, 'FT0029')}
      />
      <Stack.Screen
        name="SeedDemos"
        component={withFeatureGuard(SeedDemosScreen, 'FT0030')}
      />
      <Stack.Screen name="AddDemo" component={AddDemoScreen} />
      <Stack.Screen
        name="Expenses"
        component={withFeatureGuard(ExpensesScreen, 'FT0031')}
      />
      <Stack.Screen
        name="AddExpense"
        component={withFeatureGuard(AddExpenseScreen, 'FT0031')}
      />
    </Stack.Navigator>
  );
}