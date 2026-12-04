import { useEffect, useState } from 'react';
import { SettingsGroup } from '../ui/SettingsGroup';
import { SettingsRow } from '../ui/SettingsRow';
import { api } from '../../lib/bridge';
import { useI18n } from '../../lib/i18n';
import type {
  MicOutputDevice,
  MicOutputSelection,
  VirtualMicStatus,
} from '../../types';

/**
 * 手机麦克风在电脑端的输出。麦克风模式要求把音频写进带录音端的虚拟
 * 声卡（Steam Streaming Microphone / VB-Cable 等），其他软件才能把它
 * 当作麦克风；物理扬声器只能监听，无法被会议软件选中。
 */
export function MicOutputSettings() {
  const { t } = useI18n();
  const [devices, setDevices] = useState<MicOutputDevice[]>([]);
  const [selection, setSelection] = useState<MicOutputSelection>({
    id: null,
    name: '',
    auto: true,
    virtualMic: false,
  });
  const [status, setStatus] = useState<VirtualMicStatus | null>(null);
  const [error, setError] = useState('');

  useEffect(() => {
    let cancelled = false;
    Promise.all([
      api.micOutputs(),
      api.getMicOutput(),
      api.virtualMicStatus(),
    ])
      .then(([list, current, virtual]) => {
        if (cancelled) return;
        setDevices(list);
        setSelection(current);
        setStatus(virtual);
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
    setSelection({
      id,
      name: found?.name ?? '',
      auto: id === null,
      virtualMic: found?.isVirtual ?? false,
    });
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
  const virtualMissing = status !== null && !status.available;
  const selectedPhysical = !!selection.id && !selection.virtualMic;

  return (
    <SettingsGroup
      title={t('settings.mic.title')}
      hint={t('settings.mic.hint')}
    >
      <SettingsRow
        icon="mic"
        title={t('settings.mic.output')}
        description={t('settings.mic.outputDesc')}
        note={
          error ||
          (status?.available
            ? t('settings.mic.virtualReady', { name: status.deviceName })
            : status?.driverPresent
              ? t('settings.mic.driverPending')
              : status
                ? t('settings.mic.noVirtual')
                : undefined)
        }
        noteTone={error || virtualMissing ? 'error' : 'normal'}
        trailing={
          <select
            className="select-field"
            aria-label={t('settings.mic.output')}
            value={selection.auto ? '' : selection.id ?? ''}
            onChange={(event) => void change(event.target.value)}
          >
            <option value="">{t('settings.mic.auto')}</option>
            {missing ? (
              <option value={missing.id ?? ''}>
                {missing.name || missing.id}
              </option>
            ) : null}
            {devices.map((device) => (
              <option key={device.id} value={device.id}>
                {device.isVirtual ? `[${t('settings.mic.virtual')}] ` : ''}
                {device.name}
                {device.isDefault ? ` · ${t('settings.mic.systemDefault')}` : ''}
              </option>
            ))}
          </select>
        }
      />
      {selectedPhysical ? (
        <SettingsRow
          icon="warning"
          title={t('settings.mic.physicalTitle')}
          description={t('settings.mic.physicalDesc')}
          noteTone="error"
        />
      ) : null}
      {status?.available ? (
        <SettingsRow
          icon="info"
          description={t('settings.mic.useHint', { name: status.deviceName })}
        />
      ) : (
        <SettingsRow
          icon="download"
          title={t('settings.mic.installTitle')}
          description={t('settings.mic.installDesc')}
        />
      )}
      {selectedPhysical || status?.available ? (
        <SettingsRow icon="headphones" description={t('settings.mic.echoHint')} />
      ) : null}
    </SettingsGroup>
  );
}
