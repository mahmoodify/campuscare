import React, { useState } from 'react';
import { Pressable, Text, TextInput, View, type TextInputProps } from 'react-native';
import { useTheme } from '@/theme/useTheme';
import { Icon } from './Icon';

interface TextFieldProps {
  label: string;
  value: string;
  onChangeText: (text: string) => void;
  icon?: string;
  error?: string;
  secure?: boolean;
  multiline?: boolean;
  maxLength?: number;
  placeholder?: string;
  autoCapitalize?: TextInputProps['autoCapitalize'];
  keyboardType?: TextInputProps['keyboardType'];
  autoComplete?: TextInputProps['autoComplete'];
  onSubmitEditing?: () => void;
  returnKeyType?: TextInputProps['returnKeyType'];
}

export function TextField({ label, value, onChangeText, icon, error, secure, multiline, maxLength, placeholder, autoCapitalize = 'none', keyboardType, autoComplete, onSubmitEditing, returnKeyType }: TextFieldProps) {
  const { colors, radius, spacing, fontSize } = useTheme();
  const [hidden, setHidden] = useState(Boolean(secure));
  const [focused, setFocused] = useState(false);

  return (
    <View style={{ gap: 6 }}>
      <Text style={{ fontSize: fontSize.sm, fontWeight: '700', color: colors.text }}>{label}</Text>
      <View
        style={{
          flexDirection: 'row',
          alignItems: multiline ? 'flex-start' : 'center',
          gap: spacing.sm,
          minHeight: 52,
          paddingHorizontal: spacing.md,
          borderRadius: radius.md,
          borderWidth: 2,
          borderColor: error ? colors.tones.danger.fg : focused ? colors.primary : colors.border,
          backgroundColor: colors.surface,
        }}
      >
        {icon ? (
          <View style={{ paddingTop: multiline ? 14 : 0 }}>
            <Icon name={icon} size={20} color={colors.textMuted} />
          </View>
        ) : null}
        <TextInput
          value={value}
          onChangeText={onChangeText}
          accessibilityLabel={label}
          placeholder={placeholder}
          placeholderTextColor={colors.textMuted}
          secureTextEntry={hidden}
          multiline={multiline}
          maxLength={maxLength}
          autoCapitalize={autoCapitalize}
          autoCorrect={false}
          keyboardType={keyboardType}
          autoComplete={autoComplete}
          onFocus={() => setFocused(true)}
          onBlur={() => setFocused(false)}
          onSubmitEditing={onSubmitEditing}
          returnKeyType={returnKeyType}
          style={{ flex: 1, color: colors.text, fontSize: fontSize.md, paddingVertical: multiline ? 12 : 10, minHeight: multiline ? 88 : undefined, textAlignVertical: multiline ? 'top' : 'center' }}
        />
        {secure ? (
          <Pressable onPress={() => setHidden((h) => !h)} accessibilityRole="button" accessibilityLabel={hidden ? 'Show password' : 'Hide password'} hitSlop={8}>
            <Icon name={hidden ? 'eye-outline' : 'eye-off-outline'} size={20} color={colors.textMuted} />
          </Pressable>
        ) : null}
      </View>
      {error ? (
        <Text accessibilityRole="alert" style={{ color: colors.tones.danger.fg, fontSize: fontSize.xs, fontWeight: '600' }}>
          {error}
        </Text>
      ) : null}
    </View>
  );
}
