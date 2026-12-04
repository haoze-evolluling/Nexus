import { Button } from '../components/ui/Button';
import { Icon } from '../components/Icon';
import { PageHeader } from '../components/ui/PageHeader';
import { EmptyReceivers } from '../components/devices/EmptyReceivers';
import { ReceiverCard } from '../components/devices/ReceiverCard';
import { SessionBanner } from '../components/devices/SessionBanner';
import { SyncPanel } from '../components/devices/SyncPanel';
import { WarningBanner } from '../components/devices/WarningBanner';
import { useI18n } from '../lib/i18n';
import type { useDevices } from '../hooks/useDevices';
import type { Preferences } from '../types';

type DevicesApi = ReturnType<typeof useDevices>;

interface DevicesPageProps {
  devices: DevicesApi;
  preferences: Preferences;
}

export function DevicesPage({ devices, preferences }: DevicesPageProps) {
  const { t, tb } = useI18n();

  const noticeText = devices.notice
    ? devices.notice.kind === 'backend'
      ? tb(devices.notice.value)
      : t(devices.notice.value, devices.notice.params)
    : '';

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

      {devices.connectedCount > 0 ? (
        <SessionBanner
          connectedCount={devices.connectedCount}
          calibrating={devices.calibratingCount > 0}
          preferences={preferences}
        />
      ) : null}

      {devices.showSyncPanel && devices.connectedDevices.length ? (
        <SyncPanel
          devices={devices.connectedDevices}
          calibration={devices.calibration}
          phaseOf={devices.devicePhase}
        />
      ) : null}

      <div className="list-head">
        <h2 className="list-head__title">{t('devices.nearby')}</h2>
        {devices.devices.length ? (
          <span className="list-head__meta">
            {t('devices.count', { n: devices.devices.length })}
          </span>
        ) : null}
      </div>

      {devices.devices.length ? (
        <div className="receiver-grid">
          {devices.devices.map((device) => (
            <ReceiverCard
              key={device.id}
              device={device}
              status={devices.connected[device.id]}
              connecting={!!devices.connecting[device.id]}
              phase={devices.devicePhase(device)}
              frameMs={preferences.frameMs}
              onConnect={(item) => void devices.connect(item)}
              onDisconnect={(item) => void devices.disconnect(item)}
              onRoute={(id, route) => void devices.setChannelRoute(id, route)}
              onMicVolume={(id, volume) => void devices.setMicVolume(id, volume)}
              onMicMute={(id, muted) => void devices.setMicMuted(id, muted)}
            />
          ))}
        </div>
      ) : (
        <EmptyReceivers scanning={devices.scanning} />
      )}
    </>
  );
}
