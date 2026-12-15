import { Platform, type ViewStyle } from 'react-native';

export type Tone = 'brand' | 'success' | 'warning' | 'info' | 'danger' | 'neutral';

export type GradientStops = readonly [string, string, ...string[]];

export interface ToneColors {
  fg: string;
  bg: string;
}

export interface Palette {
  bg: string;
  surface: string;
  surfaceAlt: string;
  border: string;
  text: string;
  textMuted: string;
  onGradient: string;
  onGradientMuted: string;
  primary: string;
  primaryDark: string;
  secondary: string;
  onPrimary: string;
  overlay: string;
  gradients: {
    background: GradientStops;
    hero: GradientStops;
    primary: GradientStops;
    accent: GradientStops;
    subtle: GradientStops;
  };
  tones: Record<Tone, ToneColors>;
}

/**
 * University official brand colors:
 * - Slate Blue: #336178
 * - Crimson Rose: #AE485E (#AE485EE6 at 90% opacity)
 */
export const UNIVERSITY_BLUE = '#336178';
export const UNIVERSITY_PINK = '#AE485E';
export const UNIVERSITY_PINK_ALPHA = '#AE485EE6';

export const lightPalette: Palette = {
  bg: UNIVERSITY_BLUE,
  surface: 'rgba(255, 255, 255, 0.96)',
  surfaceAlt: '#F3EFF3',
  border: '#DCE3E8',
  text: '#172B36',
  textMuted: '#526672',
  onGradient: '#FFFFFF',
  onGradientMuted: 'rgba(255, 255, 255, 0.86)',
  primary: UNIVERSITY_BLUE,
  primaryDark: '#24485A',
  secondary: UNIVERSITY_PINK,
  onPrimary: '#FFFFFF',
  overlay: 'rgba(23, 43, 54, 0.55)',
  gradients: {
    background: [UNIVERSITY_BLUE, '#6E556C', UNIVERSITY_PINK_ALPHA],
    hero: [UNIVERSITY_BLUE, '#6E556C', UNIVERSITY_PINK],
    primary: [UNIVERSITY_BLUE, UNIVERSITY_PINK],
    accent: [UNIVERSITY_BLUE, UNIVERSITY_PINK],
    subtle: ['#FFFFFF', '#F7F2F5'],
  },
  tones: {
    brand: { fg: UNIVERSITY_BLUE, bg: '#E3EEF3' },
    success: { fg: '#15803D', bg: '#DCFCE7' },
    warning: { fg: '#B45309', bg: '#FEF3C7' },
    info: { fg: UNIVERSITY_BLUE, bg: '#E3EEF3' },
    danger: { fg: UNIVERSITY_PINK, bg: '#F9E6EA' },
    neutral: { fg: '#475569', bg: '#E6ECEF' },
  },
};

export const darkPalette: Palette = {
  bg: '#1B3543',
  surface: '#14222B',
  surfaceAlt: '#1D2F3B',
  border: '#2D4453',
  text: '#F1F5F8',
  textMuted: '#A4B8C4',
  onGradient: '#FFFFFF',
  onGradientMuted: 'rgba(255, 255, 255, 0.84)',
  primary: '#6FA6C2',
  primaryDark: UNIVERSITY_BLUE,
  secondary: '#D47489',
  onPrimary: '#FFFFFF',
  overlay: 'rgba(0, 0, 0, 0.68)',
  gradients: {
    background: ['#1F3D4D', '#4A3344', '#6E2B3A'],
    hero: ['#1F3D4D', '#4A3344', '#6E2B3A'],
    primary: [UNIVERSITY_BLUE, UNIVERSITY_PINK],
    accent: ['#294F63', '#8F3A4D'],
    subtle: ['#14222B', '#1C2D38'],
  },
  tones: {
    brand: { fg: '#8FC1DA', bg: '#1D3947' },
    success: { fg: '#6EE7B7', bg: '#123824' },
    warning: { fg: '#FCD34D', bg: '#3E2C0E' },
    info: { fg: '#93C5FD', bg: '#172B54' },
    danger: { fg: '#F4A3B4', bg: '#4A1D28' },
    neutral: { fg: '#CBD5E1', bg: '#222F3D' },
  },
};

export const spacing = { xs: 4, sm: 8, md: 12, lg: 16, xl: 24, xxl: 32 } as const;
export const radius = { sm: 8, md: 12, lg: 18, xl: 24, pill: 999 } as const;
export const fontSize = { xs: 12, sm: 14, md: 16, lg: 18, xl: 22, xxl: 28, hero: 34 } as const;

/** Content is centred and capped at this width on tablets and the web. */
export const MAX_CONTENT_WIDTH = 960;

export function makeShadows(dark: boolean): { card: ViewStyle; elevated: ViewStyle; glow: ViewStyle } {
  if (Platform.OS === 'web') {
    return {
      card: {
        boxShadow: dark
          ? '0 2px 12px rgba(0, 0, 0, 0.38)'
          : '0 4px 16px rgba(23, 43, 54, 0.14), 0 1px 3px rgba(23, 43, 54, 0.08)',
      } as ViewStyle,
      elevated: {
        boxShadow: dark
          ? '0 14px 36px rgba(0, 0, 0, 0.52)'
          : '0 14px 36px rgba(23, 43, 54, 0.22), 0 4px 12px rgba(23, 43, 54, 0.12)',
      } as ViewStyle,
      glow: {
        boxShadow: dark
          ? '0 8px 22px rgba(174, 72, 94, 0.35)'
          : '0 8px 22px rgba(51, 97, 120, 0.32)',
      } as ViewStyle,
    };
  }

  return {
    card: {
      shadowColor: '#000',
      shadowOffset: { width: 0, height: 2 },
      shadowOpacity: dark ? 0.38 : 0.12,
      shadowRadius: 10,
      elevation: 3,
    },
    elevated: {
      shadowColor: '#000',
      shadowOffset: { width: 0, height: 10 },
      shadowOpacity: dark ? 0.48 : 0.2,
      shadowRadius: 20,
      elevation: 8,
    },
    glow: {
      shadowColor: dark ? UNIVERSITY_PINK : UNIVERSITY_BLUE,
      shadowOffset: { width: 0, height: 6 },
      shadowOpacity: 0.32,
      shadowRadius: 12,
      elevation: 5,
    },
  };
}
