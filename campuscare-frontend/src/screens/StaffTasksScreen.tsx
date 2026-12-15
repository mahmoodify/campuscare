import React, { useState } from 'react';
import { Text, View } from 'react-native';
import { useRouter } from 'expo-router';
import type { Report } from '@/api/types';
import { useApi, useUser } from '@/auth/AuthContext';
import { Button } from '@/components/Button';
import { SectionTitle } from '@/components/Card';
import { ReportCard } from '@/components/ReportCard';
import { Banner, EmptyState, ErrorState, Loading } from '@/components/States';
import { Screen } from '@/components/Screen';
import { Chip, ChipRow } from '@/components/Tiles';
import { toApiError, useQuery } from '@/hooks/useQuery';
import { confirm } from '@/lib/confirm';
import { NEXT_STEP } from '@/lib/labels';
import { useTheme } from '@/theme/useTheme';

/** Staff home: the reports assigned to this person. Safety hazards come first (FR-09). */
export default function StaffTasksScreen() {
  const { colors, spacing, fontSize } = useTheme();
  const router = useRouter();
  const api = useApi();
  const user = useUser();
  const [tab, setTab] = useState<'open' | 'done'>('open');
  const [busyId, setBusyId] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const reports = useQuery(() => api.listReports({ sort: '-priority', perPage: 100 }), [api]);
  const all = reports.data?.items ?? [];
  const open = all.filter((r) => r.status !== 'RESOLVED');
  const done = all.filter((r) => r.status === 'RESOLVED');
  const hazards = open.filter((r) => r.priority === 'HIGH');
  const others = open.filter((r) => r.priority !== 'HIGH');

  const advance = async (report: Report) => {
    const step = NEXT_STEP[report.status];
    if (!step) return;
    if (step.status === 'RESOLVED') {
      const ok = await confirm('Mark as resolved?', `${report.inventoryItem.name} in ${report.inventoryItem.building} will be closed and the repair time recorded.`, 'Resolve');
      if (!ok) return;
    }
    setBusyId(report.id);
    setActionError(null);
    try {
      await api.updateStatus(report.id, step.status);
      await reports.reload();
    } catch (e) {
      setActionError(toApiError(e).message);
    } finally {
      setBusyId(null);
    }
  };

  const card = (r: Report) => {
    const step = NEXT_STEP[r.status];
    return (
      <ReportCard
        key={r.id}
        report={r}
        showOwner
        onPress={() => router.push(`/report/${r.id}`)}
        footer={step ? <Button label={step.label} icon={step.icon} compact loading={busyId === r.id} onPress={() => void advance(r)} /> : undefined}
      />
    );
  };

  return (
    <Screen
      tabbed
      title="My tasks"
      subtitle={user.buildings && user.buildings.length > 0 ? user.buildings.join(', ') : 'Reports assigned to you'}
      refreshing={reports.refreshing}
      onRefresh={() => void reports.reload()}
    >
      <ChipRow>
        <Chip label="Open" selected={tab === 'open'} count={open.length} onPress={() => setTab('open')} />
        <Chip label="Resolved" selected={tab === 'done'} count={done.length} onPress={() => setTab('done')} />
      </ChipRow>

      {actionError ? <Banner tone="danger" icon="alert-circle-outline" text={actionError} /> : null}

      {reports.loading ? (
        <Loading />
      ) : reports.error ? (
        <ErrorState error={reports.error} onRetry={() => void reports.reload()} />
      ) : tab === 'open' ? (
        open.length === 0 ? (
          <EmptyState icon="checkmark-done-outline" title="All caught up" message="No open reports are assigned to you right now." />
        ) : (
          <View style={{ gap: spacing.lg }}>
            {hazards.length > 0 ? (
              <View style={{ gap: spacing.md }}>
                <Banner tone="danger" icon="warning-outline" text={`${hazards.length} high-priority report${hazards.length === 1 ? '' : 's'}. Safety hazards are listed first.`} />
                {hazards.map(card)}
              </View>
            ) : null}
            {others.length > 0 ? (
              <View style={{ gap: spacing.md }}>
                {hazards.length > 0 ? <SectionTitle onGradient>Other open reports</SectionTitle> : null}
                {others.map(card)}
              </View>
            ) : null}
          </View>
        )
      ) : done.length === 0 ? (
        <EmptyState icon="time-outline" title="Nothing resolved yet" />
      ) : (
        <View style={{ gap: spacing.md }}>{done.map(card)}</View>
      )}
      <Text style={{ fontSize: fontSize.xs, color: colors.onGradientMuted, textAlign: 'center' }}>Pull down to refresh</Text>
    </Screen>
  );
}
