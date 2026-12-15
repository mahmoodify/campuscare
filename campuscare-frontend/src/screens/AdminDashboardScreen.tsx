import React from 'react';
import { Text, View } from 'react-native';
import { useRouter } from 'expo-router';
import { useApi } from '@/auth/AuthContext';
import { Button } from '@/components/Button';
import { Card, SectionTitle } from '@/components/Card';
import { Badge } from '@/components/Badges';
import { ReportCard } from '@/components/ReportCard';
import { BarRow, KpiCard } from '@/components/Stats';
import { Banner, ErrorState, Loading } from '@/components/States';
import { Screen } from '@/components/Screen';
import { useQuery } from '@/hooks/useQuery';
import { formatDate, formatDuration } from '@/lib/format';
import { STATUS_META, STATUS_ORDER } from '@/lib/labels';
import { useTheme } from '@/theme/useTheme';

/** FR-08: maintenance performance at a glance. */
export default function AdminDashboardScreen() {
  const { colors, spacing, fontSize } = useTheme();
  const router = useRouter();
  const api = useApi();

  const metrics = useQuery(() => api.getMetrics(), [api]);
  const status = useQuery(() => api.getSystemStatus(), [api]);
  const urgent = useQuery(() => api.listReports({ priority: 'HIGH', sort: '-createdAt', perPage: 100 }), [api]);
  const summaries = useQuery(() => api.listSummaries(), [api]);

  const refreshing = metrics.refreshing || status.refreshing || urgent.refreshing || summaries.refreshing;
  const reloadAll = () => {
    void metrics.reload();
    void status.reload();
    void urgent.reload();
    void summaries.reload();
  };

  const m = metrics.data;
  const openTotal = m ? m.byStatus.PENDING + m.byStatus.IN_PROGRESS : 0;
  const maxBuilding = m ? Math.max(1, ...m.openReportsByBuilding.map((b) => b.open)) : 1;
  const maxStatus = m ? Math.max(1, ...STATUS_ORDER.map((s) => m.byStatus[s])) : 1;
  const openUrgent = (urgent.data?.items ?? []).filter((r) => r.status !== 'RESOLVED');
  const latest = summaries.data?.[0];

  return (
    <Screen tabbed title="Dashboard" subtitle="Maintenance performance" refreshing={refreshing} onRefresh={reloadAll}>
      {status.data?.aiTriage === 'DOWN' ? (
        <Banner tone="warning" icon="cloud-offline-outline" text="AI triage is unavailable. New reports are still accepted and get a default Medium priority." />
      ) : null}

      {metrics.loading ? (
        <Loading />
      ) : metrics.error || !m ? (
        <ErrorState error={metrics.error!} onRetry={() => void metrics.reload()} />
      ) : (
        <>
          <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: spacing.md }}>
            <KpiCard label="Average time to inspect" value={formatDuration(m.averageMinutesToInspect)} icon="search-outline" tone="info" hint="From report to first inspection" />
            <KpiCard label="Average time to resolve" value={formatDuration(m.averageMinutesToResolve)} icon="checkmark-done-outline" tone="success" hint="From report to resolution" />
          </View>
          <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: spacing.md }}>
            <KpiCard label="Open reports" value={String(openTotal)} icon="folder-open-outline" tone="warning" hint="Pending and in progress" />
            <KpiCard label="All reports" value={String(m.totalReports)} icon="documents-outline" tone="brand" />
          </View>

          <Card style={{ gap: spacing.md }}>
            <SectionTitle>Open reports per building</SectionTitle>
            {m.openReportsByBuilding.map((b) => (
              <BarRow key={b.building} label={b.building} value={b.open} max={maxBuilding} tone={b.open === maxBuilding && b.open > 0 ? 'danger' : 'brand'} />
            ))}
            <Text style={{ fontSize: fontSize.xs, color: colors.textMuted }}>The longest bar is the building with the most open work.</Text>
          </Card>

          <Card style={{ gap: spacing.md }}>
            <SectionTitle>Reports by status</SectionTitle>
            {STATUS_ORDER.map((s) => (
              <BarRow key={s} label={STATUS_META[s].label} value={m.byStatus[s]} max={maxStatus} tone={STATUS_META[s].tone === 'neutral' ? 'warning' : STATUS_META[s].tone} />
            ))}
          </Card>
        </>
      )}

      <View style={{ gap: spacing.md }}>
        <SectionTitle onGradient>{`Open high-priority reports (${openUrgent.length})`}</SectionTitle>
        {urgent.loading ? (
          <Loading />
        ) : openUrgent.length === 0 ? (
          <Card>
            <Text style={{ color: colors.textMuted, fontSize: fontSize.sm }}>No open high-priority reports.</Text>
          </Card>
        ) : (
          openUrgent.slice(0, 3).map((r) => <ReportCard key={r.id} report={r} showOwner onPress={() => router.push(`/report/${r.id}`)} />)
        )}
      </View>

      {latest ? (
        <Card style={{ gap: spacing.sm }}>
          <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' }}>
            <SectionTitle>Latest weekly summary</SectionTitle>
            <Badge label={latest.source === 'AI' ? 'AI written' : 'Template'} icon={latest.source === 'AI' ? 'sparkles-outline' : 'document-outline'} tone={latest.source === 'AI' ? 'brand' : 'neutral'} />
          </View>
          <Text style={{ fontSize: fontSize.xs, color: colors.textMuted }}>
            {formatDate(latest.weekStart)} to {formatDate(latest.weekEnd)}
          </Text>
          <Text style={{ fontSize: fontSize.md, color: colors.text, fontWeight: '600' }}>{latest.headline}</Text>
          <Button label="Read summaries" variant="secondary" compact icon="document-text-outline" onPress={() => router.push('/admin/summaries')} />
        </Card>
      ) : null}
    </Screen>
  );
}
