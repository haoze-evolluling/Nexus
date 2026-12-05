import { SegmentedChoice } from '../ui/SegmentedChoice';
import { SettingsGroup } from '../ui/SettingsGroup';
import { SettingsRow } from '../ui/SettingsRow';
import { BITRATES, FRAME_SIZES } from '../../lib/audio';
import { useI18n } from '../../lib/i18n';
import type { useDevices } from '../../hooks/useDevices';
import type { usePreferences } from '../../hooks/usePreferences';

type PreferencesApi = ReturnType<typeof usePreferences>;
type DevicesApi = ReturnType<typeof useDevices>;

interface AudioQualitySettingsProps {
  preferences: PreferencesApi;
  devices: DevicesApi;
}

/** 连接时使用的初始音质参数；已连接时帧时长受接收端能力限制。 */
export function AudioQualitySettings({
  preferences,
  devices,
}: AudioQualitySettingsProps) {
  const { t } = useI18n();
  const prefs = preferences.preferences;
  const connected = devices.connectedCount > 0;
  const locked = connected && !devices.frameAvailable;

  return (
    <SettingsGroup title={t('settings.audio.title')} hint={t('settings.audio.hint')}>
      <SettingsRow
        icon="graphic_eq"
        title={t('settings.bitrate.title')}
        description={t('settings.bitrate.desc')}
        trailing={
          <SegmentedChoice
            label={t('settings.bitrate.title')}
            showCheck
            value={prefs.bitrate}
            onChange={(bitrate) => preferences.touch({ bitrate })}
            options={BITRATES.map((bitrate) => ({
              value: bitrate,
              label: `${bitrate / 1000} kbps`,
            }))}
          />
        }
      />
      <SettingsRow
        icon="timer"
        title={t('settings.frame.title')}
        description={t('settings.frame.desc')}
        note={locked ? t('settings.frame.disabled') : undefined}
        noteTone="error"
        trailing={
          <SegmentedChoice
            label={t('settings.frame.title')}
            showCheck
            value={prefs.frameMs}
            onChange={(frameMs) => preferences.touch({ frameMs })}
            options={FRAME_SIZES.map((frame) => {
              const supported = devices.supportedFrames.includes(frame);
              return {
                value: frame,
                label: `${frame} ms`,
                disabled: !supported,
                title: !supported && connected ? t('settings.frame.inUse') : undefined,
              };
            })}
          />
        }
      />
    </SettingsGroup>
  );
}
