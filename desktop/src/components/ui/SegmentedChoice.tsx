import { Icon } from '../Icon';

export interface ChoiceOption<T extends string | number> {
  value: T;
  label: string;
  disabled?: boolean;
  title?: string;
}

interface SegmentedChoiceProps<T extends string | number> {
  options: ChoiceOption<T>[];
  value: T;
  onChange: (value: T) => void;
  label: string;
  compact?: boolean;
  showCheck?: boolean;
}

export function SegmentedChoice<T extends string | number>({
  options,
  value,
  onChange,
  label,
  compact = false,
  showCheck = false,
}: SegmentedChoiceProps<T>) {
  return (
    <div className="chip-row" role="radiogroup" aria-label={label}>
      {options.map((option) => {
        const selected = option.value === value;
        return (
          <button
            key={String(option.value)}
            type="button"
            role="radio"
            aria-checked={selected}
            disabled={option.disabled}
            title={option.title}
            className={`chip${compact ? ' chip--compact' : ''}`}
            onClick={() => onChange(option.value)}
          >
            {showCheck && selected ? <Icon name="check" size={16} /> : null}
            {option.label}
          </button>
        );
      })}
    </div>
  );
}
