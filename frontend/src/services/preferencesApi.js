import { validatePreferences } from './preferencesStorage.js';
import { API_BASE_URL } from './systemApi.js';

/**
 * API Client chuẩn hợp đồng T004A (API-010 & AUX-005):
 * - GET /api/v1/me/preferences
 * - PUT /api/v1/me/preferences (Idempotency-Key 16–128 ký tự, If-Match hoặc If-None-Match: *)
 *
 * Lưu ý bảo mật (T004C trước T029):
 * - KHÔNG tự gọi các hàm này cho người dùng khách chưa đăng nhập.
 * - KHÔNG hardcode tài khoản hay tự sinh token giả.
 * - Chỉ kích hoạt khi người dùng đã xác thực với AccessJWT thật (T029) hoặc trong kiểm thử mock.
 */
export class PreferencesApiError extends Error {
  constructor({ status, code, messageKey, fields = [], traceId = null, retryable = false }) {
    super(code || `HTTP_${status || 'NETWORK'}`);
    this.name = 'PreferencesApiError';
    this.status = status;
    this.code = code || 'UNKNOWN_ERROR';
    this.messageKey = messageKey || 'preferences.error.unknown';
    this.fields = Array.isArray(fields) ? fields : [];
    this.traceId = traceId;
    this.retryable = Boolean(retryable);
  }

  get isVersionConflict() {
    return this.status === 412 || this.code === 'VERSION_CONFLICT';
  }

  get isIdempotencyConflict() {
    return this.status === 409 || this.code === 'IDEMPOTENCY_CONFLICT';
  }

  get isValidationError() {
    return this.status === 422 || this.code === 'VALIDATION_FAILED';
  }

  get isUnauthorized() {
    return this.status === 401;
  }
}

export function generateIdempotencyKey() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return `ijca-pref-${crypto.randomUUID()}`;
  }
  const randomPart = `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 12)}`;
  return `ijca-pref-${randomPart}`.padEnd(24, '0');
}

async function parseProblemResponse(response) {
  try {
    const body = await response.json();
    if (body && typeof body === 'object') {
      return new PreferencesApiError({
        status: response.status,
        code: body.code,
        messageKey: body.messageKey,
        fields: body.fields,
        traceId: body.traceId,
        retryable: body.retryable,
      });
    }
  } catch {
    // Phản hồi lỗi không phải JSON
  }
  return new PreferencesApiError({
    status: response.status,
    code: `HTTP_${response.status}`,
    messageKey: 'preferences.request.failed',
    retryable: response.status >= 500,
  });
}

export async function fetchAccountPreferences({
  accessToken,
  baseUrl = API_BASE_URL,
  fetchImpl = globalThis.fetch,
} = {}) {
  if (!accessToken) {
    throw new PreferencesApiError({
      status: 401,
      code: 'UNAUTHORIZED',
      messageKey: 'auth.required',
      retryable: false,
    });
  }

  let response;
  try {
    response = await fetchImpl(`${baseUrl.replace(/\/+$/, '')}/api/v1/me/preferences`, {
      method: 'GET',
      headers: {
        Accept: 'application/json',
        Authorization: `Bearer ${accessToken}`,
      },
    });
  } catch {
    throw new PreferencesApiError({
      status: 0,
      code: 'NETWORK_ERROR',
      messageKey: 'preferences.network.error',
      retryable: true,
    });
  }

  if (!response.ok) {
    throw await parseProblemResponse(response);
  }

  const data = await response.json();
  const etag = response.headers.get('ETag');
  return {
    preferences: {
      uiLang: data.uiLang,
      taskLang: data.taskLang,
      feedbackLang: data.feedbackLang,
      zone: data.zone,
    },
    etag,
  };
}

export async function saveAccountPreferences({
  preferences,
  etag = null,
  isCreate = false,
  idempotencyKey = generateIdempotencyKey(),
  accessToken,
  baseUrl = API_BASE_URL,
  fetchImpl = globalThis.fetch,
} = {}) {
  if (!accessToken) {
    throw new PreferencesApiError({
      status: 401,
      code: 'UNAUTHORIZED',
      messageKey: 'auth.required',
      retryable: false,
    });
  }

  const invalidFields = validatePreferences(preferences);
  if (invalidFields.length > 0) {
    throw new PreferencesApiError({
      status: 422,
      code: 'VALIDATION_FAILED',
      messageKey: 'preferences.validation.failed',
      fields: invalidFields,
      retryable: false,
    });
  }

  if (!idempotencyKey || idempotencyKey.length < 16 || idempotencyKey.length > 128) {
    throw new PreferencesApiError({
      status: 400,
      code: 'INVALID_IDEMPOTENCY_KEY',
      messageKey: 'idempotency.key.invalid_length',
      fields: ['Idempotency-Key'],
      retryable: false,
    });
  }

  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${accessToken}`,
    'Idempotency-Key': idempotencyKey,
  };

  // Theo OpenAPI API-010: chỉ gửi một trong hai điều kiện If-Match hoặc If-None-Match: *
  if (isCreate) {
    headers['If-None-Match'] = '*';
  } else if (etag) {
    headers['If-Match'] = etag;
  } else {
    throw new PreferencesApiError({
      status: 412,
      code: 'PRECONDITION_REQUIRED',
      messageKey: 'preferences.precondition.required',
      fields: ['If-Match'],
      retryable: false,
    });
  }

  const payload = {
    uiLang: preferences.uiLang,
    taskLang: preferences.taskLang,
    feedbackLang: preferences.feedbackLang,
    zone: preferences.zone,
  };

  let response;
  try {
    response = await fetchImpl(`${baseUrl.replace(/\/+$/, '')}/api/v1/me/preferences`, {
      method: 'PUT',
      headers,
      body: JSON.stringify(payload),
    });
  } catch {
    throw new PreferencesApiError({
      status: 0,
      code: 'NETWORK_ERROR',
      messageKey: 'preferences.network.error',
      retryable: true,
    });
  }

  if (!response.ok) {
    throw await parseProblemResponse(response);
  }

  const data = await response.json();
  const nextEtag = response.headers.get('ETag');
  return {
    preferences: {
      uiLang: data.uiLang,
      taskLang: data.taskLang,
      feedbackLang: data.feedbackLang,
      zone: data.zone,
    },
    etag: nextEtag,
    idempotencyKey,
  };
}

/**
 * Chỉ đồng bộ tùy chọn khách lên tài khoản khi người dùng chủ động xác nhận (FR-LANG-001 alt flow).
 */
export async function syncGuestPreferencesToAccount({
  guestPreferences,
  userConfirmedSync,
  etag = null,
  isCreate = false,
  idempotencyKey,
  accessToken,
  baseUrl = API_BASE_URL,
  fetchImpl = globalThis.fetch,
}) {
  if (!userConfirmedSync) {
    return { synced: false, reason: 'USER_OPT_OUT' };
  }
  const result = await saveAccountPreferences({
    preferences: guestPreferences,
    etag,
    isCreate,
    idempotencyKey,
    accessToken,
    baseUrl,
    fetchImpl,
  });
  return { synced: true, ...result };
}
