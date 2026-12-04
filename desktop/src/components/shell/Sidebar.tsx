import type { Tab } from '../../types';
import { BrandMark } from '../BrandMark';
import { Icon } from '../Icon';
import { useI18n } from '../../lib/i18n';

interface SidebarProps {
  tab: Tab;
  onTab: (tab: Tab) => void;
  connectedCount: number;
}

const ITEMS: Array<{ tab: Tab; icon: string; key: string }> = [
  { tab: 'devices', icon: 'devices', key: 'nav.devices' },
  { tab: 'audio', icon: 'graphic_eq', key: 'nav.audio' },
  { tab: 'settings', icon: 'tune', key: 'nav.settings' },
  { tab: 'about', icon: 'info', key: 'nav.about' },
];

/**
 * 停靠式全高侧边栏：顶部品牌，中部导航，底部连接状态。
 * 状态只在这里出现一次，标题栏与页面不再重复展示连接数。
 */
export function Sidebar({ tab, onTab, connectedCount }: SidebarProps) {
  const { t } = useI18n();
  const live = connectedCount > 0;

  return (
    <aside className="sidebar">
      <div className="sidebar__brand" data-tauri-drag-region>
        <BrandMark size={34} />
        <span className="sidebar__brand-copy">
          <span className="sidebar__brand-name">{t('app.name')}</span>
          <span className="sidebar__brand-tagline">{t('app.tagline')}</span>
        </span>
      </div>

      <nav className="sidebar__nav" aria-label={t('nav.label')}>
        {ITEMS.map((item) => {
          const active = item.tab === tab;
          return (
            <button
              key={item.tab}
              type="button"
              className="nav-item"
              aria-current={active ? 'page' : undefined}
              onClick={() => onTab(item.tab)}
            >
              <Icon name={item.icon} size={22} filled={active} />
              <span className="nav-item__label">{t(item.key)}</span>
              {item.tab === 'devices' && live ? (
                <span className="nav-item__badge">{connectedCount}</span>
              ) : null}
            </button>
          );
        })}
      </nav>

      <div
        className={`sidebar__status${live ? ' sidebar__status--live' : ''}`}
        role="status"
      >
        <span className="sidebar__status-dot" aria-hidden="true" />
        <span className="sidebar__status-copy">
          <span className="sidebar__status-title">
            {live
              ? t('footer.connected', { n: connectedCount })
              : t('sidebar.status.idle')}
          </span>
          {!live ? (
            <span className="sidebar__status-hint">
              {t('sidebar.status.idleHint')}
            </span>
          ) : null}
        </span>
      </div>
    </aside>
  );
}
