import type { ReactNode } from 'react';
import { Icon } from '../Icon';

interface SettingsRowProps {
  icon?: string;
  title?: string;
  description?: ReactNode;
  trailing?: ReactNode;
  note?: ReactNode;
  noteTone?: 'normal' | 'error';
  onClick?: () => void;
  role?: 'switch';
  checked?: boolean;
  className?: string;
  children?: ReactNode;
}

export function SettingsRow({
  icon,
  title,
  description,
  trailing,
  note,
  noteTone = 'normal',
  onClick,
  role,
  checked,
  className = '',
  children,
}: SettingsRowProps) {
  const classes = [
    'settings-row',
    description ? 'settings-row--with-desc' : '',
    onClick ? 'settings-row--interactive' : '',
    className,
  ]
    .filter(Boolean)
    .join(' ');

  const content = (
    <>
      {icon ? (
        <span className="settings-row__icon">
          <Icon name={icon} size={24} />
        </span>
      ) : (
        <span />
      )}
      <span className="settings-row__copy">
        {title ? <span className="settings-row__title">{title}</span> : null}
        {description ? <span className="settings-row__desc">{description}</span> : null}
        {note ? (
          <span
            className={`settings-row__note${
              noteTone === 'error' ? ' settings-row__note--error' : ''
            }`}
          >
            {note}
          </span>
        ) : null}
        {children}
      </span>
      {trailing ? <span className="settings-row__trailing">{trailing}</span> : null}
    </>
  );

  if (onClick) {
    return (
      <button
        type="button"
        className={classes}
        onClick={onClick}
        role={role}
        aria-checked={role === 'switch' ? !!checked : undefined}
      >
        {content}
      </button>
    );
  }

  return <div className={classes}>{content}</div>;
}
