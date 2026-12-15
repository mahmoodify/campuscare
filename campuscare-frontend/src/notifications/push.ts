import { Platform } from 'react-native';
import Constants from 'expo-constants';

/**
 * Push notification helpers (FR-07). The native modules are loaded lazily and every call is wrapped,
 * because push is not available on the web, in some simulators, or in Expo Go on Android.
 * When it is not available the app still works: staff see new reports in the Alerts tab.
 */

/** Asks for permission and returns the Expo push token, or null when push is not available. */
export async function registerForPushNotifications(): Promise<string | null> {
  if (Platform.OS === 'web') return null;
  try {
    const Device = await import('expo-device');
    if (!Device.isDevice) return null; // simulators cannot receive push

    const Notifications = await import('expo-notifications');
    if (Platform.OS === 'android') {
      await Notifications.setNotificationChannelAsync('reports', {
        name: 'New reports',
        importance: Notifications.AndroidImportance.HIGH,
      });
    }
    const existing = await Notifications.getPermissionsAsync();
    let status = existing.status;
    if (status !== 'granted') status = (await Notifications.requestPermissionsAsync()).status;
    if (status !== 'granted') return null;

    const projectId = (Constants.expoConfig?.extra as { eas?: { projectId?: string } } | undefined)?.eas?.projectId;
    const token = await Notifications.getExpoPushTokenAsync(projectId ? { projectId } : undefined);
    return token.data;
  } catch {
    return null;
  }
}

/** Shows a notification on this device right away (used when the app is open and a new report arrives). */
export async function showLocalNotification(title: string, body: string): Promise<void> {
  if (Platform.OS === 'web') return;
  try {
    const Notifications = await import('expo-notifications');
    await Notifications.scheduleNotificationAsync({
      content: { title, body },
      trigger: null,
    });
  } catch {
    // not available here: the in-app Alerts tab still shows the message
  }
}
