import { BrandMark } from '../BrandMark';
import { useI18n } from '../../lib/i18n';
import type { useWindowFrame } from '../../hooks/useWindowFrame';

type WindowFrame = ReturnType<typeof useWindowFrame>;

interface TitleBarProps {
  frame: WindowFrame;
  connectedCount: number;
}

function MinimizeGlyph() {
  return (
    <svg viewBox="0 0 10 10" aria-hidden="true">
      <path d="M0 5.5h10" />
    </svg>
  );
}

function MaximizeGlyph({ restore }: { restore: boolean }) {
  if (restore) {
    return (
      <svg viewBox="0 0 10 10" aria-hidden="true">
        <rect x="0.5" y="2.5" width="7" height="7" rx="1" />
        <path d="M2.5 2.5V1.5a1 1 0 0 1 1-1h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-1" />
      </svg>
    );
  }
  return (
    <svg viewBox="0 0 10 10" aria-hidden="true">
      <rect x="0.5" y="0.5" width="9" height="9" rx="1" />
    </svg>
  );
}

function CloseGlyph() {
  return (
    <svg viewBox="0 0 10 10" aria-hidden="true">
      <path d="M0.5 0.5l9 9M9.5 0.5l-9 9" />
    </svg>
  );
}

export function TitleBar({ frame, connectedCount }: TitleBarProps) {
  const { t } = useI18n();
  const live = connectedCount > 0;

  return (
    <header className="titlebar" data-tauri-drag-region>
      <div className="brand">
        <BrandMark size={22} />
        <span className="brand__name">{t('app.name')}</span>
      </div>
      <span className="titlebar__divider" aria-hidden="true" />
      <span className="titlebar__tagline">{t('app.tagline')}</span>
      <span className="titlebar__spacer" />

      <span className={`status-chip${live ? ' status-chip--live' : ''}`}>
        <span className="status-chip__dot" aria-hidden="true" />
        {live
          ? t('titlebar.connected', { n: connectedCount })
          : t('titlebar.idle')}
      </span>

      <div className="win-controls">
        <button
          type="button"
          className="win-btn"
          aria-label={t('titlebar.minimize')}
          title={t('titlebar.minimize')}
          onClick={frame.minimize}
        >
          <MinimizeGlyph />
        </button>
        <button
          type="button"
          className="win-btn"
          aria-label={
            frame.maximized ? t('titlebar.restore') : t('titlebar.maximize')
          }
          title={frame.maximized ? t('titlebar.restore') : t('titlebar.maximize')}
          onClick={frame.toggleMaximize}
        >
          <MaximizeGlyph restore={frame.maximized} />
        </button>
        <button
          type="button"
          className="win-btn win-btn--close"
          aria-label={t('titlebar.close')}
          title={t('titlebar.close')}
          onClick={frame.close}
        >
          <CloseGlyph />
        </button>
      </div>
    </header>
  );
}
