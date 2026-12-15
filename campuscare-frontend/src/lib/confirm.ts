import { Alert, Platform } from 'react-native';

/**
 * Yes/no question that works everywhere. Alert.alert does nothing on the web,
 * so the browser's own confirm dialog is used there.
 */
export function confirm(title: string, message: string, confirmLabel = 'Yes', destructive = false): Promise<boolean> {
  if (Platform.OS === 'web') {
    const ok = typeof window !== 'undefined' && typeof window.confirm === 'function' ? window.confirm(`${title}\n\n${message}`) : true;
    return Promise.resolve(ok);
  }
  return new Promise((resolve) => {
    Alert.alert(
      title,
      message,
      [
        { text: 'Cancel', style: 'cancel', onPress: () => resolve(false) },
        { text: confirmLabel, style: destructive ? 'destructive' : 'default', onPress: () => resolve(true) },
      ],
      { cancelable: true, onDismiss: () => resolve(false) },
    );
  });
}
