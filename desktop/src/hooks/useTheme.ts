import { useEffect, useLayoutEffect, useMemo, useState } from 'react';
import { getCurrentWindow } from '@tauri-apps/api/window';
import { runningInTauri } from '../lib/bridge';
import { applyPalette, paletteFor } from '../lib/theme';
import type { ThemeMode } from '../types';

export function useTheme(mode: ThemeMode, seed: number) {
  const [systemDark, setSystemDark] = useState(
    () => window.matchMedia('(prefers-color-scheme: dark)').matches
  );

  useEffect(() => {
    const media = window.matchMedia('(prefers-color-scheme: dark)');
    const onChange = () => setSystemDark(media.matches);
    media.addEventListener('change', onChange);
    return () => media.removeEventListener('change', onChange);
  }, []);

  const dark = mode === 'system' ? systemDark : mode === 'dark';
  const palette = useMemo(() => paletteFor(seed, dark), [seed, dark]);

  useLayoutEffect(() => {
    applyPalette(palette);
  }, [palette]);

  useEffect(() => {
    if (!runningInTauri) return;
    getCurrentWindow()
      .setTheme(mode === 'system' ? null : mode)
      .catch(() => {});
  }, [mode]);

  return dark;
}
