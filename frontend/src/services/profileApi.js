import { API_BASE_URL } from './systemApi.js';

/**
 * API Client chuẩn hợp đồng T006 (FR-PRO-002: AUX-006 GET /api/v1/me/profile & API-012 PUT /api/v1/me/profile).
 *
 * Bảo mật & hợp đồng:
 * - Không gửi ownerId / userId từ client.
 * - Tạo phiên bản đầu tiên (chưa có ETag): chỉ gửi If-None-Match: *.
 * - Cập nhật phiên bản hiện có: chỉ gửi If-Match: "vN".
 * - Luôn gửi Idempotency-Key 16–128 ký tự; giữ cùng khóa khi thử lại cùng payload/ETag.
 */
export class ProfileApiError extends Error {
  constructor({ status, code, messageKey, fields = [], traceId = null, retryable = false }) {
    super(code || `HTTP_${status || 'NETWORK'}`);
    this.name = 'ProfileApiError';
    this.status = status;
    this.code = code || 'UNKNOWN_ERROR';
    this.messageKey = messageKey || 'profile.request.failed';
    this.fields = Array.isArray(fields) ? fields : [];
    this.traceId = traceId;
    this.retryable = Boolean(retryable);
  }

  get isValidationError() {
    return this.status === 422 || this.code === 'VALIDATION_FAILED';
  }

  get isVersionConflict() {
    return this.status === 412 || this.code === 'VERSION_CONFLICT';
  }

  get isIdempotencyConflict() {
    return this.status === 409 || this.code === 'IDEMPOTENCY_CONFLICT';
  }

  get isUnauthorized() {
    return this.status === 401;
  }

  get isForbidden() {
    return this.status === 403;
  }

  get isNotFound() {
    return this.status === 404;
  }

  get isNetworkError() {
    return this.status === 0 || this.code === 'NETWORK_ERROR';
  }

  get isServerError() {
    return this.status >= 500;
  }
}

export function generateProfileIdempotencyKey() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return `ijca-profile-${crypto.randomUUID()}`;
  }
  const randomPart = `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 12)}`;
  return `ijca-profile-${randomPart}`.padEnd(28, '0');
}

export function buildProfileRequestSignature({ payload, isCreate, etag }) {
  return JSON.stringify({
    sections: payload?.sections || [],
    confirmedIds: payload?.confirmedIds || [],
    mode: isCreate ? 'CREATE' : 'UPDATE',
    etag: isCreate ? '*' : etag || '',
  });
}

async function parseProblemResponse(response) {
  try {
    const body = await response.json();
    if (body && typeof body === 'object') {
      return new ProfileApiError({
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
  return new ProfileApiError({
    status: response.status,
    code: `HTTP_${response.status}`,
    messageKey: 'profile.request.failed',
    retryable: response.status >= 500,
  });
}

export async function fetchCurrentProfile({
  accessToken,
  baseUrl = API_BASE_URL,
  fetchImpl = globalThis.fetch,
} = {}) {
  if (!accessToken) {
    throw new ProfileApiError({
      status: 401,
      code: 'UNAUTHORIZED',
      messageKey: 'auth.required',
      retryable: false,
    });
  }

  let response;
  try {
    response = await fetchImpl(`${baseUrl.replace(/\/+$/, '')}/api/v1/me/profile`, {
      method: 'GET',
      headers: {
        Accept: 'application/json',
        Authorization: `Bearer ${accessToken}`,
      },
    });
  } catch {
    throw new ProfileApiError({
      status: 0,
      code: 'NETWORK_ERROR',
      messageKey: 'profile.network.error',
      retryable: true,
    });
  }

  if (!response.ok) {
    throw await parseProblemResponse(response);
  }

  let data;
  try {
    data = await response.json();
  } catch {
    throw new ProfileApiError({
      status: 502,
      code: 'INVALID_RESPONSE',
      messageKey: 'profile.response.invalid',
      retryable: true,
    });
  }

  const etag = response.headers.get('ETag') || (data?.revision >= 1 ? `"v${data.revision}"` : null);
  return { data, etag };
}

export async function saveProfile({
  payload,
  isCreate = false,
  etag = null,
  idempotencyKey = generateProfileIdempotencyKey(),
  accessToken,
  baseUrl = API_BASE_URL,
  fetchImpl = globalThis.fetch,
} = {}) {
  if (!accessToken) {
    throw new ProfileApiError({
      status: 401,
      code: 'UNAUTHORIZED',
      messageKey: 'auth.required',
      retryable: false,
    });
  }

  const trimmedKey = typeof idempotencyKey === 'string' ? idempotencyKey.trim() : '';
  if (trimmedKey.length < 16 || trimmedKey.length > 128) {
    throw new ProfileApiError({
      status: 400,
      code: 'INVALID_IDEMPOTENCY_KEY',
      messageKey: 'idempotency.key.invalid_length',
      fields: ['Idempotency-Key'],
      retryable: false,
    });
  }

  const hasEtag = typeof etag === 'string' && etag.trim().length > 0;
  if (isCreate && hasEtag) {
    throw new ProfileApiError({
      status: 400,
      code: 'INVALID_PRECONDITION_HEADERS',
      messageKey: 'precondition.mutually_exclusive',
      fields: ['If-Match', 'If-None-Match'],
      retryable: false,
    });
  }
  if (!isCreate && !hasEtag) {
    throw new ProfileApiError({
      status: 412,
      code: 'PRECONDITION_REQUIRED',
      messageKey: 'profile.precondition.required',
      fields: ['If-Match'],
      retryable: false,
    });
  }

  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${accessToken}`,
    'Idempotency-Key': trimmedKey,
  };
  if (isCreate) {
    headers['If-None-Match'] = '*';
  } else {
    headers['If-Match'] = etag.trim();
  }

  let response;
  try {
    response = await fetchImpl(`${baseUrl.replace(/\/+$/, '')}/api/v1/me/profile`, {
      method: 'PUT',
      headers,
      body: JSON.stringify({
        sections: Array.isArray(payload?.sections) ? payload.sections : [],
        confirmedIds: Array.isArray(payload?.confirmedIds) ? payload.confirmedIds : [],
      }),
    });
  } catch {
    throw new ProfileApiError({
      status: 0,
      code: 'NETWORK_ERROR',
      messageKey: 'profile.network.error',
      retryable: true,
    });
  }

  if (!response.ok) {
    throw await parseProblemResponse(response);
  }

  let data;
  try {
    data = await response.json();
  } catch {
    throw new ProfileApiError({
      status: 502,
      code: 'INVALID_RESPONSE',
      messageKey: 'profile.response.invalid',
      retryable: true,
    });
  }

  const validId = typeof data?.profileVersionId === 'string' && data.profileVersionId.trim().length > 0;
  const validRev = Number.isInteger(data?.revision) && data.revision >= 1;
  if (response.status !== 200 || !validId || !validRev) {
    throw new ProfileApiError({
      status: response.status,
      code: 'INVALID_RESPONSE',
      messageKey: 'profile.response.invalid',
      retryable: true,
    });
  }

  return {
    ...data,
    etag: response.headers.get('ETag') || `"v${data.revision}"`,
    idempotencyKey: trimmedKey,
  };
}
