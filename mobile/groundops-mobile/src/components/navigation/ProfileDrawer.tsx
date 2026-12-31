import Ionicons from '@expo/vector-icons/Ionicons';
import MaterialCommunityIcons from '@expo/vector-icons/MaterialCommunityIcons';
import {
  Animated,
  Image,
  Modal,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
  useWindowDimensions,
} from 'react-native';
import { useEffect, useRef, useState } from 'react';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { fonts } from '../../constants/theme';
import { useAuth } from '../../hooks/useAuth';
import { openKycLink } from '../../utils/kycLink';
import { openTambolaLink } from '../../utils/tambolaLink';
import type { AppStackParamList } from '../../navigation/AppNavigator';

const LOGO_SOURCE = require('../../assets/images/i2v-logo.png');

type DrawerIcon = { set: 'ion' | 'mc'; name: string };

interface DrawerItem {
  key: string;
  label: string;
  icon: DrawerIcon;
  featureId?: string;
  route?: Exclude<keyof AppStackParamList, 'AddDemo' | 'ActivityItems' | 'ActivityForm' | 'FarmerEngagementForm'>;
  global?: boolean;
  logout?: boolean;
}

interface DrawerSection {
  title: string;
  items: DrawerItem[];
}

const SECTIONS: DrawerSection[] = [
  {
    title: 'ATTENDANCE',
    items: [
      {
        key: 'attendance',
        label: 'My Attendance',
        icon: { set: 'ion', name: 'calendar-outline' },
        featureId: 'FT0027',
        route: 'AttendanceHistory',
      },
      {
        key: 'calendar',
        label: 'Attendance Calendar',
        icon: { set: 'ion', name: 'today-outline' },
        featureId: 'FT0035',
        route: 'AttendanceCalendar',
      },
      {
        key: 'correction',
        label: 'Attendance Correction',
        icon: { set: 'mc', name: 'calendar-edit' },
        featureId: 'FT0036',
        route: 'Corrections',
      },
    ],
  },
  {
    title: 'ACTIVITIES',
    items: [
      {
        key: 'activities',
        label: 'My Activities',
        icon: { set: 'ion', name: 'list-outline' },
        featureId: 'FT0041',
        route: 'ActivitiesHistory',
      },
    ],
  },
  {
    title: 'CONTACTS & STAYS',
    items: [
      {
        key: 'growers',
        label: 'Growers',
        icon: { set: 'mc', name: 'sprout-outline' },
        featureId: 'FT0007',
        route: 'Growers',
      },
      {
        key: 'dealers',
        label: 'Dealers',
        icon: { set: 'ion', name: 'storefront-outline' },
        featureId: 'FT0033',
        route: 'Dealers',
      },
      {
        key: 'farmers',
        label: 'Farmers',
        icon: { set: 'mc', name: 'tractor' },
        featureId: 'FT0034',
        route: 'Farmers',
      },
    ],
  },
  {
    title: 'WEATHER',
    items: [
      {
        key: 'weather',
        label: 'Weather Details',
        icon: { set: 'ion', name: 'sunny-outline' },
        global: true,
        route: 'WeatherDetails',
      },
    ],
  },
  {
    title: 'TOOLS',
    items: [
      {
        key: 'utilities',
        label: 'Utilities',
        icon: { set: 'ion', name: 'calculator-outline' },
        global: true,
        route: 'Utilities',
      },
    ],
  },
  {
    title: 'SUPPORT',
    items: [
      {
        key: 'grievance',
        label: 'Raise Grievance',
        icon: { set: 'mc', name: 'message-alert-outline' },
        featureId: 'FT0100',
        route: 'Grievance',
      },
    ],
  },
  {
    title: 'ACCOUNT',
    items: [
      {
        key: 'tambola',
        label: 'Tambola',
        icon: { set: 'mc', name: 'dice-multiple' },
        featureId: 'FT0099',
        route: 'Tambola',
      },
      {
        key: 'kyc',
        label: 'KYC Link',
        icon: { set: 'ion', name: 'link-outline' },
        featureId: 'FT0038',
        route: 'KycLink',
      },
      {
        key: 'password',
        label: 'Change Password',
        icon: { set: 'ion', name: 'lock-closed-outline' },
        featureId: 'FT0039',
        route: 'ChangePassword',
      },
      {
        key: 'restore',
        label: 'Restore Data',
        icon: { set: 'ion', name: 'sync-outline' },
        featureId: 'FT0040',
        route: 'RestoreData',
      },
      {
        key: 'logout',
        label: 'Logout',
        icon: { set: 'ion', name: 'log-out-outline' },
        logout: true,
      },
    ],
  },
];

