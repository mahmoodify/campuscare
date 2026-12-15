import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import type { AppNotification } from '@/api/types';
import { useAuth } from '@/auth/AuthContext';
import { registerForPushNotifications, showLocalNotification } from './push';

interface NotificationsState {
  unread: number;
  /** Re-reads the list right now (call after opening or marking notifications). */
  refresh(): Promise<void>;
}

const NotificationsContext = createContext<NotificationsState>({ unread: 0, refresh: async () => {} });

const POLL_MS = 15_000;

/**
 * While someone is signed in this keeps the unread counter (tab badge) up to date and, for staff,
 * announces newly routed reports (FR-07). The real backend will additionally send an Expo push
 * message; the token is registered here once.
 */
export function NotificationsProvider({ children }: { children: React.ReactNode }) {
  const { user, api } = useAuth();
  const [unread, setUnread] = useState(0);
  const seen = useRef<Set<string> | null>(null);

  const refresh = useCallback(async () => {
    if (!user) return;
    try {
      const list: AppNotification[] = await api.listNotifications();
      setUnread(list.filter((n) => !n.read).length);

      if (seen.current === null) {
        seen.current = new Set(list.map((n) => n.id)); // everything already there is not "new"
      } else {
        for (const n of list) {
          if (!seen.current.has(n.id)) {
            seen.current.add(n.id);
            if (!n.read && user.role === 'staff' && n.type === 'NEW_REPORT') void showLocalNotification(n.title, n.body);
          }
        }
      }
    } catch {
      // ignore: the badge simply does not update this time
    }
  }, [api, user]);

  useEffect(() => {
    seen.current = null;
    setUnread(0);
    if (!user) return;
    void refresh();
    const timer = setInterval(() => void refresh(), POLL_MS);
    return () => clearInterval(timer);
  }, [user, refresh]);

  // Staff: register this device for push once per sign-in (needs the real backend to store the token).
  useEffect(() => {
    if (!user || user.role !== 'staff' || api.mode !== 'http') return;
    let cancelled = false;
    (async () => {
      const token = await registerForPushNotifications();
      if (token && !cancelled) {
        try {
          await api.registerPushToken(token);
        } catch {
          // not fatal
        }
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [user, api]);

  const value = useMemo(() => ({ unread, refresh }), [unread, refresh]);
  return <NotificationsContext.Provider value={value}>{children}</NotificationsContext.Provider>;
}

export function useNotificationsState(): NotificationsState {
  return useContext(NotificationsContext);
}
