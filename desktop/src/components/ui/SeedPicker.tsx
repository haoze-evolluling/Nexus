import type { CSSProperties } from 'react';
import { Icon } from '../Icon';
import { THEME_SEEDS, seedHex } from '../../lib/theme';
import { useI18n } from '../../lib/i18n';

interface SeedPickerProps {
  value: number;
  onChange: (argb: number) => void;
}

export function SeedPicker({ value, onChange }: SeedPickerProps) {
  const { t } = useI18n();

  return (
    <div className="seed-grid" role="radiogroup" aria-label={t('settings.seed.title')}>
      {THEME_SEEDS.map((seed) => {
        const selected = seed.argb === value;
        return (
          <button
            key={seed.key}
            type="button"
            role="radio"
            aria-checked={selected}
            className="seed-option"
            onClick={() => onChange(seed.argb)}
          >
            <span
              className="seed-dot"
              style={{ '--seed': seedHex(seed.argb) } as CSSProperties}
            >
              <Icon name="check" size={14} />
            </span>
            <span className="seed-name">{t(`theme.seed.${seed.key}`)}</span>
          </button>
        );
      })}
    </div>
  );
}
