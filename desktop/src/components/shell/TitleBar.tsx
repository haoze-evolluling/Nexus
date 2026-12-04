import { useI18n } from '../../lib/i18n';
import type { useWindowFrame } from '../../hooks/useWindowFrame';

type WindowFrame = ReturnType<typeof useWindowFrame>;

interface TitleBarProps {
  frame: WindowFrame;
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

/**
 * 窗口拖拽条：整条可拖动，右侧是窗口控制按钮。
 * 品牌与连接状态都在侧边栏里，页面标题由各页自己的页头承担。
 */
export function TitleBar({ frame }: TitleBarProps) {
  const { t } = useI18n();

  return (
    <header className="titlebar" data-tauri-drag-region>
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
