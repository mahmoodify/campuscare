import { useColorScheme } from 'react-native';
import { darkPalette, fontSize, lightPalette, makeShadows, radius, spacing, type Palette } from './tokens';

export function useTheme(): {
  colors: Palette;
  dark: boolean;
  spacing: typeof spacing;
  radius: typeof radius;
  fontSize: typeof fontSize;
  shadows: ReturnType<typeof makeShadows>;
} {
  const scheme = useColorScheme();
  const dark = scheme === 'dark';
  return {
    colors: dark ? darkPalette : lightPalette,
    dark,
    spacing,
    radius,
    fontSize,
    shadows: makeShadows(dark),
  };
}
