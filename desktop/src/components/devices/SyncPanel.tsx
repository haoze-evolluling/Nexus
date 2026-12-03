import { useI18n } from '../../lib/i18n';
import type { Calibration, Device } from '../../types';

interface SyncPanelProps {
  devices: Device[];
  calibration: Record<string, Calibration>;
  phaseOf: (device: Device) => number;
}

const STEPS = [
  { at: 1, key: 'phase.calibrate' },
  { at: 2, key: 'phase.align' },
  { at: 3, key: 'phase.play' },
];

export function SyncPanel({ devices, calibration, phaseOf }: SyncPanelProps) {
  const { t } = useI18n();
  const phases = devices.map(phaseOf);
  const current = phases.length ? Math.min(...phases) : 3;
  const done = current >= 3;

  return (
    <section className="sync-panel" aria-live="polite">
      <div className="sync-panel__head">
        <div>
          <h2 className="sync-panel__title">
            {done ? t('sync.doneTitle') : t('sync.title')}
          </h2>
          <p className="sync-panel__hint">
            {done ? t('sync.doneHint') : t('sync.hint')}
          </p>
        </div>
        <span className="sync-panel__badge">
          {done ? t('devices.session.synced') : t('devices.session.syncing')}
        </span>
      </div>

      <div className="sync-steps">
        {STEPS.map((step, index) => (
          <div key={step.at} style={{ display: 'contents' }}>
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

      <div className="sync-offsets">
        {devices.map((device) => {
          const entry = calibration[device.id];
          return (
            <span className="sync-offset" key={device.id}>
              {t('sync.offset', {
                name: device.name,
                offset: Math.abs(entry?.offsetMs ?? 0),
              })}
            </span>
          );
        })}
      </div>
    </section>
  );
}
