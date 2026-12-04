import { BrandMark } from '../components/BrandMark';
import { Icon } from '../components/Icon';
import { PageHeader } from '../components/ui/PageHeader';
import { SettingsGroup } from '../components/ui/SettingsGroup';
import { SettingsRow } from '../components/ui/SettingsRow';
import { useI18n } from '../lib/i18n';

const CREDITS = [
  { key: 'about.credit.bakasu', icon: 'extension' },
  { key: 'about.credit.miuix', icon: 'blur_on' },
  { key: 'about.credit.material', icon: 'palette' },
  { key: 'about.credit.opus', icon: 'graphic_eq' },
  { key: 'about.credit.micyou', icon: 'mic' },
  { key: 'about.credit.lanaudio', icon: 'wifi' },
  { key: 'about.credit.tauri', icon: 'dns' },
];

export function AboutPage() {
  const { t } = useI18n();

  return (
    <>
      <PageHeader title={t('about.title')} subtitle={t('about.subtitle')} />

      <div className="about-column">
        <section className="about-hero">
          <BrandMark size={72} className="about-mark" />
          <div className="about-hero__copy">
            <div className="about-name">{t('app.name')}</div>
            <div className="about-version">
              {t('about.version', { version: __APP_VERSION__ })}
            </div>
            <p className="about-hero__desc">{t('about.desc')}</p>
          </div>
        </section>

        <div className="about-group">
          <div className="about-card">
            <div className="about-card__title">
              <Icon name="palette" size={18} />
              {t('about.design.title')}
            </div>
            <p className="about-card__body">{t('about.design.body')}</p>
          </div>
        </div>

        <SettingsGroup
          className="about-credits"
          title={t('about.credits.title')}
        >
          {CREDITS.map((credit) => (
            <SettingsRow key={credit.key} icon={credit.icon} title={t(credit.key)} />
          ))}
        </SettingsGroup>

        <div className="about-group">
          <div className="about-card">
            <div className="about-card__title">
              <Icon name="lock" size={18} filled />
              {t('about.privacy.title')}
            </div>
            <p className="about-card__body">{t('about.privacy.body')}</p>
          </div>
        </div>

        <p className="about-footer">{t('about.footer')}</p>
      </div>
    </>
  );
}
