import React from 'react';
import { ActivityIndicator, Platform, Pressable, Text, View, type ViewStyle } from 'react-native';
import { LinearGradient } from 'expo-linear-gradient';
import { useTheme } from '@/theme/useTheme';
import { Icon } from './Icon';

type Variant = 'primary' | 'secondary' | 'danger' | 'ghost';

interface ButtonProps {
  label: string;
  onPress: () => void;
  variant?: Variant;
  icon?: string;
  loading?: boolean;
  disabled?: boolean;
  /** Smaller button for use inside cards. */
  compact?: boolean;
}

type WebPressableState = { pressed: boolean; hovered?: boolean };

export function Button({ label, onPress, variant = 'primary', icon, loading = false, disabled = false, compact = false }: ButtonProps) {
  const { colors, radius, fontSize, spacing, shadows } = useTheme();
  const inactive = disabled || loading;

  const palette = {
    primary: { bg: colors.primary, fg: colors.onPrimary, border: 'transparent' },
    secondary: { bg: colors.surface, fg: colors.text, border: colors.border },
    danger: { bg: colors.tones.danger.bg, fg: colors.tones.danger.fg, border: colors.tones.danger.fg },
    ghost: { bg: 'transparent', fg: colors.primary, border: 'transparent' },
  }[variant];

  const minHeight = compact ? 40 : 52;
  const paddingHorizontal = compact ? spacing.md : spacing.lg;

  const content = loading ? (
    <ActivityIndicator color={palette.fg} />
  ) : (
    <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: spacing.sm }}>
      {icon ? <Icon name={icon} size={compact ? 18 : 20} color={palette.fg} /> : null}
      <Text style={{ color: palette.fg, fontSize: compact ? fontSize.sm : fontSize.md, fontWeight: '700', letterSpacing: 0.1 }}>
        {label}
      </Text>
    </View>
  );

  if (variant === 'primary') {
    return (
      <Pressable
        onPress={inactive ? undefined : onPress}
        accessibilityRole="button"
        accessibilityLabel={label}
        accessibilityState={{ disabled: inactive, busy: loading }}
        style={(state) => {
          const { pressed, hovered } = state as WebPressableState;
          return [
            {
              borderRadius: radius.md,
              overflow: 'hidden',
              opacity: inactive ? 0.55 : pressed ? 0.92 : 1,
              transform: pressed ? [{ scale: 0.98 }] : hovered && !inactive ? [{ translateY: -1 }] : undefined,
            },
            !inactive ? shadows.glow : undefined,
            Platform.OS === 'web' ? ({ transitionDuration: '150ms', transitionProperty: 'transform, opacity, box-shadow' } as ViewStyle) : undefined,
          ];
        }}
      >
        <LinearGradient
          colors={colors.gradients.primary}
          start={{ x: 0, y: 0 }}
          end={{ x: 1, y: 1 }}
          style={{
            minHeight,
            paddingHorizontal,
            alignItems: 'center',
            justifyContent: 'center',
          }}
        >
          {content}
        </LinearGradient>
      </Pressable>
    );
  }

  return (
    <Pressable
      onPress={inactive ? undefined : onPress}
      accessibilityRole="button"
      accessibilityLabel={label}
      accessibilityState={{ disabled: inactive, busy: loading }}
      style={(state) => {
        const { pressed, hovered } = state as WebPressableState;
        return [
          {
            minHeight,
            paddingHorizontal,
            borderRadius: radius.md,
            backgroundColor: hovered && !inactive && variant === 'secondary' ? colors.surfaceAlt : palette.bg,
            borderWidth: 1,
            borderColor: hovered && !inactive && variant === 'secondary' ? colors.primary : palette.border,
            alignItems: 'center',
            justifyContent: 'center',
            flexDirection: 'row',
            gap: spacing.sm,
            opacity: inactive ? 0.55 : pressed ? 0.85 : 1,
            transform: pressed ? [{ scale: 0.98 }] : undefined,
          },
          Platform.OS === 'web' ? ({ transitionDuration: '150ms', transitionProperty: 'transform, background-color, border-color' } as ViewStyle) : undefined,
        ];
      }}
    >
      {content}
    </Pressable>
  );
}
