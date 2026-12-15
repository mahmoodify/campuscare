import type { ApiClient } from '@/api/client';
import { HttpApiClient } from '@/api/http';
import { MockApiClient } from '@/api/mock/mockClient';

/** EXPO_PUBLIC_* variables are inlined by Expo at build time. See .env.example. */
export const API_MODE: 'mock' | 'http' = process.env.EXPO_PUBLIC_API_MODE === 'http' ? 'http' : 'mock';
export const API_URL: string = process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080/api/v1';

let singleton: ApiClient | null = null;

/** One client for the whole app, so the mock data stays the same while you navigate. */
export function getApiClient(): ApiClient {
  if (!singleton) {
    singleton = API_MODE === 'http' ? new HttpApiClient(API_URL) : new MockApiClient({ latencyMs: 350 });
  }
  return singleton;
}