interface ProfileDrawerProps {
  visible: boolean;
  onClose: () => void;
  onNavigate: (route: Exclude<keyof AppStackParamList, 'AddDemo' | 'ActivityItems' | 'ActivityForm' | 'FarmerEngagementForm'>) => void;
}

function DrawerIconView({ icon }: { icon: DrawerIcon }) {
  if (icon.set === 'mc') {
    return (
      <MaterialCommunityIcons
        name={icon.name as never}
        size={22}
        color="#0F172A"
      />
    );
  }
  return (
    <Ionicons name={icon.name as never} size={22} color="#0F172A" />
  );
}

export default function ProfileDrawer({
  visible,
  onClose,
  onNavigate,
}: ProfileDrawerProps) {
  const insets = useSafeAreaInsets();
  const { width } = useWindowDimensions();
  const drawerWidth = Math.min(width * 0.89, 430);
  const [mounted, setMounted] = useState(visible);
  const [logoutConfirmOpen, setLogoutConfirmOpen] = useState(false);
  const translateX = useRef(new Animated.Value(drawerWidth)).current;
  const backdropOpacity = useRef(new Animated.Value(0)).current;
  const {
    session,
    permissions,
    permissionLoading,
    permissionError,
    refreshPermissions,
    signOut,
  } = useAuth();

  useEffect(() => {
    if (visible) {
      setMounted(true);
      translateX.setValue(drawerWidth);
      backdropOpacity.setValue(0);
      requestAnimationFrame(() => {
        Animated.parallel([
          Animated.timing(translateX, {
            toValue: 0,
            duration: 250,
            useNativeDriver: true,
          }),
          Animated.timing(backdropOpacity, {
            toValue: 0.46,
            duration: 220,
            useNativeDriver: true,
          }),
        ]).start();
      });
    } else if (mounted) {
      Animated.parallel([
        Animated.timing(translateX, {
          toValue: drawerWidth,
          duration: 220,
          useNativeDriver: true,
        }),
        Animated.timing(backdropOpacity, {
          toValue: 0,
          duration: 180,
          useNativeDriver: true,
        }),
      ]).start(({ finished }) => {
        if (finished) {
          setMounted(false);
        }
      });
    }
  }, [backdropOpacity, drawerWidth, translateX, visible]);

  const granted = (featureId?: string) => {
    if (!featureId) {
      return true;
    }
    return Boolean(
      permissions?.permissions?.some(
        (feature) =>
          feature.featureId === featureId && feature.granted,
      ),
    );
  };

  const visibleSections = SECTIONS.map((section) => ({
    ...section,
    items: section.items.filter((item) =>
      item.logout
        ? true
        : item.global
          ? !permissionLoading && !permissionError
          : !permissionLoading && !permissionError && granted(item.featureId),
    ),
  })).filter((section) => section.items.length > 0);

  const finishLogout = () => {
    setLogoutConfirmOpen(false);
    onClose();
    void signOut();
  };

  const selectItem = (item: DrawerItem) => {
    if (item.logout) {
      setLogoutConfirmOpen(true);
      return;
    }
    if (item.key === 'kyc') {
      onClose();
      void openKycLink();
      return;
    }
    if (item.key === 'tambola') {
      onClose();
      void openTambolaLink();
      return;
    }
    if (item.route) {
      onClose();
      onNavigate(item.route);
    }
  };

  const renderLogout = () => (
    <Pressable
      onPress={() => setLogoutConfirmOpen(true)}
      accessibilityRole="button"
      accessibilityLabel="Logout"
      testID="drawer-logout"
      style={({ pressed }) => [styles.row, pressed ? styles.rowPressed : null]}
    >
      <View style={[styles.rowIcon, styles.logoutIcon]}>
        <Ionicons name="log-out-outline" size={22} color="#D71920" />
      </View>
      <Text allowFontScaling={false} style={[styles.rowLabel, styles.logoutLabel]}>
        Logout
      </Text>
      <Ionicons name="chevron-forward" size={19} color="#94A3B8" />
    </Pressable>
  );

  if (!mounted) {
    return null;
  }

  return (
    <Modal
      visible={mounted}
      transparent
      animationType="none"
      statusBarTranslucent
      onRequestClose={onClose}
    >
      <View style={styles.modalRoot}>
        <Animated.View
          pointerEvents="none"
          style={[
            StyleSheet.absoluteFill,
            styles.backdrop,
            { opacity: backdropOpacity },
          ]}
        />
        <Pressable
          style={StyleSheet.absoluteFill}
          onPress={onClose}
          accessibilityRole="button"
          accessibilityLabel="Close profile menu"
        />

        <Animated.View
          style={[
            styles.drawer,
            {
              width: drawerWidth,
              transform: [{ translateX }],
            },
          ]}
          testID="profile-drawer"
        >
          <View
            style={[
              styles.header,
              { paddingTop: insets.top + 22 },
            ]}
          >
            <View style={styles.logoRing}>
              <Image
                source={LOGO_SOURCE}
                resizeMode="contain"
                style={styles.logo}
                accessibilityLabel="I2V"
              />
            </View>
            <Text allowFontScaling={false} style={styles.displayName}>
              {session?.displayName || session?.username || 'I2V Orbit user'}
            </Text>
            <View style={styles.signedPill}>
              <Text allowFontScaling={false} style={styles.signedText}>
                Signed in
              </Text>
            </View>
          </View>

          <ScrollView
            style={styles.scroll}
            contentContainerStyle={[
              styles.scrollContent,
              { paddingBottom: insets.bottom + 28 },
            ]}
            showsVerticalScrollIndicator
          >
            {permissionLoading ? (
              <View style={styles.permissionState}>
                <Text style={styles.permissionStateText}>
                  Loading your permissionsÃƒÂ¢Ã¢â€šÂ¬Ã‚Â¦
                </Text>
              </View>
            ) : permissionError ? (
              <View style={styles.permissionState}>
                <Text style={styles.permissionErrorText}>
                  {permissionError}
                </Text>
                <Pressable
                  onPress={() => {
                    void refreshPermissions();
                  }}
                  style={styles.retry}
                >
                  <Text style={styles.retryText}>Retry</Text>
                </Pressable>
              </View>
            ) : (
              visibleSections.map((section) => (
                <View key={section.title} style={styles.section}>
                  <Text allowFontScaling={false} style={styles.sectionTitle}>
                    {section.title}
                  </Text>
                  {section.items.map((item) => {
                    const isLogout = Boolean(item.logout);
                    return (
                      <Pressable
                        key={item.key}
                        onPress={() => selectItem(item)}
                        accessibilityRole="button"
                        accessibilityLabel={item.label}
                        testID={item.logout ? 'drawer-logout' : undefined}
                        style={({ pressed }) => [
                          styles.row,
                          pressed ? styles.rowPressed : null,
                        ]}
                      >
                        <View
                          style={[
                            styles.rowIcon,
                            isLogout ? styles.logoutIcon : null,
                          ]}
                        >
                          {isLogout ? (
                            <Ionicons
                              name="log-out-outline"
                              size={22}
                              color="#D71920"
                            />
                          ) : (
                            <DrawerIconView icon={item.icon} />
                          )}
                        </View>
                        <Text
                          allowFontScaling={false}
                          style={[
                            styles.rowLabel,
                            isLogout ? styles.logoutLabel : null,
                          ]}
                        >
                          {item.label}
                        </Text>
                        <Ionicons
                          name="chevron-forward"
                          size={19}
                          color="#94A3B8"
                        />
                      </Pressable>
                    );
                  })}
                  <View style={styles.divider} />
                </View>
              ))
            )}
            {permissionLoading || permissionError ? (
              <View style={styles.section}>{renderLogout()}</View>
            ) : null}
          </ScrollView>
        </Animated.View>

        <Modal
          visible={logoutConfirmOpen}
          transparent
          animationType="fade"
          statusBarTranslucent
          onRequestClose={() => setLogoutConfirmOpen(false)}
        >
          <View style={styles.logoutOverlay} testID="logout-confirm-modal">
            <Pressable
              style={StyleSheet.absoluteFill}
              onPress={() => setLogoutConfirmOpen(false)}
              accessibilityRole="button"
              accessibilityLabel="Cancel logout"
            />
            <View style={styles.logoutCard}>
              <Text style={styles.logoutTitle}>Logout</Text>
              <Text style={styles.logoutMessage}>
                Are you sure you want to logout?
              </Text>
              <View style={styles.logoutActions}>
                <Pressable
                  onPress={() => setLogoutConfirmOpen(false)}
                  testID="logout-cancel"
                  style={styles.logoutCancel}
                >
                  <Text style={styles.logoutCancelText}>Cancel</Text>
                </Pressable>
                <Pressable
                  onPress={finishLogout}
                  testID="logout-confirm"
                  style={styles.logoutConfirm}
                >
                  <Text style={styles.logoutConfirmText}>Logout</Text>
                </Pressable>
              </View>
            </View>
          </View>
        </Modal>
      </View>
    </Modal>
  );
}

