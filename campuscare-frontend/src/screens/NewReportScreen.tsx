import React, { useState } from 'react';
import { Text, View } from 'react-native';
import { useRouter } from 'expo-router';
import type { InventoryItem, IssueType, Report } from '@/api/types';
import { useApi } from '@/auth/AuthContext';
import { Button } from '@/components/Button';
import { Card, SectionTitle } from '@/components/Card';
import { Icon } from '@/components/Icon';
import { BuildingPicker, IssuePicker, ItemGrid, PlacePicker } from '@/components/Pickers';
import { PriorityBadge } from '@/components/Badges';
import { Screen } from '@/components/Screen';
import { Banner, ErrorState, Loading } from '@/components/States';
import { TextField } from '@/components/TextField';
import { describeApiError, useQuery } from '@/hooks/useQuery';
import { ISSUE_META } from '@/lib/labels';
import { COMMENT_MAX, validateReportInput } from '@/lib/validation';
import { useTheme } from '@/theme/useTheme';

const STEP_TITLES = ['Where is it?', 'What is it?', 'What is wrong?'];

/**
 * FR-01: three icon-based steps (where: building, floor and place; what: the item; what is wrong: broken or missing).
 * Typing is optional and hidden by default, so a report takes a few taps. The comment is the only free-text field.
 */
