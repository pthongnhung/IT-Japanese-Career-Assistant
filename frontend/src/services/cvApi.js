import { API_BASE_URL } from './systemApi.js';

/**
 * API Client chuẩn hợp đồng T010:
 * - API-019: POST /api/v1/cvs -> 201 Created { cvId, versionId, ... }
 * - AUX-009: GET /api/v1/cvs?cursor=&query= -> 200 OK { items, nextCursor }
 * - AUX-026: GET /api/v1/catalog?kind=CV_TEMPLATE&locale=vi|ja -> 200 OK { kind, locale, items }
 *
 * Nguyên tắc hợp đồng & bảo mật:
 * - Không bao giờ gửi ownerId / userId từ client (additionalProperties: false, BR-004).
 * - Luôn gửi Idempotency-Key (16–128 ký tự) và giữ nguyên khóa khi thử lại cùng payload.
 * - Khi mẫu DEPRECATED trả 409 TEMPLATE_DEPRECATED, phân tách replacementTemplateId / replacementTemplateCode
 *   để giao diện đề xuất cho người dùng tự quyết định (tuyệt đối không tự đổi mẫu ngầm).
 */

export class CvApiError extends Error {
  constructor({ status, code, messageKey, fields = [], traceId = null, retryable = false }) {
    super(code || `HTTP_${status || 'NETWORK'}`);
    this.name = 'CvApiError';
    this.status = status;
    this.code = code || 'UNKNOWN_ERROR';
    this.messageKey = messageKey || 'cv.request.failed';
    this.fields = Array.isArray(fields) ? fields : [];
    this.traceId = traceId;
    this.retryable = Boolean(retryable);
  }

  get isValidationError() {
    return this.status === 422 || this.code === 'VALIDATION_FAILED';
  }

  get isLanguageUnsupported() {
    return this.status === 422 && this.code === 'TEMPLATE_LANGUAGE_UNSUPPORTED';
  }

  get isNoConfirmedFacts() {
    return this.status === 422 && this.code === 'PROFILE_NO_CONFIRMED_FACTS';
  }

  get isTemplateDeprecated() {
    return this.status === 409 && this.code === 'TEMPLATE_DEPRECATED';
  }

  get replacementTemplateId() {
    const entry = this.fields.find((f) => typeof f === 'string' && f.startsWith('replacementTemplateId:'));
    return entry ? entry.slice('replacementTemplateId:'.length) : null;
  }

  get replacementTemplateCode() {
    const entry = this.fields.find((f) => typeof f === 'string' && f.startsWith('replacementTemplateCode:'));
    return entry ? entry.slice('replacementTemplateCode:'.length) : null;
  }

  get isIdempotencyConflict() {
    return this.status === 409 && this.code === 'IDEMPOTENCY_CONFLICT';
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

export function generateCvIdempotencyKey() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return `ijca-cv-${crypto.randomUUID()}`;
  }
  const randomPart = `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 12)}`;
  return `ijca-cv-${randomPart}`.padEnd(28, '0');
}

export function buildCreateCvSignature({
  name,
  profileVersionId,
  templateId,
  taskLang,
  jdVersionId = null,
  parentId = null,
}) {
  return JSON.stringify({
    name: typeof name === 'string' ? name.trim() : '',
    profileVersionId: profileVersionId || '',
    templateId: templateId || '',
    taskLang: taskLang || 'vi',
    jdVersionId: jdVersionId || null,
    parentId: parentId || null,
  });
}

async function parseErrorResponse(response) {
  let payload = null;
  try {
    payload = await response.json();
  } catch {
    payload = null;
  }
  throw new CvApiError({
    status: response.status,
    code: payload?.code || `HTTP_${response.status}`,
    messageKey: payload?.messageKey || 'cv.request.failed',
    fields: Array.isArray(payload?.fields) ? payload.fields : [],
    traceId: payload?.traceId || null,
    retryable: Boolean(payload?.retryable),
  });
}

export async function createCv(
  { name, profileVersionId, templateId, taskLang, jdVersionId = null, parentId = null },
  { idempotencyKey, apiBaseUrl = API_BASE_URL, fetchImpl = fetch } = {}
) {
  const key = idempotencyKey || generateCvIdempotencyKey();
  // Xây dựng payload khớp tuyệt đối schema API-019 (additionalProperties: false)
  const strictBody = {
    name: typeof name === 'string' ? name.trim() : '',
    profileVersionId,
    templateId,
    taskLang,
  };
  if (jdVersionId) {
    strictBody.jdVersionId = jdVersionId;
  }
  if (parentId) {
    strictBody.parentId = parentId;
  }

  let response;
  try {
    response = await fetchImpl(`${apiBaseUrl}/api/v1/cvs`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json, application/problem+json',
        'Idempotency-Key': key,
      },
      body: JSON.stringify(strictBody),
    });
  } catch {
    throw new CvApiError({
      status: 0,
      code: 'NETWORK_ERROR',
      messageKey: 'network.unavailable',
      retryable: true,
    });
  }

  if (!response.ok) {
    await parseErrorResponse(response);
  }

  return response.json();
}

export async function listCvs({
  cursor = null,
  query = null,
  apiBaseUrl = API_BASE_URL,
  fetchImpl = fetch,
} = {}) {
  const params = new URLSearchParams();
  if (cursor) {
    params.set('cursor', cursor);
  }
  if (query && query.trim()) {
    params.set('query', query.trim());
  }
  const qs = params.toString();
  const url = `${apiBaseUrl}/api/v1/cvs${qs ? `?${qs}` : ''}`;

  let response;
  try {
    response = await fetchImpl(url, {
      method: 'GET',
      headers: {
        Accept: 'application/json, application/problem+json',
      },
    });
  } catch {
    throw new CvApiError({
      status: 0,
      code: 'NETWORK_ERROR',
      messageKey: 'network.unavailable',
      retryable: true,
    });
  }

  if (!response.ok) {
    await parseErrorResponse(response);
  }

  return response.json();
}

export async function fetchCatalogTemplates({
  kind = 'CV_TEMPLATE',
  locale = 'vi',
  apiBaseUrl = API_BASE_URL,
  fetchImpl = fetch,
} = {}) {
  const params = new URLSearchParams({
    kind,
    locale,
  });

  let response;
  try {
    response = await fetchImpl(`${apiBaseUrl}/api/v1/catalog?${params.toString()}`, {
      method: 'GET',
      headers: {
        Accept: 'application/json, application/problem+json',
      },
    });
  } catch {
    throw new CvApiError({
      status: 0,
      code: 'NETWORK_ERROR',
      messageKey: 'network.unavailable',
      retryable: true,
    });
  }

  if (!response.ok) {
    await parseErrorResponse(response);
  }

  return response.json();
}
