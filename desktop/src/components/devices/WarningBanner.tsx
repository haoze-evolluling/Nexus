import { Icon } from '../Icon';
import { useI18n } from '../../lib/i18n';

interface WarningBannerProps {
  message: string;
  onClose: () => void;
}

export function WarningBanner({ message, onClose }: WarningBannerProps) {
  const { t } = useI18n();
  return (
    <div className="warning-banner" role="status">
      <Icon name="error" size={20} filled />
      <span className="warning-banner__text">{message}</span>
      <button
        type="button"
        className="warning-banner__close"
        aria-label={t('common.close')}
        onClick={onClose}
      >
        <Icon name="close" size={18} />
      </button>
    </div>
  );
}
