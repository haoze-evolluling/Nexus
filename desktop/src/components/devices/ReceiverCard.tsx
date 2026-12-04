import { Button } from '../ui/Button';
import { Icon } from '../Icon';
import { SegmentedChoice } from '../ui/SegmentedChoice';
import { useI18n } from '../../lib/i18n';
import type { ChannelRoute, Device, DeviceStatus } from '../../types';

interface ReceiverCardProps {
  device: Device;
  status?: DeviceStatus;
  connecting: boolean;
  phase: number;
  frameMs: number;
  onConnect: (device: Device) => void;
  onDisconnect: (device: Device) => void;
  onRoute: (deviceId: string, route: ChannelRoute) => void;
  onMicVolume: (deviceId: string, volume: number) => void;
  onMicMute: (deviceId: string, muted: boolean) => void;
}

export function ReceiverCard({
  device,
  status,
  connecting,
  phase,
  frameMs,
  onConnect,
  onDisconnect,
  onRoute,
  onMicVolume,
  onMicMute,
}: ReceiverCardProps) {
  const { t } = useI18n();
  const connected = !!status;
  const microphone = (status?.mode ?? device.mode) === 'microphone';
  const modeLabel = microphone
    ? t('devices.mode.microphone')
    : t('devices.mode.speaker');
  const unsupported = !device.supportedFrameMs.includes(frameMs);
  const supported = device.supportedFrameMs.length
    ? device.supportedFrameMs.join(' / ')
    : '10';

  const statusLabel = connected
    ? phase < 3
      ? `${t('devices.status.connected')} · ${t('devices.session.syncing')}`
      : t('devices.status.connected')
    : connecting
      ? t('devices.status.awaiting')
      : t('devices.status.online');

  const dotClass = connected
    ? 'state-dot state-dot--live'
    : connecting
      ? 'state-dot state-dot--busy'
      : 'state-dot';

  const volume = Math.round((status?.micVolume ?? 800) / 10);

  return (
    <article className={`receiver${connected ? ' receiver--connected' : ''}`}>
      <div className="receiver__head">
        <span className="receiver__icon">
          <Icon name={microphone ? 'mic' : 'headphones'} size={22} filled />
        </span>
        <div className="receiver__copy">
          <div className="receiver__name">{device.name}</div>
          <div className="receiver__host">
            <Icon name={device.host ? 'lan' : 'link'} size={13} />
            {device.host || t('devices.inboundOnly')}
            <span className="receiver__mode">{modeLabel}</span>
          </div>
        </div>
        <div className="receiver__action">
          {connected ? (
            <Button variant="outlined" small onClick={() => onDisconnect(device)}>
              {t('device.disconnect')}
            </Button>
          ) : connecting ? (
            <span className="receiver__pending">
              <span className="spinner spinner--small" />
              {t('device.waiting')}
            </span>
          ) : (
            <Button
              variant="filled"
              small
              disabled={unsupported}
              title={
                unsupported
                  ? t('devices.unsupported', { frame: frameMs })
                  : undefined
              }
              onClick={() => onConnect(device)}
            >
              {t('device.connect')}
            </Button>
          )}
        </div>
      </div>

      <div className="receiver__foot">
        <span className="receiver__status">
          <span className={dotClass} />
          {statusLabel}
        </span>
        {connected && status ? (
          <span className="receiver__meta">
            {`${Math.round(status.bitrate / 1000)} kbps · ${status.frameMs} ms`}
          </span>
        ) : (
          <span
            className={`receiver__meta${unsupported ? ' receiver__meta--warn' : ''}`}
          >
            {unsupported
              ? t('devices.unsupported', { frame: frameMs })
              : t('device.supports', { frames: supported })}
          </span>
        )}
      </div>

      {connected && status && !microphone ? (
        <div className="receiver__controls">
          <div className="receiver__control-row">
            <span className="receiver__control-label">{t('devices.channel')}</span>
            <SegmentedChoice
              compact
              label={t('devices.channel')}
              value={status.channelRoute}
              onChange={(route) => onRoute(device.id, route)}
              options={[
                { value: 'stereo', label: t('channel.stereo') },
                { value: 'left', label: t('channel.left') },
                { value: 'right', label: t('channel.right') },
              ]}
            />
          </div>
        </div>
      ) : null}

      {connected && status && microphone ? (
        <div className="receiver__controls">
          <div className="receiver__control-row">
            <span className="receiver__control-label">{t('devices.mic')}</span>
            {status.micActive ? (
              <Button
                variant="text"
                small
                onClick={() => onMicMute(device.id, !status.micMuted)}
              >
                {status.micMuted ? t('devices.micUnmute') : t('devices.micMute')}
              </Button>
            ) : (
              <span className="receiver__meta">{t('devices.micOff')}</span>
            )}
          </div>
          {status.micActive ? (
            <>
              <div className="receiver__mic-row">
                <Icon name="mic" size={16} />
                <input
                  className="slider"
                  type="range"
                  min={0}
                  max={100}
                  step={1}
                  value={volume}
                  aria-label={t('devices.micVolume')}
                  onChange={(event) =>
                    onMicVolume(device.id, Number(event.target.value) * 10)
                  }
                />
                <span className="receiver__meta">{volume}%</span>
              </div>
              <div className="receiver__mic-level">
                <span className="receiver__control-label">
                  {t('devices.micLevel')}
                </span>
                <progress
                  className="receiver__level"
                  max={1000}
                  value={status.micLevel ?? 0}
                  aria-label={t('devices.micLevel')}
                />
              </div>
            </>
          ) : null}
          <span className="receiver__hint">{t('devices.micHint')}</span>
        </div>
      ) : null}
    </article>
  );
}