export default function NewReportScreen() {
  const { colors, spacing, fontSize } = useTheme();
  const router = useRouter();
  const api = useApi();
  const buildings = useQuery(() => api.listBuildings(), [api]);

  const [step, setStep] = useState(0);
  const [building, setBuilding] = useState<string | null>(null);
  const [spaceId, setSpaceId] = useState<string | null>(null);
  const [itemId, setItemId] = useState<string | null>(null);
  // the items of the chosen place (12 or fewer), loaded when a place is chosen
  const inventory = useQuery(() => (spaceId ? api.listInventory({ spaceId }) : Promise.resolve([] as InventoryItem[])), [api, spaceId]);
  const [issue, setIssue] = useState<IssueType | null>(null);
  const [showNote, setShowNote] = useState(false);
  const [comment, setComment] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [created, setCreated] = useState<Report | null>(null);

  const items = inventory.data ?? [];
  const chosenItem = items.find((i) => i.id === itemId) ?? null;
  const chosenBuilding = buildings.data?.find((b) => b.name === building) ?? null;

  const reset = () => {
    setStep(0);
    setBuilding(null);
    setSpaceId(null);
    setItemId(null);
    setIssue(null);
    setShowNote(false);
    setComment('');
    setError(null);
    setCreated(null);
  };

  const submit = async () => {
    const problems = validateReportInput({ inventoryItemId: itemId, issueType: issue, comment });
    if (problems.length > 0) {
      setError(problems[0]!.message);
      return;
    }
    setBusy(true);
    setError(null);
    try {
      setCreated(await api.createReport({ inventoryItemId: itemId!, issueType: issue!, comment }));
    } catch (e) {
      setError(describeApiError(e));
    } finally {
      setBusy(false);
    }
  };

  // ---------------------------------------------------------------- success screen
  if (created) {
    return (
      <Screen title="Report sent">
        <Card style={{ alignItems: 'center', gap: spacing.md, padding: spacing.xl }}>
          <View style={{ width: 84, height: 84, borderRadius: 42, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.tones.success.bg }}>
            <Icon name="checkmark-circle" size={52} color={colors.tones.success.fg} />
          </View>
          <Text style={{ fontSize: fontSize.xl, fontWeight: '800', color: colors.text, textAlign: 'center' }}>Thank you!</Text>
          <Text style={{ fontSize: fontSize.md, color: colors.textMuted, textAlign: 'center' }}>
            {created.inventoryItem.name} ({created.inventoryItem.building}) was reported as {ISSUE_META[created.issueType].label.toLowerCase()}.
          </Text>
          <PriorityBadge priority={created.priority} />
          <Text style={{ fontSize: fontSize.sm, color: colors.textMuted, textAlign: 'center' }}>
            {created.assignedToName ? `${created.assignedToName} was notified and will inspect it.` : 'Maintenance will be assigned shortly.'}
          </Text>
        </Card>
        {!created.aiTriaged ? <Banner tone="warning" icon="cloud-offline-outline" text="Automatic priority is unavailable right now. Your report was saved with the default medium priority." /> : null}
        <View style={{ gap: spacing.sm }}>
          <Button label="View report" icon="eye-outline" onPress={() => router.replace(`/report/${created.id}`)} />
          <Button label="Report another issue" icon="add-circle-outline" variant="secondary" onPress={reset} />
          <Button label="Done" variant="secondary" onPress={() => router.replace('/')} />
        </View>
      </Screen>
    );
  }

  // ---------------------------------------------------------------- wizard
  const canNext = (step === 0 && building !== null && spaceId !== null) || (step === 1 && itemId !== null) || (step === 2 && issue !== null);
  const last = step === STEP_TITLES.length - 1;

  const footer = (
    <View style={{ flexDirection: 'row', gap: spacing.md }}>
      {step > 0 ? (
        <View style={{ flex: 1 }}>
          <Button label="Back" variant="secondary" icon="arrow-back" onPress={() => setStep(step - 1)} />
        </View>
      ) : null}
      <View style={{ flex: 2 }}>
        {last ? (
          <Button label="Send report" icon="send-outline" disabled={!canNext} loading={busy} onPress={() => void submit()} />
        ) : (
          <Button label="Next" icon="arrow-forward" disabled={!canNext} onPress={() => setStep(step + 1)} />
        )}
      </View>
    </View>
  );

  return (
    <Screen back title="New report" subtitle={`Step ${step + 1} of ${STEP_TITLES.length}: ${STEP_TITLES[step]}`} footer={buildings.data ? footer : undefined}>
      <View style={{ flexDirection: 'row', gap: spacing.sm }} accessibilityLabel={`Step ${step + 1} of ${STEP_TITLES.length}`}>
        {STEP_TITLES.map((t, i) => (
          <View key={t} style={{ flex: 1, height: 6, borderRadius: 3, backgroundColor: i <= step ? colors.onGradient : 'rgba(255, 255, 255, 0.30)' }} />
        ))}
      </View>

      {buildings.loading ? (
        <Loading />
      ) : buildings.error ? (
        <ErrorState error={buildings.error} onRetry={() => void buildings.reload()} />
      ) : (
        <>
          {step === 0 ? (
            <>
              <BuildingPicker
                buildings={buildings.data ?? []}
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
                <>
                  <SectionTitle>Level and place</SectionTitle>
                  <PlacePicker
                    key={chosenBuilding.id}
                    building={chosenBuilding}
                    value={spaceId}
                    onChange={(id) => {
                      if (id !== spaceId) setItemId(null);
                      setSpaceId(id);
                    }}
                  />
                </>
              ) : null}
            </>
          ) : null}
          {step === 1 ? (
            inventory.loading ? (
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
            )
          ) : null}
          {step === 2 ? (
            <>
              {chosenItem ? (
                <Card style={{ flexDirection: 'row', alignItems: 'center', gap: spacing.md }}>
                  <Icon name="location-outline" size={22} color={colors.primary} />
                  <Text style={{ flex: 1, fontSize: fontSize.sm, color: colors.text, fontWeight: '700' }}>
                    {chosenItem.name} - {chosenItem.building}, {chosenItem.location}
                  </Text>
                </Card>
              ) : null}
              <IssuePicker value={issue} onChange={setIssue} canBeMissing={chosenItem?.canBeMissing ?? true} />
              {showNote ? (
                <Card>
                  <TextField label="Note (optional)" value={comment} onChangeText={setComment} multiline maxLength={COMMENT_MAX} autoCapitalize="sentences" placeholder="For example: the light flickers" />
                </Card>
              ) : (
                <Button label="Add a note (optional)" icon="chatbubble-ellipses-outline" variant="secondary" onPress={() => setShowNote(true)} />
              )}
            </>
          ) : null}
          {error ? <Banner tone="danger" icon="alert-circle-outline" text={error} /> : null}
        </>
      )}
    </Screen>
  );
}
