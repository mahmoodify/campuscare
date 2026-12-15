import React, { useEffect, useState } from 'react';
import { Text, View } from 'react-native';
import { useLocalSearchParams, useRouter } from 'expo-router';
import type { Report } from '@/api/types';
import { useApi, useUser } from '@/auth/AuthContext';
import { IssueBadge, PriorityBadge, StatusBadge } from '@/components/Badges';
import { Button } from '@/components/Button';
import { Card, SectionTitle } from '@/components/Card';
import { Icon } from '@/components/Icon';
import { Screen } from '@/components/Screen';
import { Banner, ErrorState, Loading } from '@/components/States';
import { Timeline, type TimelineStep } from '@/components/Timeline';
import { toApiError, useQuery } from '@/hooks/useQuery';
import { confirm } from '@/lib/confirm';
import { formatDateTime, formatDuration } from '@/lib/format';
import { ISSUE_META, NEXT_STEP, PRIORITY_META, itemIcon } from '@/lib/labels';
import { useNotificationsState } from '@/notifications/NotificationsContext';
import { useTheme } from '@/theme/useTheme';

export default function ReportDetailScreen() {
  const { colors, spacing, fontSize } = useTheme();
  const router = useRouter();
  const api = useApi();
  const user = useUser();
  const { refresh } = useNotificationsState();
  const params = useLocalSearchParams<{ id: string }>();
  const id = Array.isArray(params.id) ? params.id[0] : params.id;

  const query = useQuery(() => api.getReport(String(id)), [api, id]);
  const [report, setReport] = useState<Report | null>(null);
  const [busy, setBusy] = useState<'status' | 'delete' | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  useEffect(() => {
    if (query.data) setReport(query.data);
  }, [query.data]);

  if (query.loading && !report) {
    return (
      <Screen back title="Report">
        <Loading />
      </Screen>
    );
  }
  if (!report) {
    return (
      <Screen back title="Report">
        <ErrorState error={query.error ?? toApiError(new Error('Report not found.'))} onRetry={() => void query.reload()} />
      </Screen>
    );
  }

  const item = report.inventoryItem;
  const tone = colors.tones[PRIORITY_META[report.priority].tone];
  const step = NEXT_STEP[report.status];

  const canWorkOnStatus = (user.role === 'staff' && report.assignedTo === user.id) || user.role === 'admin';
  const canEdit = user.role === 'admin' || (user.role === 'student' && report.ownerId === user.id && report.status === 'PENDING');
  const canDelete = canEdit;

  const timeline: TimelineStep[] = [
    { title: 'Reported', time: formatDateTime(report.createdAt), done: true },
    {
      title: 'Inspection started',
      time: report.inspectedAt ? formatDateTime(report.inspectedAt) : null,
      detail: report.minutesToInspect !== null ? `${formatDuration(report.minutesToInspect)} after the report` : undefined,
      done: report.inspectedAt !== null,
    },
    {
      title: 'Resolved',
      time: report.resolvedAt ? formatDateTime(report.resolvedAt) : null,
      detail: report.minutesToResolve !== null ? `${formatDuration(report.minutesToResolve)} after the report` : undefined,
      done: report.resolvedAt !== null,
    },
  ];

  const advance = async () => {
    if (!step) return;
    if (step.status === 'RESOLVED') {
      const ok = await confirm('Mark as resolved?', 'The repair time will be recorded and the reporter will be notified.', 'Resolve');
      if (!ok) return;
    }
    setBusy('status');
    setActionError(null);
    try {
      setReport(await api.updateStatus(report.id, step.status));
      void refresh();
    } catch (e) {
      setActionError(toApiError(e).message);
    } finally {
      setBusy(null);
    }
  };

  const remove = async () => {
    const ok = await confirm(user.role === 'admin' ? 'Delete this report?' : 'Withdraw this report?', 'This cannot be undone.', user.role === 'admin' ? 'Delete' : 'Withdraw', true);
    if (!ok) return;
    setBusy('delete');
    setActionError(null);
    try {
      await api.deleteReport(report.id);
      if (router.canGoBack()) router.back();
      else router.replace('/');
    } catch (e) {
      setActionError(toApiError(e).message);
      setBusy(null);
    }
  };

  const row = (label: string, value: string) => (
    <View style={{ flexDirection: 'row', justifyContent: 'space-between', gap: spacing.md }}>
      <Text style={{ fontSize: fontSize.sm, color: colors.textMuted, flexShrink: 0 }}>{label}</Text>
      <Text style={{ fontSize: fontSize.sm, color: colors.text, fontWeight: '700', flexShrink: 1, textAlign: 'right' }}>{value}</Text>
    </View>
  );

  return (
    <Screen back title="Report" subtitle={report.id} refreshing={query.refreshing} onRefresh={() => void query.reload()}>
      <Card style={{ gap: spacing.md }}>
        <View style={{ flexDirection: 'row', gap: spacing.md, alignItems: 'center' }}>
          <View style={{ width: 60, height: 60, borderRadius: 30, alignItems: 'center', justifyContent: 'center', backgroundColor: tone.bg }}>
            <Icon name={itemIcon(item)} size={30} color={tone.fg} />
          </View>
          <View style={{ flex: 1 }}>
            <Text style={{ fontSize: fontSize.lg, fontWeight: '800', color: colors.text }}>{item.name}</Text>
            <Text style={{ fontSize: fontSize.sm, color: colors.textMuted }}>
              {item.building} - {item.location}
            </Text>
          </View>
        </View>
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm }}>
          <StatusBadge status={report.status} />
          <PriorityBadge priority={report.priority} />
          <IssueBadge issueType={report.issueType} />
        </View>
      </Card>

      {item.safetyCritical ? <Banner tone="danger" icon="warning-outline" text="This is a safety-critical item, so maintenance handles it first." /> : null}
      {report.aiTriaged ? (
        <Banner tone="info" icon="sparkles-outline" text={`Priority ${report.priority.toLowerCase()} was set automatically by AI triage.`} />
      ) : (
        <Banner tone="warning" icon="cloud-offline-outline" text="AI triage was unavailable when this was reported, so the default medium priority was used (FR-11)." />
      )}

      <Card style={{ gap: spacing.md }}>
        <SectionTitle>Progress</SectionTitle>
        <Timeline steps={timeline} />
      </Card>

      <Card style={{ gap: spacing.sm }}>
        <SectionTitle>Details</SectionTitle>
        {row('Problem', `${ISSUE_META[report.issueType].label}: ${ISSUE_META[report.issueType].help.toLowerCase()}`)}
        {row('Reported by', report.ownerName)}
        {row('Assigned to', report.assignedToName ?? 'Not assigned yet')}
        {report.comment ? (
          <View style={{ gap: 4, marginTop: spacing.xs }}>
            <Text style={{ fontSize: fontSize.sm, color: colors.textMuted }}>Note</Text>
            <Text style={{ fontSize: fontSize.md, color: colors.text }}>{report.comment}</Text>
          </View>
        ) : null}
      </Card>

      {actionError ? <Banner tone="danger" icon="alert-circle-outline" text={actionError} /> : null}

      <View style={{ gap: spacing.sm }}>
        {canWorkOnStatus && step ? <Button label={step.label} icon={step.icon} loading={busy === 'status'} onPress={() => void advance()} /> : null}
        {canEdit ? <Button label="Edit report" icon="create-outline" variant="secondary" onPress={() => router.push(`/report/${report.id}/edit`)} /> : null}
        {canDelete ? <Button label={user.role === 'admin' ? 'Delete report' : 'Withdraw report'} icon="trash-outline" variant="danger" loading={busy === 'delete'} onPress={() => void remove()} /> : null}
        {user.role === 'student' && report.status !== 'PENDING' ? (
          <Text style={{ fontSize: fontSize.xs, color: colors.textMuted, textAlign: 'center' }}>Reports can only be edited or withdrawn while they are pending.</Text>
        ) : null}
      </View>
    </Screen>
  );
}