const styles = StyleSheet.create({
  modalRoot: {
    flex: 1,
    backgroundColor: 'transparent',
  },
  backdrop: {
    backgroundColor: '#000000',
  },
  drawer: {
    position: 'absolute',
    top: 0,
    right: 0,
    bottom: 0,
    borderTopLeftRadius: 24,
    borderBottomLeftRadius: 24,
    overflow: 'hidden',
    backgroundColor: '#FFFFFF',
  },
  header: {
    alignItems: 'center',
    paddingBottom: 24,
    backgroundColor: '#0F2430',
  },
  logoRing: {
    width: 88,
    height: 88,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 44,
    borderWidth: 5,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  logo: {
    width: 55,
    height: 43,
  },
  displayName: {
    marginTop: 14,
    maxWidth: '88%',
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 21,
    textAlign: 'center',
  },
  signedPill: {
    marginTop: 10,
    paddingHorizontal: 14,
    paddingVertical: 6,
    borderRadius: 16,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 7,
    backgroundColor: 'rgba(255,255,255,0.14)',
  },
  signedText: {
    color: '#DBEAFE',
    fontFamily: fonts.regular,
    fontSize: 13,
  },
  scroll: {
    flex: 1,
    backgroundColor: '#FFFFFF',
  },
  scrollContent: {
    paddingHorizontal: 21,
    paddingTop: 20,
  },
  section: {
    marginBottom: 2,
  },
  sectionTitle: {
    marginTop: 13,
    marginBottom: 9,
    color: '#64748B',
    fontFamily: fonts.bold,
    fontSize: 11,
    letterSpacing: 1.25,
  },
  row: {
    minHeight: 60,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 14,
    paddingVertical: 8,
  },
  rowPressed: {
    opacity: 0.7,
  },
  rowIcon: {
    width: 42,
    height: 42,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 10,
    backgroundColor: '#EEF2F6',
  },
  logoutIcon: {
    backgroundColor: '#FDECEC',
  },
  rowLabel: {
    flex: 1,
    color: '#0F172A',
    fontFamily: fonts.regular,
    fontSize: 16,
  },
  logoutLabel: {
    color: '#D71920',
  },
  divider: {
    height: StyleSheet.hairlineWidth,
    marginTop: 14,
    backgroundColor: '#E2E8F0',
  },
  permissionState: {
    alignItems: 'center',
    paddingVertical: 28,
    gap: 12,
  },
  permissionStateText: {
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 13,
  },
  permissionErrorText: {
    color: '#B3141A',
    fontFamily: fonts.regular,
    fontSize: 13,
    textAlign: 'center',
  },
  retry: {
    paddingHorizontal: 16,
    paddingVertical: 8,
    borderRadius: 8,
    backgroundColor: '#EEF2F6',
  },
  retryText: {
    color: '#1E293B',
    fontFamily: fonts.bold,
    fontSize: 12,
  },
  logoutOverlay: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 24,
    backgroundColor: 'rgba(0,0,0,0.48)',
  },
  logoutCard: {
    width: '100%',
    maxWidth: 320,
    padding: 22,
    borderRadius: 18,
    backgroundColor: '#FFFFFF',
  },
  logoutTitle: {
    color: '#0F172A',
    fontFamily: fonts.bold,
    fontSize: 20,
  },
  logoutMessage: {
    marginTop: 10,
    color: '#475569',
    fontFamily: fonts.regular,
    fontSize: 14,
    lineHeight: 20,
  },
  logoutActions: {
    marginTop: 22,
    flexDirection: 'row',
    justifyContent: 'flex-end',
    gap: 10,
  },
  logoutCancel: {
    minHeight: 40,
    paddingHorizontal: 16,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 8,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  logoutCancelText: {
    color: '#1E293B',
    fontFamily: fonts.bold,
    fontSize: 13,
  },
  logoutConfirm: {
    minHeight: 40,
    paddingHorizontal: 18,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 8,
    backgroundColor: '#D71920',
  },
  logoutConfirmText: {
    color: '#FFFFFF',
    fontFamily: fonts.bold,
    fontSize: 13,
  },
});
