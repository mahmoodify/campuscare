import { useCallback, useEffect, useRef, useState, type DependencyList } from 'react';
import { useFocusEffect } from 'expo-router';
import { ApiError } from '@/api/types';

export interface QueryState<T> {
  data: T | null;
  error: ApiError | null;
  /** true only for the first load (show a spinner). */
  loading: boolean;
  /** true while pull-to-refresh or a background reload is running. */
  refreshing: boolean;
  reload(): Promise<void>;
}

export function toApiError(error: unknown): ApiError {
  if (error instanceof ApiError) return error;
  return new ApiError(0, 'UNKNOWN', error instanceof Error ? error.message : 'Something went wrong.');
}

/** One readable sentence for an error, including the per-field messages of a 400 response. */
export function describeApiError(error: unknown): string {
  const e = toApiError(error);
  if (e.details.length > 0) return e.details.map((d) => d.message).join(' ');
  return e.message;
}

/**
 * Loads data when the screen opens, whenever `deps` change and every time the screen comes back
 * into focus (for example after editing a report), so lists never show stale data.
 */
export function useQuery<T>(fetcher: () => Promise<T>, deps: DependencyList): QueryState<T> {
  const [data, setData] = useState<T | null>(null);
  const [error, setError] = useState<ApiError | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const fetcherRef = useRef(fetcher);
  fetcherRef.current = fetcher;
  const mounted = useRef(true);
  const requestId = useRef(0);

  useEffect(() => {
    mounted.current = true;
    return () => {
      mounted.current = false;
    };
  }, []);

  const run = useCallback(async (background: boolean) => {
    const id = ++requestId.current;
    if (background) setRefreshing(true);
    try {
      const result = await fetcherRef.current();
      if (mounted.current && id === requestId.current) {
        setData(result);
        setError(null);
      }
    } catch (e) {
      if (mounted.current && id === requestId.current) setError(toApiError(e));
    } finally {
      if (mounted.current && id === requestId.current) {
        setLoading(false);
        setRefreshing(false);
      }
    }
  }, []);

  // First load, and again when the inputs (filters) change.
  useEffect(() => {
    setLoading(true);
    void run(false);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps);

  // Reload quietly when returning to the screen. The first focus is skipped because the effect above already loaded.
  const firstFocus = useRef(true);
  useFocusEffect(
    useCallback(() => {
      if (firstFocus.current) {
        firstFocus.current = false;
        return;
      }
      void run(true);
    }, [run]),
  );

  const reload = useCallback(() => run(true), [run]);
  return { data, error, loading, refreshing, reload };
}
