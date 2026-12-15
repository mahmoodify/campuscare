import React from 'react';
import { Redirect } from 'expo-router';
import { useAuth } from '@/auth/AuthContext';
import { Loading } from '@/components/States';
import { homeRoute } from '@/lib/labels';

/** The start route: send people to their own home, or to the login screen. */
export default function Index() {
  const { user, loading } = useAuth();
  if (loading) return <Loading splash label="Starting..." />;
  return <Redirect href={user ? homeRoute(user.role) : '/login'} />;
}
