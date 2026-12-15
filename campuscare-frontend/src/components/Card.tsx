import React from 'react';
import { Platform, Pressable, Text, View, type StyleProp, type ViewStyle } from 'react-native';
import { useTheme } from '@/theme/useTheme';

interface CardProps {
  children: React.ReactNode;
  onPress?: () => void;
  accessibilityLabel?: string;
  elevated?: boolean;
  style?: StyleProp<ViewStyle>;
}

type WebPressableState = { pressed: boolean; hovered?: boolean };

export function Card({ children, onPress, accessibilityLabel, elevated = false, style }: CardProps) {
  const { colors, radius, spacing, shadows } = useTheme();
  const base: ViewStyle = {
    backgroundColor: colors.surface,
    borderRadius: radius.lg,
    borderWidth: 1,
    borderColor: colors.border,
    padding: spacing.lg,
    ...(elevated ? shadows.elevated : shadows.card),
  };
  if (!onPress) return <View style={[base, style]}>{children}</View>;
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel={accessibilityLabel}
      style={(state) => {
        const { pressed, hovered } = state as WebPressableState;
        return [
          base,
          Platform.OS === 'web' ? ({ transitionDuration: '160ms', transitionProperty: 'transform, box-shadow, border-color' } as ViewStyle) : undefined,
          hovered ? [shadows.elevated, { borderColor: colors.primary, transform: [{ translateY: -2 }] }] : undefined,
          pressed ? { opacity: 0.92, transform: [{ scale: 0.985 }] } : undefined,
          style,
        ];
      }}
    >
      {children}
    </Pressable>
  );
}

export function SectionTitle({ children, right, onGradient = false }: { children: string; right?: React.ReactNode; onGradient?: boolean }) {
  const { colors, fontSize } = useTheme();
  return (
    <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 12 }}>
      <Text
        accessibilityRole="header"
        style={{
          fontSize: fontSize.md,
          fontWeight: '800',
          letterSpacing: -0.2,
          color: onGradient ? colors.onGradient : colors.text,
        }}
      >
        {children}
      </Text>
      {right}
    </View>
  );
}
