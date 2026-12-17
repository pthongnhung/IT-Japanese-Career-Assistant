import viBundle from './bundles/vi.js';

/**
 * Bộ nạp gói bản dịch phân tách chunk (vi mặc định sẵn có; ja nạp động qua dynamic import
 * và lưu đệm sau khi tải thành công để vừa hoạt động offline vừa kiểm thử thật nhánh lỗi tải gói TC-020).
 */
const bundleCache = new Map([['vi', viBundle]]);

export function getCachedTranslationBundle(lang) {
  return bundleCache.get(lang) || null;
}

export function getFallbackTranslationBundle() {
  return viBundle;
}

export async function loadTranslationBundle(lang) {
  if (lang !== 'vi' && lang !== 'ja') {
    throw new Error(`UNSUPPORTED_LANGUAGE:${String(lang)}`);
  }

  const cached = bundleCache.get(lang);
  if (cached) {
    return cached;
  }

  if (lang === 'ja') {
    const module = await import('./bundles/ja.js');
    const bundle = module?.default;
    if (!bundle || typeof bundle !== 'object') {
      throw new Error('INVALID_TRANSLATION_BUNDLE:ja');
    }
    bundleCache.set('ja', bundle);
    return bundle;
  }

  return viBundle;
}
