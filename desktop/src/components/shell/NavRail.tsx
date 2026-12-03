import type { Tab } from '../../types';
import { Icon } from '../Icon';
import { useI18n } from '../../lib/i18n';

interface NavRailProps {
  tab: Tab;
  onTab: (tab: Tab) => void;
  connectedCount: number;
}

const ITEMS: Array<{ tab: Tab; icon: string; key: string }> = [
  { tab: 'devices', icon: 'graphic_eq', key: 'nav.devices' },
  { tab: 'settings', icon: 'tune', key: 'nav.settings' },
  { tab: 'about', icon: 'info', key: 'nav.about' },
];

export function NavRail({ tab, onTab, connectedCount }: NavRailProps) {
  const { t } = useI18n();

  return (
    <nav className="nav-rail" aria-label={t('nav.label')}>
      {ITEMS.map((item) => {
        const active = item.tab === tab;
        return (
          <button
            key={item.tab}
            type="button"
            className="rail-item"
            aria-current={active ? 'page' : undefined}
            onClick={() => onTab(item.tab)}
          >
            <Icon
              name={item.icon}
              size={24}
              filled={active}
              className="rail-item__icon"
            />
            <span className="rail-item__label">{t(item.key)}</span>
          </button>
        );
      })}
      <div
        className="rail-status"
        title={
          connectedCount > 0
            ? t('footer.connected', { n: connectedCount })
            : t('titlebar.idle')
        }
      >
        <span
          className={`rail-status__dot${
            connectedCount > 0 ? ' rail-status__dot--live' : ''
          }`}
        />
        <span className="rail-status__count">
          {connectedCount > 0 ? connectedCount : '—'}
        </span>
      </div>
    </nav>
  );
}
