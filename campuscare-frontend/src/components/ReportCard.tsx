import React from 'react';
import { Text, View } from 'react-native';
import type { Report } from '@/api/types';
import { timeAgo } from '@/lib/format';
import { ISSUE_META, PRIORITY_META, itemIcon } from '@/lib/labels';
import { useTheme } from '@/theme/useTheme';
import { IssueBadge, PriorityBadge, StatusBadge } from './Badges';
import { Card } from './Card';
import { Icon } from './Icon';

export function ReportCard({ report, onPress, showOwner = false, footer }: { report: Report; onPress: () => void; showOwner?: boolean; footer?: React.ReactNode }) {
  const { colors, spacing, fontSize } = useTheme();
  const tone = colors.tones[PRIORITY_META[report.priority].tone];
  const item = report.inventoryItem;
  return (
    <Card
      onPress={onPress}
      accessibilityLabel={`${item.name}, ${ISSUE_META[report.issueType].label}, ${report.status.toLowerCase().replace('_', ' ')}, ${PRIORITY_META[report.priority].label}`}
    >
      <View style={{ flexDirection: 'row', gap: spacing.md, alignItems: 'center' }}>
        <View style={{ width: 48, height: 48, borderRadius: 24, alignItems: 'center', justifyContent: 'center', backgroundColor: tone.bg }}>
          <Icon name={itemIcon(item)} size={24} color={tone.fg} />
        </View>
        <View style={{ flex: 1, gap: 4 }}>
          <Text style={{ fontSize: fontSize.md, fontWeight: '800', color: colors.text }} numberOfLines={1}>
            {item.name}
          </Text>
          <Text style={{ fontSize: fontSize.sm, color: colors.textMuted }} numberOfLines={1}>
            {item.building} - {item.location}
          </Text>
          <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 6, marginTop: 2 }}>
            <StatusBadge status={report.status} />
            <PriorityBadge priority={report.priority} />
            <IssueBadge issueType={report.issueType} />
          </View>
          <Text style={{ fontSize: fontSize.xs, color: colors.textMuted, marginTop: 2 }}>
            {showOwner ? `${report.ownerName} - ` : ''}
            {timeAgo(report.createdAt)}
          </Text>
        </View>
        <Icon name="chevron-forward" size={20} color={colors.textMuted} />
      </View>
      {footer ? <View style={{ marginTop: spacing.md }}>{footer}</View> : null}
    </Card>
  );
}
