import type { ReactNode } from 'react';

interface SettingsGroupProps {
  id?: string;
  title: string;
  hint?: string;
  count?: string;
  children: ReactNode;
  className?: string;
}

export function SettingsGroup({
  id,
  title,
  hint,
  count,
  children,
  className = '',
}: SettingsGroupProps) {
  return (
    <section
      id={id}
      className={`settings-group${className ? ` ${className}` : ''}`}
    >
      <div className="settings-group__head">
        <div>
          <h2 className="settings-group__title">{title}</h2>
          {hint ? <p className="settings-group__hint">{hint}</p> : null}
        </div>
        {count ? <span className="settings-group__count">{count}</span> : null}
      </div>
      <div className="seg-stack">{children}</div>
    </section>
  );
}
