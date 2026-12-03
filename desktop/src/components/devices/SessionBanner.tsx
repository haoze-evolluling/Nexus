import { Icon } from '../Icon';
import { useI18n } from '../../lib/i18n';
import type { Preferences } from '../../types';

interface SessionBannerProps {
  connectedCount: number;
  calibrating: boolean;
  preferences: Preferences;
}

export function SessionBanner({
  connectedCount,
  calibrating,
  preferences,
}: SessionBannerProps) {
  const { t } = useI18n();
  return (
    <section className="session" aria-live="polite">
      <span className="session__dot" aria-hidden="true" />
      <div className="session__copy">
        <div className="session__title">
          {connectedCount === 1
            ? t('devices.session.one')
            : t('devices.session.many', { n: connectedCount })}
        </div>
        <div className="session__meta">
          {t('devices.session.meta', {
            bitrate: Math.round(preferences.bitrate / 1000),
            frame: preferences.frameMs,
          })}
        </div>
      </div>
      <span className="session__state">
        <Icon
          name={calibrating ? 'sync' : 'check_circle'}
          size={15}
          filled
        />
        {calibrating ? t('devices.session.syncing') : t('devices.session.synced')}
      </span>
    </section>
  );
}
