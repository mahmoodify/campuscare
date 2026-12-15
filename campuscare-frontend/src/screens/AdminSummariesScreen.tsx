import React, { useState } from 'react';
import { Text, View } from 'react-native';
import { useApi } from '@/auth/AuthContext';
import { Badge } from '@/components/Badges';
import { Button } from '@/components/Button';
import { Card } from '@/components/Card';
import { Icon } from '@/components/Icon';
import { Banner, EmptyState, ErrorState, Loading } from '@/components/States';
import { Screen } from '@/components/Screen';
import { toApiError, useQuery } from '@/hooks/useQuery';
import { formatDate, formatDateTime } from '@/lib/format';
import { useTheme } from '@/theme/useTheme';

/** FR-10: weekly natural-language summaries of trends and bottlenecks. */
export default function AdminSummariesScreen() {
  const { colors, spacing, fontSize } = useTheme();
  const api = useApi();
  const list = useQuery(() => api.listSummaries(), [api]);
  const [generating, setGenerating] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const generate = async () => {
    setGenerating(true);
    setError(null);
    try {
      await api.generateSummary();
      await list.reload();
    } catch (e) {
      setError(toApiError(e).message);
    } finally {
      setGenerating(false);
    }
  };

  const items = list.data ?? [];

  return (
    <Screen tabbed title="Weekly summaries" subtitle="Trends and bottlenecks written by AI" refreshing={list.refreshing} onRefresh={() => void list.reload()}>
      <Button label="Generate summary for the last 7 days" icon="sparkles-outline" loading={generating} onPress={() => void generate()} />
      {error ? <Banner tone="danger" icon="alert-circle-outline" text={error} /> : null}

      {list.loading ? (
        <Loading />
      ) : list.error ? (
        <ErrorState error={list.error} onRetry={() => void list.reload()} />
      ) : items.length === 0 ? (
        <EmptyState icon="document-text-outline" title="No summaries yet" message="Summaries are created every week. You can also generate one now." />
      ) : (
        items.map((s) => (
          <Card key={s.id} style={{ gap: spacing.sm }}>
            <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: spacing.sm }}>
              <Text style={{ fontSize: fontSize.sm, fontWeight: '700', color: colors.textMuted }}>
                {formatDate(s.weekStart)} to {formatDate(s.weekEnd)}
              </Text>
              <Badge label={s.source === 'AI' ? 'AI written' : 'Template'} icon={s.source === 'AI' ? 'sparkles-outline' : 'document-outline'} tone={s.source === 'AI' ? 'brand' : 'neutral'} />
            </View>
            <Text style={{ fontSize: fontSize.lg, fontWeight: '800', color: colors.text }}>{s.headline}</Text>
            {s.source === 'FALLBACK' ? <Banner tone="warning" icon="cloud-offline-outline" text="The AI service was unavailable, so only the numbers are listed." /> : null}
            <View style={{ gap: spacing.sm }}>
              {s.highlights.map((h, i) => (
                <View key={i} style={{ flexDirection: 'row', gap: spacing.sm }}>
                  <Icon name="ellipse" size={8} color={colors.primary} />
                  <Text style={{ flex: 1, fontSize: fontSize.sm, color: colors.text }}>{h}</Text>
                </View>
              ))}
            </View>
            <View style={{ flexDirection: 'row', gap: spacing.sm, flexWrap: 'wrap', marginTop: spacing.xs }}>
              <Badge label={`${s.totals.reports} reports`} tone="neutral" />
              <Badge label={`${s.totals.resolved} resolved`} tone="success" />
              <Badge label={`${s.totals.open} open`} tone="warning" />
            </View>
            <Text style={{ fontSize: fontSize.xs, color: colors.textMuted }}>Generated {formatDateTime(s.generatedAt)}</Text>
          </Card>
        ))
      )}
    </Screen>
  );
}
