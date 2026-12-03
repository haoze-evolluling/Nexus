import {
  Hct,
  MaterialDynamicColors,
  SchemeTonalSpot,
  type DynamicColor,
  type DynamicScheme,
} from '@material/material-color-utilities';
import type { ThemeMode } from '../types';

/**
 * 安卓端 ThemeColorStyle 的种子色。桌面端沿用同一组色相，
 * 以 TonalSpot + 2021 取色规格生成完整的 Material 3 色板。
 */
export const THEME_SEEDS = [
  { key: 'indigo', argb: 0xff3f51b5 },
  { key: 'blue', argb: 0xff00639c },
  { key: 'cyan', argb: 0xff006a64 },
  { key: 'green', argb: 0xff3b693a },
  { key: 'amber', argb: 0xff795900 },
  { key: 'orange', argb: 0xff944b00 },
  { key: 'pink', argb: 0xff934164 },
  { key: 'purple', argb: 0xff6750a4 },
  { key: 'slate', argb: 0xff4c616c },
] as const;

export const DEFAULT_SEED = 0xff6750a4;

const TOKENS: Record<string, DynamicColor> = {
  primary: MaterialDynamicColors.primary,
  'on-primary': MaterialDynamicColors.onPrimary,
  'primary-container': MaterialDynamicColors.primaryContainer,
  'on-primary-container': MaterialDynamicColors.onPrimaryContainer,
  secondary: MaterialDynamicColors.secondary,
  'on-secondary': MaterialDynamicColors.onSecondary,
  'secondary-container': MaterialDynamicColors.secondaryContainer,
  'on-secondary-container': MaterialDynamicColors.onSecondaryContainer,
  tertiary: MaterialDynamicColors.tertiary,
  'on-tertiary': MaterialDynamicColors.onTertiary,
  'tertiary-container': MaterialDynamicColors.tertiaryContainer,
  'on-tertiary-container': MaterialDynamicColors.onTertiaryContainer,
  error: MaterialDynamicColors.error,
  'on-error': MaterialDynamicColors.onError,
  'error-container': MaterialDynamicColors.errorContainer,
  'on-error-container': MaterialDynamicColors.onErrorContainer,
  background: MaterialDynamicColors.background,
  'on-background': MaterialDynamicColors.onBackground,
  surface: MaterialDynamicColors.surface,
  'on-surface': MaterialDynamicColors.onSurface,
  'surface-variant': MaterialDynamicColors.surfaceVariant,
  'on-surface-variant': MaterialDynamicColors.onSurfaceVariant,
  'surface-dim': MaterialDynamicColors.surfaceDim,
  'surface-bright': MaterialDynamicColors.surfaceBright,
  'surface-container-lowest': MaterialDynamicColors.surfaceContainerLowest,
  'surface-container-low': MaterialDynamicColors.surfaceContainerLow,
  'surface-container': MaterialDynamicColors.surfaceContainer,
  'surface-container-high': MaterialDynamicColors.surfaceContainerHigh,
  'surface-container-highest': MaterialDynamicColors.surfaceContainerHighest,
  outline: MaterialDynamicColors.outline,
  'outline-variant': MaterialDynamicColors.outlineVariant,
  'inverse-surface': MaterialDynamicColors.inverseSurface,
  'inverse-on-surface': MaterialDynamicColors.inverseOnSurface,
  'inverse-primary': MaterialDynamicColors.inversePrimary,
  shadow: MaterialDynamicColors.shadow,
  scrim: MaterialDynamicColors.scrim,
  'surface-tint': MaterialDynamicColors.surfaceTint,
};

export interface Palette {
  dark: boolean;
  colors: Record<string, string>;
}

function hex(argb: number): string {
  return `#${(argb >>> 0).toString(16).padStart(8, '0').slice(-6)}`;
}

function readColors(scheme: DynamicScheme): Record<string, string> {
  const entries = Object.entries(TOKENS).map(
    ([name, color]) => [name, hex(color.getArgb(scheme))] as const
  );
  return Object.fromEntries(entries);
}

export function paletteFor(seed: number, dark: boolean): Palette {
  const scheme = new SchemeTonalSpot(Hct.fromInt(seed), dark, 0, '2021');
  return { dark, colors: readColors(scheme) };
}

export function resolveDark(mode: ThemeMode): boolean {
  if (mode !== 'system') return mode === 'dark';
  return window.matchMedia('(prefers-color-scheme: dark)').matches;
}

export function applyPalette(palette: Palette): void {
  const root = document.documentElement;
  for (const [name, value] of Object.entries(palette.colors)) {
    root.style.setProperty(`--md-${name}`, value);
  }
  root.dataset.theme = palette.dark ? 'dark' : 'light';
  root.style.colorScheme = palette.dark ? 'dark' : 'light';
  const meta = document.querySelector('meta[name="color-scheme"]');
  if (meta) meta.setAttribute('content', palette.dark ? 'dark' : 'light');
}

export function seedHex(argb: number): string {
  return hex(argb);
}
