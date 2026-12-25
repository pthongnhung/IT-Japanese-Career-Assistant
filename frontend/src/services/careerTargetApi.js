import {
  ACTIVE_ROLE_CODE_SET,
  CAREER_LEVEL_CODE_SET,
  JAPANESE_LEVEL_CODE_SET,
  countGoalCodePoints,
  GOAL_MIN_LENGTH,
  GOAL_MAX_LENGTH,
  normalizeGoal,
} from '../constants/careerTarget.js';
import { API_BASE_URL } from './systemApi.js';

/**
 * API Client chuẩn hợp đồng T005A (API-011: PUT /api/v1/me/target).
 *
 * Quy ước bảo mật & hợp đồng:
 * - Chỉ gửi đúng 4 trường: roleCode, level, japaneseLevel, goal (đã trim đầu cuối).
 * - Không gửi ownerId / userId từ client.
 * - Không tự thêm GET /api/v1/me/target ngoài hợp đồng T005.
 * - Tạo lần đầu khi đã biết chắc chưa có bản ghi: chỉ gửi If-None-Match: *.
 * - Cập nhật khi đã biết ETag bản gốc: chỉ gửi If-Match: "vN".
 * - Không gửi đồng thời cả hai; không tự đoán ETag hay tự suy đoán trạng thái tạo/cập nhật.
 * - Idempotency-Key dài 16–128 ký tự; giữ nguyên khóa khi thử lại cùng yêu cầu chưa rõ kết quả,
 *   và tạo khóa mới khi đổi nội dung hoặc phiên bản kỳ vọng.
 */
export class CareerTargetApiError extends Error {
  constructor({ status, code, messageKey, fields = [], traceId = null, retryable = false }) {
    super(code || `HTTP_${status || 'NETWORK'}`);
    this.name = 'CareerTargetApiError';
    this.status = status;
    this.code = code || 'UNKNOWN_ERROR';
    this.messageKey = messageKey || 'career.target.request.failed';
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

export function generateTargetIdempotencyKey() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return `ijca-target-${crypto.randomUUID()}`;
  }
  const randomPart = `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 12)}`;
  return `ijca-target-${randomPart}`.padEnd(28, '0');
}

/**
 * Tạo dấu vân tay nội dung + điều kiện phiên bản để quyết định giữ hay đổi Idempotency-Key.
 */
export function buildTargetRequestSignature({ target, isCreate, etag }) {
  const normalizedGoal = normalizeGoal(target?.goal);
  return JSON.stringify({
    roleCode: target?.roleCode || '',
    level: target?.level || '',
    japaneseLevel: target?.japaneseLevel || '',
    goal: normalizedGoal,
    mode: isCreate ? 'CREATE' : 'UPDATE',
    etag: isCreate ? '*' : etag || '',
  });
}

async function parseProblemResponse(response) {
  try {
    const body = await response.json();
    if (body && typeof body === 'object') {
      return new CareerTargetApiError({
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
  return new CareerTargetApiError({
    status: response.status,
    code: `HTTP_${response.status}`,
    messageKey: 'career.target.request.failed',
    retryable: response.status >= 500,
  });
}

function validatePayloadBeforeSend(target) {
  const invalid = [];
  if (!target?.roleCode || !ACTIVE_ROLE_CODE_SET.has(target.roleCode)) {
    invalid.push('roleCode');
  }
  if (!target?.level || !CAREER_LEVEL_CODE_SET.has(target.level)) {
    invalid.push('level');
  }
  if (!target?.japaneseLevel || !JAPANESE_LEVEL_CODE_SET.has(target.japaneseLevel)) {
    invalid.push('japaneseLevel');
  }
  const goalLen = countGoalCodePoints(target?.goal);
  if (goalLen < GOAL_MIN_LENGTH || goalLen > GOAL_MAX_LENGTH) {
    invalid.push('goal');
  }
  return invalid;
}

export async function saveCareerTarget({
  target,
  isCreate = false,
  etag = null,
  idempotencyKey = generateTargetIdempotencyKey(),
  accessToken,
  baseUrl = API_BASE_URL,
  fetchImpl = globalThis.fetch,
} = {}) {
  if (!accessToken) {
    throw new CareerTargetApiError({
      status: 401,
      code: 'UNAUTHORIZED',
      messageKey: 'auth.required',
      retryable: false,
    });
  }

  const invalidFields = validatePayloadBeforeSend(target);
  if (invalidFields.length > 0) {
    throw new CareerTargetApiError({
      status: 422,
      code: 'VALIDATION_FAILED',
      messageKey: 'career.target.validation.failed',
      fields: invalidFields,
      retryable: false,
    });
  }

  const trimmedKey = typeof idempotencyKey === 'string' ? idempotencyKey.trim() : '';
  if (trimmedKey.length < 16 || trimmedKey.length > 128) {
    throw new CareerTargetApiError({
      status: 400,
      code: 'INVALID_IDEMPOTENCY_KEY',
      messageKey: 'idempotency.key.invalid_length',
      fields: ['Idempotency-Key'],
      retryable: false,
    });
  }

  // Theo API-011: không gửi đồng thời cả hai header, không tự đoán ETag hay trạng thái bản ghi
  const hasEtag = typeof etag === 'string' && etag.trim().length > 0;
  if (isCreate && hasEtag) {
    throw new CareerTargetApiError({
      status: 400,
      code: 'INVALID_PRECONDITION_HEADERS',
      messageKey: 'precondition.mutually_exclusive',
      fields: ['If-Match', 'If-None-Match'],
      retryable: false,
    });
  }
  if (!isCreate && !hasEtag) {
    throw new CareerTargetApiError({
      status: 412,
      code: 'PRECONDITION_REQUIRED',
      messageKey: 'career.target.precondition.required',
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

  // Chỉ gửi chính xác 4 trường OpenAPI — tuyệt đối không gửi ownerId
  const payload = {
    roleCode: target.roleCode,
    level: target.level,
    japaneseLevel: target.japaneseLevel,
    goal: normalizeGoal(target.goal),
  };

  let response;
  try {
    response = await fetchImpl(`${baseUrl.replace(/\/+$/, '')}/api/v1/me/target`, {
      method: 'PUT',
      headers,
      body: JSON.stringify(payload),
    });
  } catch {
    throw new CareerTargetApiError({
      status: 0,
      code: 'NETWORK_ERROR',
      messageKey: 'career.target.network.error',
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
    throw new CareerTargetApiError({
      status: 502,
      code: 'INVALID_RESPONSE',
      messageKey: 'career.target.response.invalid',
      retryable: true,
    });
  }

  // Chỉ xác nhận đã lưu khi nhận đúng 200 kèm targetId và revision nguyên >= 1 hợp lệ
  const isValidTargetId = typeof data?.targetId === 'string' && data.targetId.trim().length > 0;
  const isValidRevision = Number.isInteger(data?.revision) && data.revision >= 1;
  if (response.status !== 200 || !isValidTargetId || !isValidRevision) {
    throw new CareerTargetApiError({
      status: response.status,
      code: 'INVALID_RESPONSE',
      messageKey: 'career.target.response.invalid',
      retryable: true,
    });
  }

  const nextEtag = response.headers.get('ETag') || `"v${data.revision}"`;
  return {
    targetId: data.targetId,
    revision: data.revision,
    etag: nextEtag,
    idempotencyKey: trimmedKey,
  };
}
