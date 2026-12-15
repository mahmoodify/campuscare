import React from 'react';
import { Text, View } from 'react-native';
import { useTheme } from '@/theme/useTheme';
import { Icon } from './Icon';

export interface TimelineStep {
  title: string;
  /** Formatted date and time, or null when the step has not happened yet. */
  time: string | null;
  /** Extra line, for example the elapsed time (FR-05, FR-06). */
  detail?: string;
  done: boolean;
}

export function Timeline({ steps }: { steps: TimelineStep[] }) {
  const { colors, spacing, fontSize } = useTheme();
  const firstTodo = steps.findIndex((s) => !s.done);
  return (
    <View>
      {steps.map((step, i) => {
        const current = i === firstTodo;
        const last = i === steps.length - 1;
        const dotColor = step.done ? colors.tones.success.fg : current ? colors.primary : colors.border;
        return (
          <View key={step.title} style={{ flexDirection: 'row', gap: spacing.md }} accessible accessibilityLabel={`${step.title}: ${step.time ?? 'not yet'}${step.detail ? `, ${step.detail}` : ''}`}>
            <View style={{ alignItems: 'center', width: 24 }}>
              <Icon name={step.done ? 'checkmark-circle' : current ? 'radio-button-on' : 'ellipse-outline'} size={24} color={dotColor} />
              {!last ? <View style={{ flex: 1, width: 2, minHeight: 22, backgroundColor: step.done ? colors.tones.success.fg : colors.border }} /> : null}
            </View>
            <View style={{ flex: 1, paddingBottom: last ? 0 : spacing.lg }}>
              <Text style={{ fontSize: fontSize.md, fontWeight: '700', color: step.done || current ? colors.text : colors.textMuted }}>{step.title}</Text>
              <Text style={{ fontSize: fontSize.sm, color: colors.textMuted }}>{step.time ?? 'Waiting'}</Text>
              {step.detail ? <Text style={{ fontSize: fontSize.sm, color: colors.tones.brand.fg, fontWeight: '700', marginTop: 2 }}>{step.detail}</Text> : null}
            </View>
          </View>
        );
      })}
    </View>
  );
}
