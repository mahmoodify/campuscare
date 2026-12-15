import React from 'react';
import { useRouter } from 'expo-router';
import { EmptyState } from '@/components/States';
import { Screen } from '@/components/Screen';

export default function NotFound() {
  const router = useRouter();
  return (
    <Screen title="Page not found">
      <EmptyState icon="compass-outline" title="This page does not exist" action={{ label: 'Go to the start page', onPress: () => router.replace('/') }} />
    </Screen>
  );
}
