import React, { useState } from 'react';
import { Switch, Text, View } from 'react-native';
import { useRouter } from 'expo-router';
import { API_MODE, API_URL } from '@/config';
import { useAuth, useUser } from '@/auth/AuthContext';
import { Badge } from '@/components/Badges';
import { BrandLogo } from '@/components/BrandLogo';
import { Button } from '@/components/Button';
import { Card, SectionTitle } from '@/components/Card';
import { Screen } from '@/components/Screen';
import { confirm } from '@/lib/confirm';
import { initials } from '@/lib/format';
import { ROLE_LABEL } from '@/lib/labels';
import { useTheme } from '@/theme/useTheme';

export default function ProfileScreen() {
  const { colors, dark, spacing, fontSize } = useTheme();
  const router = useRouter();
  const { api, signOut } = useAuth();
  const user = useUser();
  const [aiUp, setAiUp] = useState(api.isAiAvailable ? api.isAiAvailable() : true);
  const [resetNote, setResetNote] = useState<string | null>(null);

  const logout = async () => {
    await signOut();
    router.replace('/login');
  };

  const toggleAi = (available: boolean) => {
    api.setAiAvailable?.(available);
    setAiUp(available);
  };

  const reset = async () => {
    const ok = await confirm('Reset demo data?', 'All reports you created in this session are removed and the original demo data comes back.', 'Reset', true);
    if (!ok) return;
    api.resetDemoData?.();
    setResetNote('Demo data was reset. Sign out and in again to see it everywhere.');
  };

  return (
    <Screen tabbed title="Profile">
      <Card style={{ alignItems: 'center', gap: spacing.sm }}>
        <View style={{ width: 72, height: 72, borderRadius: 36, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.primary }}>
          <Text style={{ color: colors.onPrimary, fontSize: fontSize.xl, fontWeight: '800' }}>{initials(user.name)}</Text>
        </View>
        <Text style={{ fontSize: fontSize.xl, fontWeight: '800', color: colors.text }}>{user.name}</Text>
        <Text style={{ fontSize: fontSize.sm, color: colors.textMuted }}>{user.email}</Text>
        <Badge label={ROLE_LABEL[user.role]} icon="person-outline" tone="brand" />
        {user.buildings && user.buildings.length > 0 ? (
          <Text style={{ fontSize: fontSize.sm, color: colors.textMuted }}>Responsible for: {user.buildings.join(', ')}</Text>
        ) : null}
      </Card>

      {API_MODE === 'mock' ? (
        <Card style={{ gap: spacing.md }}>
          <SectionTitle>Demo tools</SectionTitle>
          <Text style={{ fontSize: fontSize.sm, color: colors.textMuted }}>The app uses built-in demo data. These switches only exist in demo mode.</Text>
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: spacing.md }}>
            <View style={{ flex: 1 }}>
              <Text style={{ fontSize: fontSize.md, fontWeight: '700', color: colors.text }}>AI service available</Text>
              <Text style={{ fontSize: fontSize.xs, color: colors.textMuted }}>Turn off, then create a report: it is still accepted with Medium priority (FR-11).</Text>
            </View>
            <Switch value={aiUp} onValueChange={toggleAi} accessibilityLabel="AI service available" trackColor={{ true: colors.primary }} />
          </View>
          <Button label="Reset demo data" variant="secondary" icon="refresh-outline" onPress={() => void reset()} />
          {resetNote ? <Text style={{ fontSize: fontSize.xs, color: colors.tones.success.fg }}>{resetNote}</Text> : null}
        </Card>
      ) : null}

      <Card style={{ gap: spacing.sm }}>
        <SectionTitle>About</SectionTitle>
        <BrandLogo variant={dark ? 'light' : 'color'} width={170} style={{ marginVertical: spacing.xs }} />
        <Text style={{ fontSize: fontSize.sm, color: colors.textMuted }}>Version 1.0.0 - CSCI 3509, Team 13</Text>
        <Text style={{ fontSize: fontSize.sm, color: colors.textMuted }}>{API_MODE === 'mock' ? 'Data source: built-in demo data' : `Server: ${API_URL}`}</Text>
      </Card>

      <Button label="Sign out" variant="danger" icon="log-out-outline" onPress={() => void logout()} />
    </Screen>
  );
}
