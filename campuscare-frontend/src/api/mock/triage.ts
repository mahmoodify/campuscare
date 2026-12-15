import type { InventoryItem, Priority } from '../types';

/**
 * MOCK of the AI triage service (FR-09). The real backend will call GPT-4o-mini; here a
 * deterministic rule stands in so the demo behaves predictably:
 *   safety-critical item -> HIGH, furniture -> LOW, everything else -> MEDIUM.
 * FR-11: when the AI service is unavailable the report is still accepted with the default MEDIUM.
 */
export function triage(item: InventoryItem, aiAvailable: boolean): { priority: Priority; aiTriaged: boolean } {
  if (!aiAvailable) return { priority: 'MEDIUM', aiTriaged: false };
  if (item.safetyCritical) return { priority: 'HIGH', aiTriaged: true };
  if (item.category === 'furniture') return { priority: 'LOW', aiTriaged: true };
  return { priority: 'MEDIUM', aiTriaged: true };
}
