import { Platform } from 'react-native';
import * as SecureStore from 'expo-secure-store';

/**
 * Stores the JWT. Native: the OS keychain/keystore through expo-secure-store.
 * Web: localStorage (SecureStore does not exist in browsers).
 * Every call is wrapped so a storage problem never crashes the app: it just means "not signed in".
 */
const KEY = 'campuscare.token';

export async function loadToken(): Promise<string | null> {
  try {
    if (Platform.OS === 'web') return typeof localStorage !== 'undefined' ? localStorage.getItem(KEY) : null;
    return await SecureStore.getItemAsync(KEY);
  } catch {
    return null;
  }
}

export async function saveToken(token: string): Promise<void> {
  try {
    if (Platform.OS === 'web') localStorage.setItem(KEY, token);
    else await SecureStore.setItemAsync(KEY, token);
  } catch {
    // ignore: the user will have to sign in again next time
  }
}

export async function clearToken(): Promise<void> {
  try {
    if (Platform.OS === 'web') localStorage.removeItem(KEY);
    else await SecureStore.deleteItemAsync(KEY);
  } catch {
    // ignore
  }
}
