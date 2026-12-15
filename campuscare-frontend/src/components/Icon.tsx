import React from 'react';
import { Ionicons } from '@expo/vector-icons';

/** Thin wrapper so the rest of the app can pass icon names as plain strings. */
export function Icon({ name, size = 20, color }: { name: string; size?: number; color: string }) {
  return <Ionicons name={name as React.ComponentProps<typeof Ionicons>['name']} size={size} color={color} />;
}
