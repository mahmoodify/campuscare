import React from 'react';
import { Text, View } from 'react-native';
import type { Tone } from '@/theme/tokens';
import { useTheme } from '@/theme/useTheme';
import { Card } from './Card';
import { Icon } from './Icon';

export function KpiCard({ label, value, hint, icon, tone = 'brand' }: { label: string; value: string; hint?: string; icon: string; tone?: Tone }) {
  const { colors, spacing, fontSize } = useTheme();
  const t = colors.tones[tone];
  return (
    <Card style={{ flex: 1, minWidth: 150, gap: spacing.sm }}>
      <View style={{ width: 36, height: 36, borderRadius: 18, alignItems: 'center', justifyContent: 'center', backgroundColor: t.bg }}>
        <Icon name={icon} size={20} color={t.fg} />
      </View>
      <Text accessibilityLabel={`${label}: ${value}`} numberOfLines={1} adjustsFontSizeToFit minimumFontScale={0.6} style={{ fontSize: fontSize.xxl, fontWeight: '800', color: colors.text }}>
        {value}
      </Text>
      <Text style={{ fontSize: fontSize.sm, color: colors.textMuted, fontWeight: '600' }}>{label}</Text>
      {hint ? <Text style={{ fontSize: fontSize.xs, color: colors.textMuted }}>{hint}</Text> : null}
    </Card>
  );
}

/** One horizontal bar: a label, a bar filled in proportion to value/max, and the value. */
export function BarRow({ label, value, max, tone = 'brand', suffix }: { label: string; value: number; max: number; tone?: Tone; suffix?: string }) {
  const { colors, radius, spacing, fontSize } = useTheme();
  const t = colors.tones[tone];
  const percent = max <= 0 ? 0 : Math.max(0, Math.min(100, (value / max) * 100));
  return (
    <View accessible accessibilityLabel={`${label}: ${value}${suffix ?? ''}`} style={{ flexDirection: 'row', alignItems: 'center', gap: spacing.md }}>
      <Text style={{ width: 96, color: colors.text, fontSize: fontSize.sm, fontWeight: '600' }} numberOfLines={1}>
        {label}
      </Text>
      <View style={{ flex: 1, height: 14, borderRadius: radius.pill, backgroundColor: colors.surfaceAlt, overflow: 'hidden' }}>
        <View style={{ width: `${percent}%`, height: '100%', borderRadius: radius.pill, backgroundColor: t.fg }} />
      </View>
      <Text style={{ width: 44, textAlign: 'right', color: colors.text, fontSize: fontSize.sm, fontWeight: '800' }}>
        {value}
        {suffix ?? ''}
      </Text>
    </View>
  );
}
