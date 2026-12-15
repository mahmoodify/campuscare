import React from 'react';
import { ActivityIndicator, Text, View } from 'react-native';
import { LinearGradient } from 'expo-linear-gradient';
import type { ApiError } from '@/api/types';
import type { Tone } from '@/theme/tokens';
import { useTheme } from '@/theme/useTheme';
import { BrandLogo } from './BrandLogo';
import { Button } from './Button';
import { Icon } from './Icon';

export function Loading({ label = 'Loading...', splash = false }: { label?: string; splash?: boolean }) {
  const { colors, spacing, fontSize, radius, shadows } = useTheme();

  if (splash) {
    return (
      <LinearGradient
        colors={colors.gradients.background}
        start={{ x: 0, y: 0 }}
        end={{ x: 0, y: 1 }}
        style={{ flex: 1, alignItems: 'center', justifyContent: 'center', padding: spacing.xxl, gap: spacing.lg }}
      >
        <BrandLogo variant="light" width={230} />
        <ActivityIndicator size="large" color={colors.onGradient} />
        <Text accessibilityRole="progressbar" accessibilityLabel={label} style={{ color: colors.onGradientMuted, fontSize: fontSize.sm, fontWeight: '600' }}>
          {label}
        </Text>
      </LinearGradient>
    );
  }

  return (
    <View
      accessibilityRole="progressbar"
      accessibilityLabel={label}
      style={[
        {
          alignItems: 'center',
          justifyContent: 'center',
          padding: spacing.xl,
          gap: spacing.md,
          backgroundColor: colors.surface,
          borderRadius: radius.lg,
          borderWidth: 1,
          borderColor: colors.border,
        },
        shadows.card,
      ]}
    >
      <ActivityIndicator size="large" color={colors.primary} />
      <Text style={{ color: colors.textMuted, fontSize: fontSize.sm }}>{label}</Text>
    </View>
  );
}

export function EmptyState({ icon, title, message, action }: { icon: string; title: string; message?: string; action?: { label: string; onPress: () => void } }) {
  const { colors, spacing, fontSize, radius, shadows } = useTheme();
  return (
    <View
      style={[
        {
          alignItems: 'center',
          padding: spacing.xl,
          gap: spacing.sm,
          backgroundColor: colors.surface,
          borderRadius: radius.lg,
          borderWidth: 1,
          borderColor: colors.border,
        },
        shadows.card,
      ]}
    >
      <View style={{ width: 72, height: 72, borderRadius: 36, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.surfaceAlt }}>
        <Icon name={icon} size={34} color={colors.primary} />
      </View>
      <Text style={{ fontSize: fontSize.lg, fontWeight: '800', color: colors.text, textAlign: 'center' }}>{title}</Text>
      {message ? <Text style={{ fontSize: fontSize.sm, color: colors.textMuted, textAlign: 'center' }}>{message}</Text> : null}
      {action ? (
        <View style={{ marginTop: spacing.sm }}>
          <Button label={action.label} onPress={action.onPress} compact />
        </View>
      ) : null}
    </View>
  );
}

export function ErrorState({ error, onRetry }: { error: ApiError; onRetry?: () => void }) {
  const offline = error.status === 0;
  return (
    <EmptyState
      icon={offline ? 'cloud-offline-outline' : error.status === 404 ? 'warning-outline' : 'warning-outline'}
      title={offline ? 'Cannot connect' : error.status === 404 ? 'Not found' : 'Something went wrong'}
      message={error.message}
      action={onRetry ? { label: 'Try again', onPress: onRetry } : undefined}
    />
  );
}

export function Banner({ tone, text, icon }: { tone: Tone; text: string; icon?: string }) {
  const { colors, radius, spacing, fontSize } = useTheme();
  const t = colors.tones[tone];
  return (
    <View
      accessibilityRole="alert"
      style={{ flexDirection: 'row', alignItems: 'flex-start', gap: spacing.sm, backgroundColor: t.bg, borderRadius: radius.md, padding: spacing.md }}
    >
      {icon ? <Icon name={icon} size={20} color={t.fg} /> : null}
      <Text style={{ flex: 1, color: t.fg, fontSize: fontSize.sm, fontWeight: '600' }}>{text}</Text>
    </View>
  );
}
