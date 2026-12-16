import { Pressable, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { colors, fonts } from '../../constants/theme';
import { useAuth } from '../../hooks/useAuth';

export default function HomeScreen() {
  const { session, signOut } = useAuth();

  if (!session) {
    return null;
  }

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'bottom', 'left', 'right']}>
      <View style={styles.container}>
        <Text style={styles.title}>GroundOps</Text>
        <Text style={styles.subtitle}>Authenticated session</Text>

        <View style={styles.profile}>
          <Text style={styles.displayName}>{session.displayName}</Text>
          <Text style={styles.username}>{session.username}</Text>
          <Text style={styles.role}>Role: {session.role || 'Not assigned'}</Text>
        </View>

        <Pressable
          onPress={() => {
            void signOut();
          }}
          style={({ pressed }) => [
            styles.signOutButton,
            pressed ? styles.signOutButtonPressed : null,
          ]}
          accessibilityRole="button"
          accessibilityLabel="Sign out"
        >
          <Text style={styles.signOutText}>Sign out</Text>
        </Pressable>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: {
    flex: 1,
    backgroundColor: colors.background,
  },
  container: {
    flex: 1,
    paddingHorizontal: 24,
    paddingTop: 32,
    backgroundColor: colors.background,
  },
  title: {
    fontFamily: fonts.bold,
    fontSize: 26,
    color: colors.text,
  },
  subtitle: {
    marginTop: 6,
    fontFamily: fonts.regular,
    fontSize: 14,
    color: colors.placeholder,
  },
  profile: {
    marginTop: 32,
    paddingVertical: 20,
    paddingHorizontal: 18,
    borderWidth: StyleSheet.hairlineWidth,
    borderColor: colors.underline,
    borderRadius: 10,
  },
  displayName: {
    fontFamily: fonts.bold,
    fontSize: 20,
    color: colors.text,
  },
  username: {
    marginTop: 4,
    fontFamily: fonts.regular,
    fontSize: 14,
    color: colors.placeholder,
  },
  role: {
    marginTop: 12,
    fontFamily: fonts.regular,
    fontSize: 14,
    color: colors.text,
  },
  signOutButton: {
    marginTop: 24,
    height: 48,
    borderRadius: 8,
    backgroundColor: colors.red,
    alignItems: 'center',
    justifyContent: 'center',
  },
  signOutButtonPressed: {
    backgroundColor: colors.redPressed,
  },
  signOutText: {
    color: colors.white,
    fontFamily: fonts.bold,
    fontSize: 16,
  },
});
