import { Button } from '../components/ui/Button';
import { Icon } from '../components/Icon';
import { PageHeader } from '../components/ui/PageHeader';
import { EmptyReceivers } from '../components/devices/EmptyReceivers';
import { ReceiverCard } from '../components/devices/ReceiverCard';
import { SessionCard } from '../components/devices/SessionCard';
import { WarningBanner } from '../components/devices/WarningBanner';
import { useI18n } from '../lib/i18n';
import type { useDevices } from '../hooks/useDevices';
import type { Device, Preferences } from '../types';

type DevicesApi = ReturnType<typeof useDevices>;

interface DevicesPageProps {
  devices: DevicesApi;
  preferences: Preferences;
}

function ReceiverGrid({
  devices,
  api,
  frameMs,
}: {
  devices: Device[];
  api: DevicesApi;
  frameMs: number;
}) {
  return (
    <div className="receiver-grid">
      {devices.map((device) => (
        <ReceiverCard
          key={device.id}
          device={device}
          status={api.connected[device.id]}
          connecting={!!api.connecting[device.id]}
          phase={api.devicePhase(device)}
          frameMs={frameMs}
          onConnect={(item) => void api.connect(item)}
          onDisconnect={(item) => void api.disconnect(item)}
          onRoute={(id, route) => void api.setChannelRoute(id, route)}
          onMicVolume={(id, volume) => void api.setMicVolume(id, volume)}
          onMicMute={(id, muted) => void api.setMicMuted(id, muted)}
        />
      ))}
    </div>
  );
}

/**
 * 接收端页：正在播放的设备排在最前，会话状态与它们同属一组；
 * 附近但未连接的设备另起一组，两组不再混在同一张网格里。
 */
export function DevicesPage({ devices, preferences }: DevicesPageProps) {
  const { t, tb } = useI18n();

  const noticeText = devices.notice
    ? devices.notice.kind === 'backend'
      ? tb(devices.notice.value)
      : t(devices.notice.value, devices.notice.params)
    : '';

  const playing = devices.connectedDevices;
  const nearby = devices.devices.filter((device) => !devices.connected[device.id]);
  const live = devices.connectedCount > 0;

  return (
    <>
      <PageHeader
        title={t('devices.title')}
        subtitle={t('devices.subtitle')}
        actions={
          <Button
            variant="tonal"
            onClick={() => void devices.discover()}
            disabled={devices.scanning}
          >
            {devices.scanning ? (
              <span className="spinner spinner--small" />
            ) : (
              <Icon name="refresh" size={18} />
            )}
            {devices.scanning ? t('devices.scanning') : t('devices.rescan')}
          </Button>
        }
      />

      {noticeText ? (
        <WarningBanner message={noticeText} onClose={devices.clearNotice} />
      ) : null}

      {live ? (
        <section className="group">
          <div className="list-head">
            <h2 className="list-head__title">{t('devices.playing')}</h2>
            <span className="list-head__meta">
              {t('devices.playingCount', { n: playing.length })}
            </span>
          </div>
          <SessionCard
            devices={playing}
            calibration={devices.calibration}
            phaseOf={devices.devicePhase}
            preferences={preferences}
          />
          <ReceiverGrid
            devices={playing}
            api={devices}
            frameMs={preferences.frameMs}
          />
        </section>
      ) : null}

      <section className="group">
        <div className="list-head">
          <h2 className="list-head__title">{t('devices.nearby')}</h2>
          {nearby.length ? (
            <span className="list-head__meta">
              {t('devices.count', { n: nearby.length })}
            </span>
          ) : null}
        </div>

        {nearby.length ? (
          <ReceiverGrid
            devices={nearby}
            api={devices}
            frameMs={preferences.frameMs}
          />
        ) : live ? (
          <p className="list-empty">{t('devices.nearbyEmpty')}</p>
        ) : (
          <EmptyReceivers scanning={devices.scanning} />
        )}
      </section>
    </>
  );
}
