import React, { useState } from 'react';
import { Text, View } from 'react-native';
import type { Building, InventoryItem, IssueType } from '@/api/types';
import { ISSUE_META, SPACE_META, buildingIcon, floorLabel, itemIcon, spacesOnFloor } from '@/lib/labels';
import { useTheme } from '@/theme/useTheme';
import { Chip, ChipRow, IconTile, TileGrid } from './Tiles';

/** Step "Where", part 1: one big tile per building. The library and the canteen say so under their name. */
export function BuildingPicker({ buildings, value, onChange }: { buildings: Building[]; value: string | null; onChange: (building: string) => void }) {
  return (
    <TileGrid>
      {buildings.map((b) => (
        <IconTile
          key={b.id}
          icon={buildingIcon(b)}
          label={b.name}
          sublabel={b.description ?? `${b.floors.length} levels`}
          selected={value === b.name}
          onPress={() => onChange(b.name)}
        />
      ))}
    </TileGrid>
  );
}

/**
 * Step "Where", part 2: the floor of the chosen building, then the place on that floor (the general area, the cafeteria,
 * the auditorium ...). Places whose floor is not known yet are under "Other places". A floor with one place chooses it directly.
 * Give it a `key` of the building, so it starts fresh when the building changes.
 */
export function PlacePicker({ building, value, onChange }: { building: Building; value: string | null; onChange: (spaceId: string | null) => void }) {
  const { colors, spacing, fontSize } = useTheme();
  const chosen = building.spaces.find((s) => s.id === value) ?? null;
  const [group, setGroup] = useState<number | 'other' | null>(null);
  const active: number | 'other' | null = group ?? (chosen ? (chosen.floor ?? 'other') : null);

  const hasUnplaced = spacesOnFloor(building, null).length > 0;
  const shown = active === null ? [] : spacesOnFloor(building, active === 'other' ? null : active);

  const pick = (next: number | 'other') => {
    setGroup(next);
    const list = spacesOnFloor(building, next === 'other' ? null : next);
    if (list.length === 1) onChange(list[0]!.id);
    else onChange(list.some((s) => s.id === value) ? value : null);
  };

  return (
    <View style={{ gap: spacing.md }}>
      <ChipRow>
        {building.floors.map((f) => (
          <Chip key={f} label={floorLabel(f)} selected={active === f} onPress={() => pick(f)} />
        ))}
        {hasUnplaced ? <Chip label="Other places" selected={active === 'other'} onPress={() => pick('other')} /> : null}
      </ChipRow>
      {active === null ? (
        <Text style={{ fontSize: fontSize.sm, color: colors.onGradientMuted }}>Choose the level first.</Text>
      ) : (
        <TileGrid>
          {shown.map((s) => (
            <IconTile
              key={s.id}
              icon={SPACE_META[s.type].icon}
              label={s.name}
              sublabel={s.type === 'AREA' ? SPACE_META.AREA.help : s.floor === null ? 'Level not set yet' : floorLabel(s.floor)}
              selected={value === s.id}
              onPress={() => onChange(s.id)}
            />
          ))}
        </TileGrid>
      )}
    </View>
  );
}

/** Step "What": the preset items of the chosen place, shown with icons. */
export function ItemGrid({ items, value, onChange }: { items: InventoryItem[]; value: string | null; onChange: (id: string) => void }) {
  return (
    <TileGrid>
      {items.map((item) => (
        <IconTile
          key={item.id}
          icon={itemIcon(item)}
          label={item.name}
          tone={item.safetyCritical ? 'danger' : 'brand'}
          selected={value === item.id}
          onPress={() => onChange(item.id)}
        />
      ))}
    </TileGrid>
  );
}

/** Step "Problem": broken or missing (hides "Missing" for fixed items that cannot go missing). */
export function IssuePicker({
  value,
  onChange,
  canBeMissing = true,
}: {
  value: IssueType | null;
  onChange: (issue: IssueType) => void;
  canBeMissing?: boolean;
}) {
  const { colors, spacing, fontSize } = useTheme();
  const types: IssueType[] = canBeMissing ? ['BROKEN', 'MISSING'] : ['BROKEN'];
  return (
    <View style={{ gap: spacing.sm }}>
      <View style={{ flexDirection: 'row', gap: spacing.md }} accessibilityRole="radiogroup">
        {types.map((t) => (
          <IconTile
            key={t}
            large
            icon={ISSUE_META[t].icon}
            label={ISSUE_META[t].label}
            sublabel={ISSUE_META[t].help}
            tone={ISSUE_META[t].tone}
            selected={value === t}
            onPress={() => onChange(t)}
          />
        ))}
      </View>
      {!canBeMissing ? (
        <Text style={{ fontSize: fontSize.xs, color: colors.onGradientMuted }}>
          This fixed item can only be reported as broken.
        </Text>
      ) : null}
    </View>
  );
}
