import React from 'react';
import { Platform, Pressable, RefreshControl, ScrollView, Text, View, type ViewStyle } from 'react-native';
import { LinearGradient } from 'expo-linear-gradient';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useRouter } from 'expo-router';
import { useTheme } from '@/theme/useTheme';
import { MAX_CONTENT_WIDTH } from '@/theme/tokens';
import { Icon } from './Icon';

interface ScreenProps {
  title?: string;
  subtitle?: string;
  /** Shows a back arrow (use on screens that are opened from another screen). */
  back?: boolean;
  /** Content on the right side of the header. */
  right?: React.ReactNode;
  children: React.ReactNode;
  /** Pull-to-refresh. */
  refreshing?: boolean;
  onRefresh?: () => void;
  /** Stays at the bottom of the screen (for example a primary action). */
  footer?: React.ReactNode;
  /** true for screens inside the tab bar (the tab bar already handles the bottom edge). */
  tabbed?: boolean;
}

type WebPressableState = { pressed: boolean; hovered?: boolean };

export function Screen({ title, subtitle, back, right, children, refreshing, onRefresh, footer, tabbed = false }: ScreenProps) {
  const { colors, spacing, fontSize, shadows } = useTheme();
  const router = useRouter();

  const goBack = () => {
    if (router.canGoBack()) router.back();
    else router.replace('/');
  };

  return (
    <LinearGradient colors={colors.gradients.background} start={{ x: 0, y: 0 }} end={{ x: 0, y: 1 }} style={{ flex: 1 }}>
      <SafeAreaView edges={tabbed ? ['top'] : ['top', 'bottom']} style={{ flex: 1, backgroundColor: 'transparent' }}>
        {title ? (
          <View
            style={[
              {
                alignItems: 'center',
                backgroundColor: colors.surface,
                borderBottomWidth: 1,
                borderBottomColor: colors.border,
              },
              shadows.card,
            ]}
          >
            <View
              style={{
                width: '100%',
                maxWidth: MAX_CONTENT_WIDTH,
                flexDirection: 'row',
                alignItems: 'center',
                paddingHorizontal: spacing.lg,
                paddingVertical: spacing.md,
                gap: spacing.md,
              }}
            >
              {back ? (
                <Pressable
                  onPress={goBack}
                  accessibilityRole="button"
                  accessibilityLabel="Go back"
                  hitSlop={8}
                  style={(state) => {
                    const { pressed, hovered } = state as WebPressableState;
                    return [
                      {
                        width: 40,
                        height: 40,
                        borderRadius: 12,
                        alignItems: 'center',
                        justifyContent: 'center',
                        backgroundColor: hovered ? colors.surfaceAlt : colors.surface,
                        borderWidth: 1,
                        borderColor: hovered ? colors.primary : colors.border,
                        opacity: pressed ? 0.8 : 1,
                      },
                      Platform.OS === 'web' ? ({ transitionDuration: '140ms' } as ViewStyle) : undefined,
                    ];
                  }}
                >
                  <Icon name="chevron-back" size={22} color={colors.text} />
                </Pressable>
              ) : null}
              <View style={{ flex: 1 }}>
                <Text accessibilityRole="header" style={{ fontSize: fontSize.xl, fontWeight: '800', letterSpacing: -0.3, color: colors.text }} numberOfLines={1}>
                  {title}
                </Text>
                {subtitle ? (
                  <Text style={{ fontSize: fontSize.sm, color: colors.textMuted, marginTop: 2 }} numberOfLines={2}>
                    {subtitle}
                  </Text>
                ) : null}
              </View>
              {right}
            </View>
          </View>
        ) : null}

        <ScrollView
          style={{ flex: 1 }}
          contentContainerStyle={{ alignItems: 'center', paddingHorizontal: spacing.lg, paddingTop: spacing.lg, paddingBottom: spacing.xxl }}
          keyboardShouldPersistTaps="handled"
          refreshControl={onRefresh ? <RefreshControl refreshing={Boolean(refreshing)} onRefresh={onRefresh} tintColor={colors.onGradient} /> : undefined}
        >
          <View style={{ width: '100%', maxWidth: MAX_CONTENT_WIDTH, gap: spacing.lg }}>{children}</View>
        </ScrollView>

        {footer ? (
          <View style={[{ alignItems: 'center', backgroundColor: colors.surface, borderTopWidth: 1, borderTopColor: colors.border }, shadows.card]}>
            <View style={{ width: '100%', maxWidth: MAX_CONTENT_WIDTH, padding: spacing.lg }}>{footer}</View>
          </View>
        ) : null}
      </SafeAreaView>
    </LinearGradient>
  );
}
