import React from 'react';
import { Image, type ImageStyle, type StyleProp } from 'react-native';

const LOGO_COLOR = require('../../assets/campuscare-logo.png');
const LOGO_LIGHT = require('../../assets/campuscare-logo-light.png');

/** Native aspect ratio of the cropped transparent logo (1024 x 441). */
const LOGO_ASPECT_RATIO = 1024 / 441;

interface BrandLogoProps {
  /** 'light' renders crisp white transparent logo for gradient/dark backgrounds; 'color' renders original brand colors for light surfaces. */
  variant?: 'light' | 'color';
  width?: number;
  style?: StyleProp<ImageStyle>;
}

export function BrandLogo({ variant = 'light', width = 240, style }: BrandLogoProps) {
  const height = Math.round(width / LOGO_ASPECT_RATIO);
  return (
    <Image
      source={variant === 'light' ? LOGO_LIGHT : LOGO_COLOR}
      accessibilityLabel="CampusCare"
      accessibilityRole="image"
      resizeMode="contain"
      style={[{ width, height }, style]}
    />
  );
}
