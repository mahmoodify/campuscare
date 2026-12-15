import React from 'react';
import { Pressable, Text, View } from 'react-native';
import { useRouter } from 'expo-router';
import type { AppNotification } from '@/api/types';
import { useApi, useUser } from '@/auth/AuthContext';
import { Button } from '@/components/Button';
import { Icon } from '@/components/Icon';
import { EmptyState, ErrorState, Loading } from '@/components/States';
import { Screen } from '@/components/Screen';
import { useQuery } from '@/hooks/useQuery';
import { timeAgo } from '@/lib/format';
import { useNotificationsState } from '@/notifications/NotificationsContext';
import { useTheme } from '@/theme/useTheme';

/** Alerts: staff see newly routed reports (FR-07), students see status updates on their reports. */
export default function NotificationsScreen() {
  const { colors, spacing, fontSize, radius } = useTheme();
  const router = useRouter();
  const api = useApi();
  const user = useUser();
  const { refresh } = useNotificationsState();
  const list = useQuery(() => api.listNotifications(), [api]);
  const items = list.data ?? [];
  const unread = items.filter((n) => !n.read).length;

  const open = async (n: AppNotification) => {
    if (!n.read) {
      try {
        await api.markNotificationRead(n.id);
      } catch {
        // opening the report still works
      }
      void list.reload();
      void refresh();
    }
    if (n.reportId) router.push(`/report/${n.reportId}`);
  };

  const markAll = async () => {
    await api.markAllNotificationsRead();
    await list.reload();
    await refresh();
  };

  return (
    <Screen
      tabbed
      title="Alerts"
      subtitle={user.role === 'staff' ? 'New reports routed to you' : 'Updates on your reports'}
      refreshing={list.refreshing}
      onRefresh={() => void list.reload()}
      right={unread > 0 ? <Button label="Mark all read" variant="secondary" compact onPress={() => void markAll()} /> : undefined}
    >
      {list.loading ? (
        <Loading />
      ) : list.error ? (
        <ErrorState error={list.error} onRetry={() => void list.reload()} />
      ) : items.length === 0 ? (
        <EmptyState icon="notifications-off-outline" title="No alerts yet" message={user.role === 'staff' ? 'You will be notified when a new report is routed to you.' : 'You will be notified when maintenance updates a report.'} />
      ) : (
        <View style={{ gap: spacing.sm }}>
          {items.map((n) => (
            <Pressable
              key={n.id}
              onPress={() => void open(n)}
              accessibilityRole="button"
              accessibilityLabel={`${n.read ? '' : 'Unread. '}${n.title}. ${n.body}`}
              style={({ pressed }) => ({
                flexDirection: 'row',
                gap: spacing.md,
                padding: spacing.md,
                borderRadius: radius.md,
                borderWidth: 1,
                borderColor: n.read ? colors.border : colors.primary,
                backgroundColor: n.read ? colors.surface : colors.tones.brand.bg,
                opacity: pressed ? 0.85 : 1,
              })}
            >
              <View style={{ width: 40, height: 40, borderRadius: 20, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.surface }}>
                <Icon name={n.type === 'NEW_REPORT' ? 'add-circle-outline' : 'refresh-circle-outline'} size={22} color={colors.primary} />
              </View>
              <View style={{ flex: 1, gap: 2 }}>
                <Text style={{ fontSize: fontSize.md, fontWeight: n.read ? '600' : '800', color: colors.text }}>{n.title}</Text>
                <Text style={{ fontSize: fontSize.sm, color: colors.textMuted }}>{n.body}</Text>
                <Text style={{ fontSize: fontSize.xs, color: colors.textMuted }}>{timeAgo(n.createdAt)}</Text>
              </View>
              {!n.read ? <View accessibilityLabel="Unread" style={{ width: 10, height: 10, borderRadius: 5, backgroundColor: colors.primary, marginTop: 6 }} /> : null}
            </Pressable>
          ))}
        </View>
      )}
    </Screen>
  );
}
