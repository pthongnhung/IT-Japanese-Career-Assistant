export const SUPPORTED_LANGUAGES = Object.freeze(['vi', 'ja']);

export const DEFAULT_PREFERENCES = Object.freeze({
  uiLang: 'vi',
  taskLang: 'ja',
  feedbackLang: 'vi',
  zone: 'Asia/Ho_Chi_Minh',
});

const MAX_ZONE_LENGTH = 64;

const CURATED_ZONES = [
  { id: 'Asia/Ho_Chi_Minh', vi: 'Việt Nam', ja: 'ベトナム', keywords: 'vietnam hcm saigon hanoi vn' },
  { id: 'Asia/Tokyo', vi: 'Nhật Bản', ja: '日本', keywords: 'japan tokyo osaka jp' },
  { id: 'UTC', vi: 'Giờ phối hợp quốc tế', ja: '協定世界時', keywords: 'utc gmt' },
  { id: 'Asia/Singapore', vi: 'Singapore', ja: 'シンガポール', keywords: 'sg singapore' },
  { id: 'Asia/Seoul', vi: 'Hàn Quốc', ja: '韓国', keywords: 'korea seoul kr' },
  { id: 'Asia/Bangkok', vi: 'Thái Lan', ja: 'タイ', keywords: 'thailand bangkok th' },
  { id: 'Asia/Taipei', vi: 'Đài Loan', ja: '台湾', keywords: 'taiwan taipei tw' },
  { id: 'Asia/Hong_Kong', vi: 'Hồng Kông', ja: '香港', keywords: 'hong kong hk' },
  { id: 'Asia/Shanghai', vi: 'Trung Quốc', ja: '中国', keywords: 'china shanghai beijing cn' },
  { id: 'Australia/Sydney', vi: 'Úc (Sydney)', ja: 'オーストラリア (シドニー)', keywords: 'australia sydney au' },
  { id: 'Europe/London', vi: 'Vương quốc Anh (London)', ja: 'イギリス (ロンドン)', keywords: 'uk london britain gb' },
  { id: 'Europe/Berlin', vi: 'Đức (Berlin)', ja: 'ドイツ (ベルリン)', keywords: 'germany berlin de' },
  { id: 'America/New_York', vi: 'Hoa Kỳ (New York)', ja: 'アメリカ (ニューヨーク)', keywords: 'usa us new york est edt' },
  { id: 'America/Los_Angeles', vi: 'Hoa Kỳ (Los Angeles)', ja: 'アメリカ (ロサンゼルス)', keywords: 'usa us los angeles pst pdt' },
];

const CURATED_ZONE_MAP = new Map(CURATED_ZONES.map((item) => [item.id, item]));

const AVAILABLE_IANA_SET = (() => {
  const zones = new Set(CURATED_ZONES.map((z) => z.id));
  if (typeof Intl !== 'undefined' && typeof Intl.supportedValuesOf === 'function') {
    try {
      for (const tz of Intl.supportedValuesOf('timeZone')) {
        zones.add(tz);
      }
    } catch {
      // Giữ danh sách curated nếu môi trường hạn chế Intl.supportedValuesOf
    }
  }
  zones.add('UTC');
  zones.add('Etc/UTC');
  return zones;
})();

export function isValidLanguage(value) {
  return typeof value === 'string' && SUPPORTED_LANGUAGES.includes(value);
}

export function isValidIanaTimeZone(zone) {
  if (typeof zone !== 'string') {
    return false;
  }
  if (!zone || zone.length > MAX_ZONE_LENGTH || zone !== zone.trim()) {
    return false;
  }
  // Từ chối offset cố định như +07:00, GMT+7, UTC+09:00 theo BR-015
  if (/^[+-]\d{2}(:\d{2})?$/.test(zone) || /^(GMT|UTC)[+-]/i.test(zone)) {
    return false;
  }
  return AVAILABLE_IANA_SET.has(zone);
}

export function formatUtcOffset(zone, referenceDate = new Date()) {
  try {
    const formatter = new Intl.DateTimeFormat('en-US', {
      timeZone: zone,
      timeZoneName: 'shortOffset',
    });
    const part = formatter.formatToParts(referenceDate).find((p) => p.type === 'timeZoneName');
    const raw = part?.value || 'GMT';
    if (raw === 'GMT' || raw === 'UTC') {
      return 'UTC+00:00';
    }
    const match = raw.match(/^(?:GMT|UTC)([+-])(\d{1,2})(?::?(\d{2}))?$/);
    if (!match) {
      return raw.replace(/^GMT/, 'UTC');
    }
    const sign = match[1];
    const hours = match[2].padStart(2, '0');
    const minutes = (match[3] || '00').padStart(2, '0');
    return `UTC${sign}${hours}:${minutes}`;
  } catch {
    return 'UTC';
  }
}

export function getTimeZoneOption(zone, lang = 'vi') {
  const safeZone = isValidIanaTimeZone(zone) ? zone : DEFAULT_PREFERENCES.zone;
  const curated = CURATED_ZONE_MAP.get(safeZone);
  const offset = formatUtcOffset(safeZone);
  const regionLabel = curated
    ? lang === 'ja'
      ? curated.ja
      : curated.vi
    : safeZone.replace(/_/g, ' ');

  return {
    id: safeZone,
    offset,
    regionLabel,
    displayLabel: `${regionLabel} (${offset})`,
    searchText: [
      safeZone,
      offset,
      curated?.vi || '',
      curated?.ja || '',
      curated?.keywords || '',
      regionLabel,
    ]
      .join(' ')
      .toLowerCase(),
  };
}

let cachedAllZoneIds = null;

function getOrderedIanaZoneIds() {
  if (cachedAllZoneIds) {
    return cachedAllZoneIds;
  }
  const pinned = CURATED_ZONES.map((z) => z.id);
  const pinnedSet = new Set(pinned);
  const others = Array.from(AVAILABLE_IANA_SET)
    .filter((id) => !pinnedSet.has(id))
    .sort((a, b) => a.localeCompare(b));
  cachedAllZoneIds = [...pinned, ...others];
  return cachedAllZoneIds;
}

export function getTimeZoneOptions(lang = 'vi') {
  return getOrderedIanaZoneIds().map((id) => getTimeZoneOption(id, lang));
}

export function filterTimeZoneOptions(options, query) {
  const normalized = (query || '').trim().toLowerCase();
  if (!normalized) {
    return options;
  }
  const tokens = normalized.split(/\s+/).filter(Boolean);
  return options.filter((opt) => tokens.every((token) => opt.searchText.includes(token)));
}

/**
 * Định dạng thời điểm UTC ISO theo locale (vi-VN / ja-JP) và múi giờ IANA đã chọn
 * mà không thay đổi chuỗi thời điểm UTC gốc của dữ liệu (BR-015, I18N-03).
 */
export function formatTimestampInTimeZone(isoString, lang, timeZone, noDataLabel) {
  if (!isoString) {
    return noDataLabel;
  }
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) {
    return isoString;
  }
  const locale = lang === 'ja' ? 'ja-JP' : 'vi-VN';
  const safeZone = isValidIanaTimeZone(timeZone) ? timeZone : DEFAULT_PREFERENCES.zone;

  return new Intl.DateTimeFormat(locale, {
    timeZone: safeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  }).format(date);
}
