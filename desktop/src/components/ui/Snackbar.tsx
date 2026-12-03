import { Icon } from '../Icon';
import type { SnackbarItem } from '../../hooks/useSnackbar';
import { useI18n } from '../../lib/i18n';

interface SnackbarProps {
  toast: SnackbarItem | null;
  onDismiss: (id: number) => void;
}

export function Snackbar({ toast, onDismiss }: SnackbarProps) {
  const { t } = useI18n();
  if (!toast) return null;
  const error = toast.tone === 'error';

  return (
    <div
      className={`snackbar${error ? ' snackbar--error' : ''}`}
      role={error ? 'alert' : 'status'}
      aria-live={error ? 'assertive' : 'polite'}
    >
      <Icon
        name={error ? 'error' : 'info'}
        size={20}
        filled
        className="snackbar__icon"
      />
      <span className="snackbar__text">{toast.message}</span>
      <button
        type="button"
        className="snackbar__close"
        aria-label={t('common.close')}
        onClick={() => onDismiss(toast.id)}
      >
        <Icon name="close" size={18} />
      </button>
    </div>
  );
}
