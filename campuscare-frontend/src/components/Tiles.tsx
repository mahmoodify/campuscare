import React from 'react';
import { Pressable, ScrollView, Text, View, useWindowDimensions } from 'react-native';
import { useTheme } from '@/theme/useTheme';
import type { Tone } from '@/theme/tokens';
import { Icon } from './Icon';

/** Big, icon-first button used to pick a building, an item or the kind of problem (FR-01). */
export function IconTile({
  icon,
  label,
  sublabel,
  selected,
  onPress,
  tone = 'brand',
  large = false,
}: {
  icon: string;
  label: string;
  sublabel?: string;
  selected: boolean;
  onPress: () => void;
  tone?: Tone;
  large?: boolean;
}) {
  const { colors, radius, fontSize, spacing } = useTheme();
  const t = colors.tones[tone];
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="radio"
      accessibilityState={{ selected }}
      accessibilityLabel={sublabel ? `${label}, ${sublabel}` : label}
      style={({ pressed }) => ({
        flex: 1,
        alignItems: 'center',
        justifyContent: 'center',
        gap: spacing.sm,
        paddingVertical: large ? spacing.xl : spacing.lg,
        paddingHorizontal: spacing.sm,
        borderRadius: radius.lg,
        borderWidth: 2,
        borderColor: selected ? colors.primary : colors.border,
        backgroundColor: selected ? colors.tones.brand.bg : colors.surface,
        opacity: pressed ? 0.85 : 1,
        minHeight: large ? 132 : 116,
      })}
    >
      <View style={{ width: large ? 64 : 52, height: large ? 64 : 52, borderRadius: 32, alignItems: 'center', justifyContent: 'center', backgroundColor: selected ? colors.primary : t.bg }}>
        <Icon name={icon} size={large ? 32 : 26} color={selected ? colors.onPrimary : t.fg} />
      </View>
      <Text style={{ color: colors.text, fontSize: fontSize.sm, fontWeight: '800', textAlign: 'center' }} numberOfLines={2}>
        {label}
      </Text>
      {sublabel ? (
        <Text style={{ color: colors.textMuted, fontSize: fontSize.xs, textAlign: 'center' }} numberOfLines={2}>
          {sublabel}
        </Text>
      ) : null}
      {selected ? (
        <View style={{ position: 'absolute', top: 8, right: 8 }}>
          <Icon name="checkmark-circle" size={22} color={colors.primary} />
        </View>
      ) : null}
    </Pressable>
  );
}

/** Lays tiles out in 2 columns on phones and 3 on wide screens. */
export function TileGrid({ children }: { children: React.ReactNode }) {
  const { width } = useWindowDimensions();
  const { spacing } = useTheme();
  const columns = width >= 600 ? 3 : 2;
  const items = React.Children.toArray(children);
  const rows: React.ReactNode[][] = [];
  for (let i = 0; i < items.length; i += columns) rows.push(items.slice(i, i + columns));
  return (
    <View style={{ gap: spacing.md }} accessibilityRole="radiogroup">
      {rows.map((row, r) => (
        <View key={r} style={{ flexDirection: 'row', gap: spacing.md }}>
          {row}
          {row.length < columns
            ? Array.from({ length: columns - row.length }).map((_, k) => <View key={`pad-${k}`} style={{ flex: 1 }} />)
            : null}
        </View>
      ))}
    </View>
  );
}

export function Chip({ label, selected, onPress, count }: { label: string; selected: boolean; onPress: () => void; count?: number }) {
  const { colors, radius, fontSize } = useTheme();
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityState={{ selected }}
      style={{
        flexDirection: 'row',
        alignItems: 'center',
        gap: 6,
        paddingHorizontal: 14,
        minHeight: 38,
        borderRadius: radius.pill,
        borderWidth: 1,
        borderColor: selected ? colors.primary : colors.border,
        backgroundColor: selected ? colors.primary : colors.surface,
      }}
    >
      <Text style={{ color: selected ? colors.onPrimary : colors.text, fontSize: fontSize.sm, fontWeight: '700' }}>{label}</Text>
      {count !== undefined ? (
        <Text style={{ color: selected ? colors.onPrimary : colors.textMuted, fontSize: fontSize.xs, fontWeight: '700' }}>{count}</Text>
      ) : null}
    </Pressable>
  );
}

/** Horizontally scrolling row of filter chips. */
export function ChipRow({ children }: { children: React.ReactNode }) {
  const { spacing } = useTheme();
  return (
    <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ gap: spacing.sm, paddingVertical: 2 }}>
      {children}
    </ScrollView>
  );
}
