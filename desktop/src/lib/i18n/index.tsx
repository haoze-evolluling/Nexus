import {
  createContext,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import type { LanguagePref, Locale } from '../../types';
import { en } from './en';
import { zh, type MessageKey } from './zh';

type Param = string | number;
type Values = Record<string, Param>;
type Dictionary = Record<MessageKey, string>;

const storageKey = 'nexus.desktop.language.v1';
const MSG_PREFIX = 'nxmsg:';

const dictionaries: Record<Locale, Dictionary> = { zh, en };

interface I18nValue {
  locale: Locale;
  pref: LanguagePref;
  setPref: (pref: LanguagePref) => void;
  t: (key: string, params?: Values) => string;
  tb: (raw: string) => string;
}

const I18nContext = createContext<I18nValue | null>(null);

function detectLocale(): Locale {
  return navigator.language.toLowerCase().startsWith('zh') ? 'zh' : 'en';
}

function format(template: string, params?: Values): string {
  if (!params) return template;
  return template.replace(/\{(\w+)\}/g, (match, name: string) =>
    name in params ? String(params[name]) : match
  );
}

function loadPref(): LanguagePref {
  const raw = localStorage.getItem(storageKey);
  return raw === 'zh' || raw === 'en' ? raw : 'system';
}

export function I18nProvider({ children }: { children: ReactNode }) {
  const [pref, setPref] = useState<LanguagePref>(loadPref);
  const [systemLocale, setSystemLocale] = useState<Locale>(detectLocale);

  useEffect(() => {
    const media = window.matchMedia('(prefers-color-scheme: dark)');
    const onChange = () => setSystemLocale(detectLocale());
    window.addEventListener('languagechange', onChange);
    media.addEventListener('change', onChange);
    return () => {
      window.removeEventListener('languagechange', onChange);
      media.removeEventListener('change', onChange);
    };
  }, []);

  useEffect(() => {
    localStorage.setItem(storageKey, pref);
  }, [pref]);

  const locale = pref === 'system' ? systemLocale : pref;

  useEffect(() => {
    document.documentElement.lang = locale === 'zh' ? 'zh-CN' : 'en';
  }, [locale]);

  const value = useMemo<I18nValue>(() => {
    const dict = dictionaries[locale];
    const t = (key: string, params?: Values) => {
      const template = dict[key as MessageKey] ?? key;
      return format(template, params);
    };
    const tb = (raw: string) => {
      if (!raw) return '';
      if (!raw.startsWith(MSG_PREFIX)) return raw;
      const body = raw.slice(MSG_PREFIX.length);
      const split = body.indexOf(':');
      const code = split < 0 ? body : body.slice(0, split);
      const detail = split < 0 ? '' : body.slice(split + 1);
      const key = `backend.${code}`;
      if (!(key in dict)) return detail || body;
      return format(dict[key as MessageKey], { p: detail });
    };
    return { locale, pref, setPref, t, tb };
  }, [locale, pref]);

  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>;
}

export function useI18n(): I18nValue {
  const value = useContext(I18nContext);
  if (!value) throw new Error('useI18n must be used inside I18nProvider');
  return value;
}
