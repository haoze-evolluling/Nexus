import { useI18n } from '../../lib/i18n';
import type { Calibration, Device, Preferences } from '../../types';
import { Icon } from '../Icon';

interface SessionCardProps {
  devices: Device[];
  calibration: Record<string, Calibration>;
  phaseOf: (device: Device) => number;
  preferences: Preferences;
}

const STEPS = [
  { at: 1, key: 'phase.calibrate' },
  { at: 2, key: 'phase.align' },
  { at: 3, key: 'phase.play' },
];

/**
 * 当前会话卡：连接数、音频参数与同步状态合成一块。
 * 校准进行中时在同一张卡里展开步骤与各设备偏差，避免两块信息重复。
 */
export function SessionCard({
  devices,
  calibration,
  phaseOf,
  preferences,
}: SessionCardProps) {
  const { t } = useI18n();
  const phases = devices.map(phaseOf);
  const current = phases.length ? Math.min(...phases) : 3;
  const done = current >= 3;
  const count = devices.length;

  return (
    <section
      className={`session${done ? ' session--synced' : ''}`}
      aria-live="polite"
    >
      <div className="session__head">
        <span className="session__dot" aria-hidden="true" />
        <div className="session__copy">
          <div className="session__title">
            {count === 1
              ? t('devices.session.one')
              : t('devices.session.many', { n: count })}
          </div>
          <div className="session__meta">
            {t('devices.session.meta', {
              bitrate: Math.round(preferences.bitrate / 1000),
              frame: preferences.frameMs,
            })}
          </div>
        </div>
        <span className="session__state">
          <Icon name={done ? 'check_circle' : 'sync'} size={15} filled />
          {done ? t('devices.session.synced') : t('devices.session.syncing')}
        </span>
      </div>

      <div className="sync-steps">
        {STEPS.map((step, index) => (
          <div key={step.at} className="sync-step__cell">
            {index > 0 ? <span className="sync-step__line" /> : null}
            <span
              className={`sync-step ${
                current >= step.at
                  ? current === step.at
                    ? 'sync-step--active'
                    : 'sync-step--done'
                  : ''
              }`}
            >
              <span className="sync-step__node" />
              {t(step.key)}
            </span>
          </div>
        ))}
      </div>

      {done ? null : (
        <div className="session__foot">
          <p className="session__hint">{t('sync.hint')}</p>
          <div className="session__offsets">
            {devices.map((device) => (
              <span className="sync-offset" key={device.id}>
                {t('sync.offset', {
                  name: device.name,
                  offset: Math.abs(calibration[device.id]?.offsetMs ?? 0),
                })}
              </span>
            ))}
          </div>
        </div>
      )}
    </section>
  );
}
