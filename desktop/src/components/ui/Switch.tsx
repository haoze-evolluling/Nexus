import { Icon } from '../Icon';

interface SwitchProps {
  checked: boolean;
}

/** 视觉开关；交互由所在的设置行承担，与 Android 端开关行一致。 */
export function Switch({ checked }: SwitchProps) {
  return (
    <span className="switch" data-checked={checked} aria-hidden="true">
      <span className="switch__thumb">
        <Icon name={checked ? 'check' : 'close'} size={16} />
      </span>
    </span>
  );
}
