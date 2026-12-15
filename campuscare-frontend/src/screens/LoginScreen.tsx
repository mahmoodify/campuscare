import React, { useEffect, useRef, useState } from 'react';
import {
  Animated,
  KeyboardAvoidingView,
  Platform,
  Pressable,
  ScrollView,
  Text,
  View,
  type ViewStyle,
  useWindowDimensions,
} from 'react-native';
import { LinearGradient } from 'expo-linear-gradient';
import { SafeAreaView } from 'react-native-safe-area-context';
import { Redirect, useRouter } from 'expo-router';
import { useAuth } from '@/auth/AuthContext';
import { Banner } from '@/components/States';
import { BrandLogo } from '@/components/BrandLogo';
import { Button } from '@/components/Button';
import { Icon } from '@/components/Icon';
import { TextField } from '@/components/TextField';
import { toApiError } from '@/hooks/useQuery';
import { DEMO_PASSWORD } from '@/api/mock/seed';
import { homeRoute, ROLE_LABEL } from '@/lib/labels';
import { validateLogin } from '@/lib/validation';
import type { Tone } from '@/theme/tokens';
import { useTheme } from '@/theme/useTheme';

type WebPressableState = { pressed: boolean; hovered?: boolean };

const DEMO_ACCOUNTS: {
  email: string;
  name: string;
  role: 'student' | 'staff' | 'admin';
  icon: string;
  tone: Tone;
}[] = [
  { email: 'student.a@campus.edu', name: 'Aysel Student', role: 'student', icon: 'school-outline', tone: 'brand' },
  { email: 'student.b@campus.edu', name: 'Bakhtiyar Student', role: 'student', icon: 'school-outline', tone: 'brand' },
  { email: 'staff.1@campus.edu', name: 'Farid Maintenance', role: 'staff', icon: 'construct-outline', tone: 'warning' },
  { email: 'admin@campus.edu', name: 'Admin Office', role: 'admin', icon: 'stats-chart-outline', tone: 'info' },
];

const HIGHLIGHTS = [
  { icon: 'flash-outline', title: '3-tap visual reporting', desc: 'Pick building, item, and issue — no typing required.' },
  { icon: 'sparkles-outline', title: 'Smart priority & routing', desc: 'Safety hazards are escalated straight to building staff.' },
  { icon: 'analytics-outline', title: 'Live campus analytics', desc: 'Track inspection speed, resolution times, and weekly summaries.' },
];

