import { PageHeader } from '../components/ui/PageHeader';
import { AudioQualitySettings } from '../components/settings/AudioQualitySettings';
import { MicOutputSettings } from '../components/settings/MicOutputSettings';
import { useI18n } from '../lib/i18n';
import type { useDevices } from '../hooks/useDevices';
import type { usePreferences } from '../hooks/usePreferences';

type PreferencesApi = ReturnType<typeof usePreferences>;
type DevicesApi = ReturnType<typeof useDevices>;

interface AudioPageProps {
  preferences: PreferencesApi;
  devices: DevicesApi;
}

/** 音频页：音质与手机麦克风去向，独立于通用设置，便于连接前快速调整。 */
export function AudioPage({ preferences, devices }: AudioPageProps) {
  const { t } = useI18n();

  return (
    <>
      <PageHeader title={t('audio.title')} subtitle={t('audio.subtitle')} />
      <div className="settings-column">
        <AudioQualitySettings preferences={preferences} devices={devices} />
        <MicOutputSettings />
      </div>
    </>
  );
}
