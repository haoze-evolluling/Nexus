import { useEffect, useState } from 'react';
import { SettingsGroup } from '../ui/SettingsGroup';
import { SettingsRow } from '../ui/SettingsRow';
import { api } from '../../lib/bridge';
import { useI18n } from '../../lib/i18n';
import type { MicOutputDevice, MicOutputSelection } from '../../types';

/**
 * 手机麦克风在电脑端的监听输出。选虚拟声卡（如 VB-Cable）时，其他
 * 会议/游戏软件可以把它当麦克风使用。
 */
export function MicOutputSettings() {
  const { t } = useI18n();
  const [devices, setDevices] = useState<MicOutputDevice[]>([]);
  const [selection, setSelection] = useState<MicOutputSelection>({
    id: null,
    name: '',
  });
  const [error, setError] = useState('');

  useEffect(() => {
    let cancelled = false;
    Promise.all([api.micOutputs(), api.getMicOutput()])
      .then(([list, current]) => {
        if (cancelled) return;
        setDevices(list);
        setSelection(current);
      })
      .catch(() => {
        if (!cancelled) setError(t('settings.mic.unavailable'));
      });
    return () => {
      cancelled = true;
    };
  }, [t]);

  const change = async (value: string) => {
    const id = value || null;
    const found = devices.find((device) => device.id === value);
    setSelection({ id, name: found?.name ?? '' });
    setError('');
    try {
      await api.setMicOutput(id);
    } catch {
      setError(t('settings.mic.unavailable'));
    }
  };

  const missing =
    selection.id && !devices.some((device) => device.id === selection.id)
      ? selection
      : null;

  return (
    <SettingsGroup title={t('settings.mic.title')} hint={t('settings.mic.hint')}>
      <SettingsRow
        icon="graphic_eq"
        title={t('settings.mic.output')}
        description={t('settings.mic.outputDesc')}
        note={error || undefined}
        noteTone={error ? 'error' : 'normal'}
        trailing={
          <select
            className="select-field"
            aria-label={t('settings.mic.output')}
            value={selection.id ?? ''}
            onChange={(event) => void change(event.target.value)}
          >
            <option value="">{t('settings.mic.default')}</option>
            {missing ? (
              <option value={missing.id ?? ''}>
                {missing.name || missing.id}
              </option>
            ) : null}
            {devices.map((device) => (
              <option key={device.id} value={device.id}>
                {device.name}
                {device.isDefault ? ` · ${t('settings.mic.systemDefault')}` : ''}
              </option>
            ))}
          </select>
        }
      />
      <SettingsRow icon="info" description={t('settings.mic.echoHint')} />
    </SettingsGroup>
  );
}
