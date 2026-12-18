import React, { useEffect, useState } from 'react';
import { Text } from 'react-native';
import { useLocalSearchParams, useRouter } from 'expo-router';
import type { InventoryItem, IssueType } from '@/api/types';
import { useApi } from '@/auth/AuthContext';
import { Button } from '@/components/Button';
import { BuildingPicker, IssuePicker, ItemGrid, PlacePicker } from '@/components/Pickers';
import { Card, SectionTitle } from '@/components/Card';
import { Screen } from '@/components/Screen';
import { Banner, ErrorState, Loading } from '@/components/States';
import { TextField } from '@/components/TextField';
import { describeApiError, useQuery } from '@/hooks/useQuery';
import { COMMENT_MAX, validateReportInput } from '@/lib/validation';
import { useTheme } from '@/theme/useTheme';

/** Edit a report (owner while pending, or an administrator). All fields on one page. */
export default function EditReportScreen() {
  const { colors, spacing, fontSize } = useTheme();
  const router = useRouter();
  const api = useApi();
  const params = useLocalSearchParams<{ id: string }>();
  const id = String(Array.isArray(params.id) ? params.id[0] : params.id);

  const report = useQuery(() => api.getReport(id), [api, id]);
  const buildings = useQuery(() => api.listBuildings(), [api]);

  const [building, setBuilding] = useState<string | null>(null);
  const [spaceId, setSpaceId] = useState<string | null>(null);
  const [itemId, setItemId] = useState<string | null>(null);
  // the items of the chosen place, loaded when a place is chosen
  const inventory = useQuery(() => (spaceId ? api.listInventory({ spaceId }) : Promise.resolve([] as InventoryItem[])), [api, spaceId]);
  const [issue, setIssue] = useState<IssueType | null>(null);
  const [comment, setComment] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [loaded, setLoaded] = useState(false);

  // Fill the form once, when the report arrives (not again after a background refresh).
  useEffect(() => {
    if (report.data && !loaded) {
      setBuilding(report.data.inventoryItem.building);
      setSpaceId(report.data.inventoryItem.spaceId || null);
      setItemId(report.data.inventoryItem.id);
      setIssue(report.data.issueType);
      setComment(report.data.comment ?? '');
      setLoaded(true);
    }
  }, [report.data, loaded]);

  if (report.loading || buildings.loading) {
    return (
      <Screen back title="Edit report">
        <Loading />
      </Screen>
    );
  }
  if (report.error || buildings.error || !report.data || !buildings.data) {
    const err = report.error ?? buildings.error;
    return (
      <Screen back title="Edit report">
        {err ? <ErrorState error={err} onRetry={() => { void report.reload(); void buildings.reload(); }} /> : <Loading />}
      </Screen>
    );
  }

  const save = async () => {
    const problems = validateReportInput({ inventoryItemId: itemId, issueType: issue, comment });
    if (problems.length > 0) {
      setError(problems.map((p) => p.message).join(' '));
      return;
    }
    setBusy(true);
    setError(null);
    try {
      await api.updateReport(id, { inventoryItemId: itemId!, issueType: issue!, comment });
      if (router.canGoBack()) router.back();
      else router.replace(`/report/${id}`);
    } catch (e) {
      setError(describeApiError(e));
      setBusy(false);
    }
  };

  const items = inventory.data ?? [];
  const chosenItem = items.find((i) => i.id === itemId) ?? null;
  const chosenBuilding = buildings.data.find((b) => b.name === building) ?? null;
  return (
    <Screen
      back
      title="Edit report"
      subtitle={id}
      footer={<Button label="Save changes" icon="save-outline" loading={busy} onPress={() => void save()} />}
    >
      <SectionTitle onGradient>Where is it?</SectionTitle>
      <BuildingPicker
        buildings={buildings.data}
        value={building}
        onChange={(b) => {
          if (b !== building) {
            setBuilding(b);
            setSpaceId(null);
            setItemId(null);
          }
        }}
      />
      {chosenBuilding ? (
        <PlacePicker
          key={chosenBuilding.id}
          building={chosenBuilding}
          value={spaceId}
          onChange={(id) => {
            if (id !== spaceId) setItemId(null);
            setSpaceId(id);
          }}
        />
      ) : null}
      <SectionTitle onGradient>What is it?</SectionTitle>
      {!spaceId ? (
        <Text style={{ fontSize: fontSize.sm, color: colors.textMuted }}>Choose the building, the level and the place first.</Text>
      ) : inventory.loading ? (
        <Loading />
      ) : inventory.error ? (
        <ErrorState error={inventory.error} onRetry={() => void inventory.reload()} />
      ) : (
        <ItemGrid
          items={items}
          value={itemId}
          onChange={(id) => {
            setItemId(id);
            const picked = items.find((x) => x.id === id);
            if (picked && !picked.canBeMissing && issue === 'MISSING') setIssue('BROKEN');
          }}
        />
      )}
      <SectionTitle onGradient>What is wrong?</SectionTitle>
      <IssuePicker value={issue} onChange={setIssue} canBeMissing={chosenItem?.canBeMissing ?? report.data.inventoryItem.canBeMissing ?? true} />
      <Card style={{ gap: spacing.sm }}>
        <TextField label="Note (optional)" value={comment} onChangeText={setComment} multiline maxLength={COMMENT_MAX} autoCapitalize="sentences" />
        <Text style={{ fontSize: fontSize.xs, color: colors.textMuted }}>Changing the item can change the priority and who is assigned.</Text>
      </Card>
      {error ? <Banner tone="danger" icon="alert-circle-outline" text={error} /> : null}
    </Screen>
  );
}
