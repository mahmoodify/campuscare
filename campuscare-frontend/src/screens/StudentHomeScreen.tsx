import React from 'react';
import { Platform, Pressable, Text, View, type ViewStyle } from 'react-native';
import { LinearGradient } from 'expo-linear-gradient';
import { useRouter } from 'expo-router';
import { useApi, useUser } from '@/auth/AuthContext';
import { Button } from '@/components/Button';
import { Card, SectionTitle } from '@/components/Card';
import { Icon } from '@/components/Icon';
import { ReportCard } from '@/components/ReportCard';
import { EmptyState, ErrorState, Loading } from '@/components/States';
import { Screen } from '@/components/Screen';
import { useQuery } from '@/hooks/useQuery';
import { STATUS_META, STATUS_ORDER } from '@/lib/labels';
import { useTheme } from '@/theme/useTheme';

type WebPressableState = { pressed: boolean; hovered?: boolean };

export default function StudentHomeScreen() {
  const { colors, spacing, fontSize, radius, shadows } = useTheme();
  const router = useRouter();
  const api = useApi();
  const user = useUser();
  const reports = useQuery(() => api.listReports({ sort: '-createdAt', perPage: 100 }), [api]);

  const items = reports.data?.items ?? [];
  const count = (status: (typeof STATUS_ORDER)[number]) => items.filter((r) => r.status === status).length;

  return (
    <Screen tabbed title={`Hi, ${user.name.split(' ')[0]}`} subtitle="Something broken or missing on campus?" refreshing={reports.refreshing} onRefresh={() => void reports.reload()}>
      <LinearGradient
        colors={colors.gradients.accent}
        start={{ x: 0, y: 0 }}
        end={{ x: 1, y: 1 }}
        style={[
          {
            borderRadius: radius.xl,
            padding: spacing.xl,
            gap: spacing.lg,
            overflow: 'hidden',
            borderWidth: 1,
            borderColor: 'rgba(255, 255, 255, 0.24)',
          },
          shadows.elevated,
        ]}
      >
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: spacing.md }}>
          <View
            style={{
              width: 54,
              height: 54,
              borderRadius: 16,
              alignItems: 'center',
              justifyContent: 'center',
              backgroundColor: 'rgba(255, 255, 255, 0.18)',
              borderWidth: 1,
              borderColor: 'rgba(255, 255, 255, 0.25)',
            }}
          >
            <Icon name="megaphone-outline" size={28} color="#FFFFFF" />
          </View>
          <View style={{ flex: 1 }}>
            <Text style={{ color: '#FFFFFF', fontSize: fontSize.xl, fontWeight: '800', letterSpacing: -0.2 }}>Report an issue</Text>
            <Text style={{ color: 'rgba(255, 255, 255, 0.88)', fontSize: fontSize.sm, marginTop: 2 }}>
              Pick the place, the item, and what is wrong. No typing needed.
            </Text>
          </View>
        </View>
        <Pressable
          onPress={() => router.push('/report/new')}
          accessibilityRole="button"
          accessibilityLabel="Start a new report"
          style={(state) => {
            const { pressed, hovered } = state as WebPressableState;
            return [
              {
                minHeight: 52,
                borderRadius: radius.md,
                backgroundColor: '#FFFFFF',
                alignItems: 'center',
                justifyContent: 'center',
                flexDirection: 'row',
                gap: spacing.sm,
                opacity: pressed ? 0.9 : 1,
                transform: pressed ? [{ scale: 0.98 }] : hovered ? [{ translateY: -1 }] : undefined,
              },
              shadows.card,
              Platform.OS === 'web' ? ({ transitionDuration: '150ms' } as ViewStyle) : undefined,
            ];
          }}
        >
          <Icon name="add-circle-outline" size={22} color={colors.primary} />
          <Text style={{ color: colors.primary, fontSize: fontSize.md, fontWeight: '800' }}>New report</Text>
        </Pressable>
      </LinearGradient>

      {reports.loading ? (
        <Loading />
      ) : reports.error ? (
        <ErrorState error={reports.error} onRetry={() => void reports.reload()} />
      ) : (
        <>
          <View style={{ flexDirection: 'row', gap: spacing.md }}>
            {STATUS_ORDER.map((status) => {
              const meta = STATUS_META[status];
              const tone = colors.tones[meta.tone];
              return (
                <Card
                  key={status}
                  onPress={() => router.push('/student/reports')}
                  accessibilityLabel={`${meta.label}: ${count(status)}. View reports`}
                  style={{ flex: 1, alignItems: 'center', gap: 6, padding: spacing.md }}
                >
                  <View style={{ width: 38, height: 38, borderRadius: 12, alignItems: 'center', justifyContent: 'center', backgroundColor: tone.bg }}>
                    <Icon name={meta.icon} size={20} color={tone.fg} />
                  </View>
                  <Text accessibilityLabel={`${meta.label}: ${count(status)}`} style={{ fontSize: fontSize.xl, fontWeight: '800', color: colors.text, fontVariant: ['tabular-nums'] }}>
                    {count(status)}
                  </Text>
                  <Text style={{ fontSize: fontSize.xs, color: colors.textMuted, fontWeight: '700' }}>{meta.label}</Text>
                </Card>
              );
            })}
          </View>

          <SectionTitle
            onGradient
            right={
              items.length > 3 ? (
                <Button label="See all" variant="secondary" compact onPress={() => router.push('/student/reports')} />
              ) : undefined
            }
          >
            Your latest reports
          </SectionTitle>
          {items.length === 0 ? (
            <EmptyState icon="document-text-outline" title="No reports yet" message="When you report something it shows up here, with its progress." action={{ label: 'Report an issue', onPress: () => router.push('/report/new') }} />
          ) : (
            <View style={{ gap: spacing.md }}>
              {items.slice(0, 3).map((r) => (
                <ReportCard key={r.id} report={r} onPress={() => router.push(`/report/${r.id}`)} />
              ))}
            </View>
          )}
        </>
      )}
    </Screen>
  );
}
