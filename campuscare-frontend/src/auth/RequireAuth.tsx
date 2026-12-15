import React from 'react';
import { Redirect } from 'expo-router';
import type { Role } from '@/api/types';
import { Loading } from '@/components/States';
import { homeRoute } from '@/lib/labels';
import { useAuth } from './AuthContext';

/**
 * Route guard. Not signed in -> login. Signed in with the wrong role -> that role's own home.
 * The backend enforces the same rules (FR-02); this only keeps people from seeing screens that are not for them.
 */
export function RequireAuth({ roles, children }: { roles?: Role[]; children: React.ReactNode }) {
  const { user, loading } = useAuth();
  if (loading) return <Loading splash label="Starting..." />;
  if (!user) return <Redirect href="/login" />;
  if (roles && !roles.includes(user.role)) return <Redirect href={homeRoute(user.role)} />;
  return <>{children}</>;
}
