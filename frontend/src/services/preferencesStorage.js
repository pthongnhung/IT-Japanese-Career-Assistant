import {
  DEFAULT_PREFERENCES,
  isValidIanaTimeZone,
  isValidLanguage,
} from '../constants/timezones.js';

export const GUEST_PREFERENCES_STORAGE_KEY = 'ijca.guest.preferences.v1';

/**
 * Chuẩn hóa và chỉ giữ đúng 4 trường tùy chọn hợp lệ.
 * Tuyệt đối không lưu nội dung CV, câu trả lời hay bản nháp biểu mẫu.
 */
export function sanitizePreferences(raw, fallback = DEFAULT_PREFERENCES) {
  const source = raw && typeof raw === 'object' ? raw : {};
  return {
    uiLang: isValidLanguage(source.uiLang) ? source.uiLang : fallback.uiLang,
    taskLang: isValidLanguage(source.taskLang) ? source.taskLang : fallback.taskLang,
    feedbackLang: isValidLanguage(source.feedbackLang) ? source.feedbackLang : fallback.feedbackLang,
    zone: isValidIanaTimeZone(source.zone) ? source.zone : fallback.zone,
  };
}

export function validatePreferences(candidate) {
  const invalidFields = [];
  if (!candidate || typeof candidate !== 'object') {
    return ['uiLang', 'taskLang', 'feedbackLang', 'zone'];
  }
  if (!isValidLanguage(candidate.uiLang)) {
    invalidFields.push('uiLang');
  }
  if (!isValidLanguage(candidate.taskLang)) {
    invalidFields.push('taskLang');
  }
  if (!isValidLanguage(candidate.feedbackLang)) {
    invalidFields.push('feedbackLang');
  }
  if (!isValidIanaTimeZone(candidate.zone)) {
    invalidFields.push('zone');
  }
  return invalidFields;
}

function resolveLocalStorage(storage) {
  if (storage !== undefined) {
    return storage;
  }
  try {
    return globalThis?.localStorage || null;
  } catch {
    return null;
  }
}

export function loadGuestPreferences(storage) {
  const targetStorage = resolveLocalStorage(storage);
  if (!targetStorage) {
    return { ...DEFAULT_PREFERENCES };
  }
  try {
    const rawText = targetStorage.getItem(GUEST_PREFERENCES_STORAGE_KEY);
    if (!rawText) {
      return { ...DEFAULT_PREFERENCES };
    }
    const parsed = JSON.parse(rawText);
    return sanitizePreferences(parsed, DEFAULT_PREFERENCES);
  } catch {
    // Dữ liệu localStorage bị hỏng, bị từ chối truy cập hoặc không hợp lệ -> khôi phục mặc định an toàn
    return { ...DEFAULT_PREFERENCES };
  }
}

export function saveGuestPreferences(preferences, storage) {
  const invalidFields = validatePreferences(preferences);
  if (invalidFields.length > 0) {
    throw new Error(`INVALID_PREFERENCES:${invalidFields.join(',')}`);
  }

  const strictPayload = {
    uiLang: preferences.uiLang,
    taskLang: preferences.taskLang,
    feedbackLang: preferences.feedbackLang,
    zone: preferences.zone,
  };

  let targetStorage = null;
  if (storage !== undefined) {
    targetStorage = storage;
  } else {
    try {
      targetStorage = globalThis?.localStorage || null;
    } catch (err) {
      const storageErr = new Error('STORAGE_WRITE_FAILED');
      storageErr.code = err?.name || 'SECURITY_ERROR';
      throw storageErr;
    }
  }

  if (targetStorage) {
    try {
      targetStorage.setItem(GUEST_PREFERENCES_STORAGE_KEY, JSON.stringify(strictPayload));
    } catch (err) {
      const storageErr = new Error('STORAGE_WRITE_FAILED');
      storageErr.code = err?.name || 'STORAGE_WRITE_FAILED';
      throw storageErr;
    }
  }
  return strictPayload;
}
