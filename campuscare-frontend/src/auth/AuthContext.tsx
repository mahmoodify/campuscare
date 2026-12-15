import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ApiClient } from '@/api/client';
import type { User } from '@/api/types';
import { getApiClient } from '@/config';
import { clearToken, loadToken, saveToken } from './storage';

interface AuthState {
  user: User | null;
  /** true while the saved session is being restored at app start. */
  loading: boolean;
  api: ApiClient;
  signIn(email: string, password: string): Promise<User>;
  signOut(): Promise<void>;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children, client }: { children: React.ReactNode; client?: ApiClient }) {
  const api = useMemo(() => client ?? getApiClient(), [client]);
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(true);

  const signOut = useCallback(async () => {
    api.setToken(null);
    await clearToken();
    setUser(null);
  }, [api]);

  // Restore a saved session (real backend only: the mock backend forgets sessions when the app restarts).
  useEffect(() => {
    let cancelled = false;
    api.setUnauthorizedHandler?.(() => {
      void signOut();
    });
    (async () => {
      if (api.mode === 'http') {
        const token = await loadToken();
        if (token) {
          api.setToken(token);
          try {
            const me = await api.getMe();
            if (!cancelled) setUser(me);
          } catch {
            api.setToken(null);
            await clearToken();
          }
        }
      }
      if (!cancelled) setLoading(false);
    })();
    return () => {
      cancelled = true;
      api.setUnauthorizedHandler?.(null);
    };
  }, [api, signOut]);

  const signIn = useCallback(
    async (email: string, password: string) => {
      const result = await api.login(email, password);
      api.setToken(result.token);
      await saveToken(result.token);
      setUser(result.user);
      return result.user;
    },
    [api],
  );

  const value = useMemo(() => ({ user, loading, api, signIn, signOut }), [user, loading, api, signIn, signOut]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside <AuthProvider>');
  return ctx;
}

/** The signed-in user. Only use inside screens that are behind the role guard. */
export function useUser(): User {
  const { user } = useAuth();
  if (!user) throw new Error('No signed-in user');
  return user;
}

export function useApi(): ApiClient {
  return useAuth().api;
}
