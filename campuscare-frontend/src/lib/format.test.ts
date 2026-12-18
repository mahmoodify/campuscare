import test from 'node:test';
import assert from 'node:assert/strict';
import { formatDuration, initials, minutesBetween, timeAgo } from './format';
import { buildingIcon, buildingShort, floorLabel, itemIcon, spacesOnFloor } from './labels';

test('formatDuration', () => {
  assert.equal(formatDuration(null), '-');
  assert.equal(formatDuration(0), 'under 1 min');
  assert.equal(formatDuration(45), '45 min');
  assert.equal(formatDuration(60), '1 h');
  assert.equal(formatDuration(135), '2 h 15 min');
  assert.equal(formatDuration(24 * 60), '1 d');
  assert.equal(formatDuration(28 * 60), '1 d 4 h');
});

test('minutesBetween and timeAgo', () => {
  assert.equal(minutesBetween('2026-12-02T10:00:00Z', '2026-12-02T11:30:00Z'), 90);
  const now = Date.parse('2026-12-02T12:00:00Z');
  assert.equal(timeAgo('2026-12-02T11:59:50Z', now), 'just now');
  assert.equal(timeAgo('2026-12-02T11:15:00Z', now), '45 min ago');
  assert.equal(timeAgo('2026-12-02T09:00:00Z', now), '3 h ago');
  assert.equal(timeAgo('2026-11-30T12:00:00Z', now), '2 d ago');
});

test('initials and building letter', () => {
  assert.equal(initials('Aysel Student'), 'AS');
  assert.equal(initials('admin'), 'A');
  assert.equal(buildingShort('Building C'), 'C');
});

test('item icons are chosen from the item name first, then the category', () => {
  assert.equal(itemIcon({ name: 'Emergency exit sign', category: 'fire-safety' }), 'exit-outline');
  assert.equal(itemIcon({ name: 'Fire extinguisher', category: 'fire-safety' }), 'flame-outline');
  assert.equal(itemIcon({ name: 'Something new', category: 'plumbing' }), 'water-outline');
  assert.equal(itemIcon({ name: 'Mystery', category: 'unknown' }), 'cube-outline');
});

test('icons of the campus items', () => {
  assert.equal(itemIcon({ name: 'Smartboard', category: 'equipment' }), 'tv-outline');
  assert.equal(itemIcon({ name: 'Whiteboard', category: 'equipment' }), 'easel-outline');
  assert.equal(itemIcon({ name: 'Printer', category: 'equipment' }), 'print-outline');
  assert.equal(itemIcon({ name: 'Plug socket', category: 'electrical' }), 'flash-outline');
  assert.equal(itemIcon({ name: 'Light', category: 'lighting' }), 'bulb-outline');
  assert.equal(itemIcon({ name: 'Air conditioner', category: 'climate' }), 'snow-outline');
  assert.equal(itemIcon({ name: 'CCTV', category: 'security' }), 'videocam-outline');
  assert.equal(itemIcon({ name: 'Microphone', category: 'equipment' }), 'mic-outline');
  assert.equal(itemIcon({ name: 'Window/Glass', category: 'structure' }), 'grid-outline');
  assert.equal(itemIcon({ name: 'Computer', category: 'equipment' }), 'desktop-outline');
  assert.equal(itemIcon({ name: 'Something', category: 'electrical' }), 'flash-outline');
});

test('floors, places and building icons', () => {
  assert.equal(floorLabel(0), 'Level 0');
  assert.equal(floorLabel(2), 'Level 2');
  assert.equal(buildingIcon({ description: 'Library' }), 'library-outline');
  assert.equal(buildingIcon({ description: 'Canteen' }), 'restaurant-outline');
  assert.equal(buildingIcon({ description: null }), 'business-outline');
  const building = {
    spaces: [
      { id: '1', name: 'Floor 1', floor: 1, type: 'AREA' as const, label: 'Floor 1' },
      { id: '2', name: 'Cafeteria', floor: 1, type: 'CAFETERIA' as const, label: 'Cafeteria (floor 1)' },
      { id: '3', name: 'Main auditorium', floor: null, type: 'AUDITORIUM' as const, label: 'Main auditorium' },
    ],
  };
  assert.deepEqual(spacesOnFloor(building, 1).map((s) => s.id), ['1', '2']);
  assert.deepEqual(spacesOnFloor(building, null).map((s) => s.id), ['3']);
  assert.deepEqual(spacesOnFloor(building, 2), []);
});