export default function LoginScreen() {
  const { colors, spacing, fontSize, radius, shadows } = useTheme();
  const { width } = useWindowDimensions();
  const isWide = width >= 880;

  const { user, api, signIn } = useAuth();
  const router = useRouter();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const fadeAnim = useRef(new Animated.Value(0)).current;
  const slideAnim = useRef(new Animated.Value(18)).current;

  useEffect(() => {
    Animated.parallel([
      Animated.timing(fadeAnim, { toValue: 1, duration: 420, useNativeDriver: Platform.OS !== 'web' }),
      Animated.timing(slideAnim, { toValue: 0, duration: 420, useNativeDriver: Platform.OS !== 'web' }),
    ]).start();
  }, [fadeAnim, slideAnim]);

  if (user) return <Redirect href={homeRoute(user.role)} />;

  const submit = async (e: string = email, p: string = password) => {
    const problems = validateLogin(e, p);
    setErrors(Object.fromEntries(problems.map((x) => [x.field, x.message])));
    setFormError(null);
    if (problems.length > 0) return;
    setBusy(true);
    try {
      const signedIn = await signIn(e.trim(), p);
      router.replace(homeRoute(signedIn.role));
    } catch (error) {
      setFormError(toApiError(error).message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <LinearGradient colors={colors.gradients.hero} start={{ x: 0, y: 0 }} end={{ x: 0, y: 1 }} style={{ flex: 1 }}>

      <SafeAreaView style={{ flex: 1 }}>
        <KeyboardAvoidingView style={{ flex: 1 }} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
          <ScrollView
            contentContainerStyle={{
              flexGrow: 1,
              justifyContent: 'center',
              alignItems: 'center',
              paddingHorizontal: spacing.lg,
              paddingVertical: isWide ? spacing.xxl : spacing.xl,
            }}
            keyboardShouldPersistTaps="handled"
          >
            <Animated.View
              style={{
                width: '100%',
                maxWidth: isWide ? 1020 : 480,
                flexDirection: isWide ? 'row' : 'column',
                alignItems: isWide ? 'center' : 'stretch',
                gap: isWide ? 48 : spacing.xl,
                opacity: fadeAnim,
                transform: [{ translateY: slideAnim }],
              }}
            >
              {/* Brand Hero Section */}
              <View style={{ flex: isWide ? 1.05 : undefined, alignItems: isWide ? 'flex-start' : 'center', gap: spacing.lg }}>
                <View
                  style={{
                    flexDirection: 'row',
                    alignItems: 'center',
                    gap: 8,
                    paddingHorizontal: 12,
                    paddingVertical: 6,
                    borderRadius: radius.pill,
                    backgroundColor: 'rgba(255, 255, 255, 0.14)',
                    borderWidth: 1,
                    borderColor: 'rgba(255, 255, 255, 0.24)',
                  }}
                >
                  <View style={{ width: 8, height: 8, borderRadius: 4, backgroundColor: '#F3B6C3' }} />
                  <Text style={{ color: '#FFFFFF', fontSize: fontSize.xs, fontWeight: '700', letterSpacing: 0.3 }}>
                    {api.mode === 'mock' ? 'Interactive Demo Mode' : 'Live Campus API'}
                  </Text>
                </View>

                <View style={{ alignItems: isWide ? 'flex-start' : 'center', gap: spacing.sm }}>
                  <BrandLogo variant="light" width={isWide ? 310 : 250} />
                  <Text
                    style={{
                      fontSize: fontSize.md,
                      color: 'rgba(255, 255, 255, 0.88)',
                      textAlign: isWide ? 'left' : 'center',
                      marginTop: 4,
                      maxWidth: 380,
                    }}
                  >
                    Report broken or missing campus items in seconds and track every fix in real time.
                  </Text>
                </View>

                {isWide ? (
                  <View style={{ gap: spacing.md, marginTop: spacing.sm, width: '100%' }}>
                    {HIGHLIGHTS.map((h) => (
                      <View
                        key={h.title}
                        style={{
                          flexDirection: 'row',
                          alignItems: 'center',
                          gap: spacing.md,
                          padding: spacing.md,
                          borderRadius: radius.lg,
                          backgroundColor: 'rgba(255, 255, 255, 0.10)',
                          borderWidth: 1,
                          borderColor: 'rgba(255, 255, 255, 0.18)',
                        }}
                      >
                        <View
                          style={{
                            width: 42,
                            height: 42,
                            borderRadius: 12,
                            alignItems: 'center',
                            justifyContent: 'center',
                            backgroundColor: 'rgba(255, 255, 255, 0.16)',
                          }}
                        >
                          <Icon name={h.icon} size={22} color="#FFFFFF" />
                        </View>
                        <View style={{ flex: 1 }}>
                          <Text style={{ color: '#FFFFFF', fontSize: fontSize.sm, fontWeight: '700' }}>{h.title}</Text>
                          <Text style={{ color: 'rgba(255, 255, 255, 0.82)', fontSize: fontSize.xs, marginTop: 2 }}>{h.desc}</Text>
                        </View>
                      </View>
                    ))}
                  </View>
                ) : null}
              </View>

              {/* Elevated Sign-in Card */}
              <View
                style={[
                  {
                    width: '100%',
                    maxWidth: 460,
                    backgroundColor: colors.surface,
                    borderRadius: radius.xl,
                    padding: isWide ? spacing.xl : spacing.lg,
                    gap: spacing.lg,
                    borderWidth: 1,
                    borderColor: 'rgba(255, 255, 255, 0.24)',
                  },
                  shadows.elevated,
                ]}
              >
                <View style={{ gap: 4 }}>
                  <Text style={{ fontSize: fontSize.xl, fontWeight: '800', color: colors.text, letterSpacing: -0.3 }}>
                    Welcome back
                  </Text>
                  <Text style={{ fontSize: fontSize.sm, color: colors.textMuted }}>
                    Sign in with your university credentials to continue.
                  </Text>
                </View>

                {formError ? <Banner tone="danger" icon="alert-circle-outline" text={formError} /> : null}

                <View style={{ gap: spacing.md }}>
                  <TextField
                    label="University email"
                    placeholder="name@campus.edu"
                    value={email}
                    onChangeText={setEmail}
                    icon="mail-outline"
                    keyboardType="email-address"
                    autoComplete="email"
                    error={errors.email}
                    returnKeyType="next"
                  />
                  <TextField
                    label="Password"
                    placeholder="Enter your password"
                    value={password}
                    onChangeText={setPassword}
                    icon="lock-closed-outline"
                    secure
                    autoComplete="password"
                    error={errors.password}
                    returnKeyType="go"
                    onSubmitEditing={() => void submit()}
                  />
                </View>

                <Button label="Sign in" icon="log-in-outline" onPress={() => void submit()} loading={busy} />

                {api.mode === 'mock' ? (
                  <View
                    style={{
                      gap: spacing.sm,
                      paddingTop: spacing.md,
                      borderTopWidth: 1,
                      borderTopColor: colors.border,
                    }}
                  >
                    <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' }}>
                      <Text style={{ fontSize: fontSize.xs, fontWeight: '800', color: colors.text, textTransform: 'uppercase', letterSpacing: 0.6 }}>
                        Quick demo access
                      </Text>
                      <Text style={{ fontSize: fontSize.xs, color: colors.textMuted }}>
                        Pass: {DEMO_PASSWORD}
                      </Text>
                    </View>

                    <View style={{ gap: spacing.sm }}>
                      {DEMO_ACCOUNTS.map((a) => {
                        const tone = colors.tones[a.tone];
                        return (
                          <Pressable
                            key={a.email}
                            onPress={() => {
                              setEmail(a.email);
                              setPassword(DEMO_PASSWORD);
                              void submit(a.email, DEMO_PASSWORD);
                            }}
                            accessibilityRole="button"
                            accessibilityLabel={`Sign in as ${a.name}, ${ROLE_LABEL[a.role]}`}
                            style={(state) => {
                              const { pressed, hovered } = state as WebPressableState;
                              return [
                                {
                                  flexDirection: 'row',
                                  alignItems: 'center',
                                  gap: spacing.md,
                                  padding: spacing.sm + 2,
                                  borderRadius: radius.md,
                                  borderWidth: 1,
                                  borderColor: hovered ? colors.primary : colors.border,
                                  backgroundColor: hovered ? colors.surfaceAlt : colors.surface,
                                  opacity: pressed ? 0.85 : 1,
                                  transform: pressed ? [{ scale: 0.985 }] : hovered ? [{ translateX: 2 }] : undefined,
                                },
                                Platform.OS === 'web'
                                  ? ({ transitionDuration: '140ms', transitionProperty: 'transform, background-color, border-color' } as ViewStyle)
                                  : undefined,
                              ];
                            }}
                          >
                            <View
                              style={{
                                width: 38,
                                height: 38,
                                borderRadius: 12,
                                alignItems: 'center',
                                justifyContent: 'center',
                                backgroundColor: tone.bg,
                              }}
                            >
                              <Icon name={a.icon} size={19} color={tone.fg} />
                            </View>
                            <View style={{ flex: 1 }}>
                              <Text style={{ fontSize: fontSize.sm, fontWeight: '700', color: colors.text }}>{a.name}</Text>
                              <Text style={{ fontSize: fontSize.xs, color: colors.textMuted }}>
                                {ROLE_LABEL[a.role]} · {a.email}
                              </Text>
                            </View>
                            <Icon name="arrow-forward" size={16} color={colors.textMuted} />
                          </Pressable>
                        );
                      })}
                    </View>
                  </View>
                ) : null}
              </View>
            </Animated.View>
          </ScrollView>
        </KeyboardAvoidingView>
      </SafeAreaView>
    </LinearGradient>
  );
}
