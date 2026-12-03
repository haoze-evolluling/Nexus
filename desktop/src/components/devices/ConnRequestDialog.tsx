import { Button } from '../ui/Button';
import { Dialog } from '../ui/Dialog';
import { Icon } from '../Icon';
import { useI18n } from '../../lib/i18n';
import type { ConnRequest } from '../../types';

interface ConnRequestDialogProps {
  requests: ConnRequest[];
  remember: boolean;
  onRemember: (value: boolean) => void;
  onRespond: (allow: boolean) => void;
}

export function ConnRequestDialog({
  requests,
  remember,
  onRemember,
  onRespond,
}: ConnRequestDialogProps) {
  const { t } = useI18n();
  const request = requests[0];
  if (!request) return null;

  return (
    <Dialog
      title={t('modal.request.title')}
      onClose={() => onRespond(false)}
      actions={
        <>
          <Button variant="text" onClick={() => onRespond(false)}>
            {t('modal.request.deny')}
          </Button>
          <Button variant="filled" onClick={() => onRespond(true)} data-autofocus>
            {t('modal.request.allow')}
          </Button>
        </>
      }
    >
      <p className="dialog__body">{t('modal.request.desc')}</p>
      <div className="dialog__device">
        <span className="dialog__device-icon">
          <Icon name="smartphone" size={24} filled />
        </span>
        <span>
          <span className="dialog__device-name">
            {request.name || t('modal.request.unknown')}
          </span>
          {request.host ? (
            <span className="dialog__device-host mono">{request.host}</span>
          ) : null}
        </span>
      </div>
      {requests.length > 1 ? (
        <p className="dialog__more">
          {t('modal.request.more', { n: requests.length - 1 })}
        </p>
      ) : null}
      <label className="remember">
        <input
          type="checkbox"
          className="m3-checkbox"
          checked={remember}
          onChange={(event) => onRemember(event.target.checked)}
        />
        {t('modal.request.remember')}
      </label>
    </Dialog>
  );
}
