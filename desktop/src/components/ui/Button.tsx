import type { ButtonHTMLAttributes, ReactNode } from 'react';
import { Icon } from '../Icon';

type Variant = 'filled' | 'tonal' | 'outlined' | 'text';

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: Variant;
  icon?: string;
  small?: boolean;
  danger?: boolean;
  children?: ReactNode;
}

export function Button({
  variant = 'filled',
  icon,
  small = false,
  danger = false,
  className = '',
  children,
  type = 'button',
  ...rest
}: ButtonProps) {
  const classes = [
    'btn',
    `btn--${variant}`,
    small ? 'btn--small' : '',
    danger ? 'btn--danger' : '',
    className,
  ]
    .filter(Boolean)
    .join(' ');

  return (
    <button type={type} className={classes} {...rest}>
      {icon ? <Icon name={icon} size={small ? 16 : 18} /> : null}
      {children}
    </button>
  );
}
