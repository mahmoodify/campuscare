import React from 'react';
import { Text, View } from 'react-native';
import type { IssueType, Priority, ReportStatus } from '@/api/types';
import { ISSUE_META, PRIORITY_META, STATUS_META } from '@/lib/labels';
import type { Tone } from '@/theme/tokens';
import { useTheme } from '@/theme/useTheme';
import { Icon } from './Icon';

export function Badge({ label, icon, tone }: { label: string; icon?: string; tone: Tone }) {
  const { colors, radius, fontSize } = useTheme();
  const t = colors.tones[tone];
  return (
    <View
      accessible
      accessibilityLabel={label}
      style={{ flexDirection: 'row', alignItems: 'center', gap: 4, backgroundColor: t.bg, borderRadius: radius.pill, paddingHorizontal: 10, paddingVertical: 4, alignSelf: 'flex-start' }}
    >
      {icon ? <Icon name={icon} size={14} color={t.fg} /> : null}
      <Text style={{ color: t.fg, fontSize: fontSize.xs, fontWeight: '700' }}>{label}</Text>
    </View>
  );
}

export function StatusBadge({ status }: { status: ReportStatus }) {
  const m = STATUS_META[status];
  return <Badge label={m.label} icon={m.icon} tone={m.tone} />;
}

export function PriorityBadge({ priority }: { priority: Priority }) {
  const m = PRIORITY_META[priority];
  return <Badge label={m.label} icon={m.icon} tone={m.tone} />;
}

export function IssueBadge({ issueType }: { issueType: IssueType }) {
  const m = ISSUE_META[issueType];
  return <Badge label={m.label} icon={m.icon} tone={m.tone} />;
}
