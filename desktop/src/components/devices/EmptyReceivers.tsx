import { Icon } from '../Icon';
import { useI18n } from '../../lib/i18n';

interface EmptyReceiversProps {
  scanning: boolean;
}

export function EmptyReceivers({ scanning }: EmptyReceiversProps) {
  const { t } = useI18n();
  return (
    <div className="empty">
      <div className={`empty__orb${scanning ? ' empty__orb--live' : ''}`}>
        <Icon name="graphic_eq" size={38} />
      </div>
      <h3 className="empty__title">
        {scanning ? t('devices.scanning') : t('devices.empty.title')}
      </h3>
      <p className="empty__hint">
        {scanning ? t('devices.empty.scanning') : t('devices.empty.hint')}
      </p>
      {scanning ? (
        <span className="empty__spinner">
          <span className="spinner" />
        </span>
      ) : null}
    </div>
  );
}
