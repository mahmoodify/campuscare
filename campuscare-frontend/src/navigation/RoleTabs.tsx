import React from 'react';
import { Tabs } from 'expo-router';
import { Icon } from '@/components/Icon';
import { useNotificationsState } from '@/notifications/NotificationsContext';
import { useTheme } from '@/theme/useTheme';

export interface TabDef {
  /** File name inside the role folder, for example "index" or "reports". */
  name: string;
  title: string;
  icon: string;
  /** Show the unread-alerts counter on this tab. */
  badge?: boolean;
}

/** The bottom tab bar used by every role. Each role passes its own tabs. */
export function RoleTabs({ tabs }: { tabs: TabDef[] }) {
  const { colors } = useTheme();
  const { unread } = useNotificationsState();
  return (
    <Tabs
      screenOptions={{
        headerShown: false,
        tabBarActiveTintColor: colors.primary,
        tabBarInactiveTintColor: colors.textMuted,
        tabBarStyle: { backgroundColor: colors.surface, borderTopColor: colors.border },
        tabBarLabelStyle: { fontWeight: '700' },
      }}
    >
      {tabs.map((t) => (
        <Tabs.Screen
          key={t.name}
          name={t.name}
          options={{
            title: t.title,
            tabBarBadge: t.badge && unread > 0 ? unread : undefined,
            tabBarIcon: ({ color, size }: { color: string; size: number }) => <Icon name={t.icon} size={size} color={color} />,
          }}
        />
      ))}
    </Tabs>
  );
}
