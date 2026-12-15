import React, { useMemo, useState } from 'react';
import { View } from 'react-native';
import { useRouter } from 'expo-router';
import type { Priority, ReportStatus } from '@/api/types';
import { useApi } from '@/auth/AuthContext';
import { Button } from '@/components/Button';
import { ReportCard } from '@/components/ReportCard';
import { Chip, ChipRow } from '@/components/Tiles';
import { EmptyState, ErrorState, Loading } from '@/components/States';
import { Screen } from '@/components/Screen';
import { useQuery } from '@/hooks/useQuery';
import { PRIORITY_META, STATUS_META, STATUS_ORDER } from '@/lib/labels';
import { useTheme } from '@/theme/useTheme';

type StatusFilter = ReportStatus | 'ALL';
type PriorityFilter = Priority | 'ALL';

/** Student: "My reports". Admin: "All reports" with an extra priority filter and the reporter's name. */
export default function ReportsListScreen({ mode }: { mode: 'student' | 'admin' }) {
  const { spacing } = useTheme();
  const router = useRouter();
  const api = useApi();
  const [status, setStatus] = useState<StatusFilter>('ALL');
  const [priority, setPriority] = useState<PriorityFilter>('ALL');

  const reports = useQuery(() => api.listReports({ sort: mode === 'admin' ? '-priority' : '-createdAt', perPage: 100 }), [api, mode]);
  const all = reports.data?.items ?? [];

  const shown = useMemo(() => all.filter((r) => (status === 'ALL' || r.status === status) && (priority === 'ALL' || r.priority === priority)), [all, status, priority]);
  const countFor = (s: StatusFilter) => (s === 'ALL' ? all.length : all.filter((r) => r.status === s).length);

  return (
    <Screen
      tabbed
      title={mode === 'admin' ? 'All reports' : 'My reports'}
      subtitle={mode === 'admin' ? 'Every report on campus, highest priority first' : 'Track the progress of what you reported'}
      refreshing={reports.refreshing}
      onRefresh={() => void reports.reload()}
      right={mode === 'student' ? <Button label="New" icon="add" compact onPress={() => router.push('/report/new')} /> : undefined}
    >
      <View style={{ gap: spacing.sm }}>
        <ChipRow>
          <Chip label="All" selected={status === 'ALL'} count={countFor('ALL')} onPress={() => setStatus('ALL')} />
          {STATUS_ORDER.map((s) => (
            <Chip key={s} label={STATUS_META[s].label} selected={status === s} count={countFor(s)} onPress={() => setStatus(s)} />
          ))}
        </ChipRow>
        {mode === 'admin' ? (
          <ChipRow>
            <Chip label="Any priority" selected={priority === 'ALL'} onPress={() => setPriority('ALL')} />
            {(['HIGH', 'MEDIUM', 'LOW'] as Priority[]).map((p) => (
              <Chip key={p} label={PRIORITY_META[p].label} selected={priority === p} onPress={() => setPriority(p)} />
            ))}
          </ChipRow>
        ) : null}
      </View>

      {reports.loading ? (
        <Loading />
      ) : reports.error ? (
        <ErrorState error={reports.error} onRetry={() => void reports.reload()} />
      ) : shown.length === 0 ? (
        <EmptyState
          icon="document-text-outline"
          title={all.length === 0 ? 'No reports yet' : 'No reports match this filter'}
          message={all.length === 0 && mode === 'student' ? 'Tap New to report a broken or missing item.' : undefined}
          action={all.length === 0 && mode === 'student' ? { label: 'Report an issue', onPress: () => router.push('/report/new') } : undefined}
        />
      ) : (
        <View style={{ gap: spacing.md }}>
          {shown.map((r) => (
            <ReportCard key={r.id} report={r} showOwner={mode === 'admin'} onPress={() => router.push(`/report/${r.id}`)} />
          ))}
        </View>
      )}
    </Screen>
  );
}
