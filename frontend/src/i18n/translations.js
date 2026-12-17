import { formatTimestampInTimeZone } from '../constants/timezones.js';
import viBundle from './bundles/vi.js';

export { getCachedTranslationBundle, getFallbackTranslationBundle, loadTranslationBundle } from './loader.js';
export const DEFAULT_TRANSLATIONS = viBundle;

export function formatCheckedTimestamp(isoString, lang, timeZone, noTimestampText) {
  const fallbackNoData = noTimestampText || (lang === 'ja' ? 'データなし' : viBundle.noTimestamp);
  return formatTimestampInTimeZone(isoString, lang, timeZone, fallbackNoData);
}
