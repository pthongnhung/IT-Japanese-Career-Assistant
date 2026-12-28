import { API_BASE_URL } from './systemApi.js';

/**
 * API Client chuẩn hợp đồng T007:
 * - API-025: POST /api/v1/job-descriptions -> 202 Accepted { jdVersionId, jobId }
 * - API-015: GET /api/v1/jobs/{id} -> 200 OK { jobId, state, result?, errorCode?, retryAfter? }
 *
 * Bảo mật & hợp đồng:
 * - Không gửi ownerId / userId từ client (BR-004).
 * - Không coi 202 là đã trích xuất xong; bắt buộc thăm dò GET /api/v1/jobs/{id}.
 * - Luôn gửi Idempotency-Key 16–128 ký tự và giữ nguyên khóa khi thử lại cùng nội dung.
 */

const ACTIVE_JOB_STATES = new Set([
  'QUEUED',
  'RUNNING',
  'VALIDATING',
  'RETRY_WAIT',
  'RECONCILING',
]);

export class JobDescriptionApiError extends Error {
  constructor({ status, code, messageKey, fields = [], traceId = null, retryable = false }) {
    super(code || `HTTP_${status || 'NETWORK'}`);
    this.name = 'JobDescriptionApiError';
    this.status = status;
    this.code = code || 'UNKNOWN_ERROR';
    this.messageKey = messageKey || 'jd.request.failed';
    this.fields = Array.isArray(fields) ? fields : [];
    this.traceId = traceId;
    this.retryable = Boolean(retryable);
  }

  get isValidationError() {
    return this.status === 422 || this.code === 'VALIDATION_FAILED';
  }

  get isTargetIncomplete() {
    return this.code === 'CAREER_TARGET_INCOMPLETE';
  }

  get isContentPermissionRequired() {
    return this.code === 'CONTENT_PERMISSION_REQUIRED';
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

export function generateJdIdempotencyKey() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return `ijca-jd-${crypto.randomUUID()}`;
  }
  const randomPart = `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 12)}`;
  return `ijca-jd-${randomPart}`.padEnd(28, '0');
}

export function buildJdRequestSignature({ text, sourceUrl, taskLang, feedbackLang }) {
  return JSON.stringify({
    text: text ?? '',
    sourceUrl: sourceUrl?.trim() || '',
    taskLang: taskLang || 'ja',
    feedbackLang: feedbackLang || 'vi',
  });
}

async function parseProblemResponse(response) {
  try {
    const body = await response.json();
    if (body && typeof body === 'object') {
      return new JobDescriptionApiError({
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
  return new JobDescriptionApiError({
    status: response.status,
    code: `HTTP_${response.status}`,
    messageKey: 'jd.request.failed',
    retryable: response.status >= 500,
  });
}

export async function submitJobDescription({
  text,
  sourceUrl = '',
  taskLang = 'ja',
  feedbackLang = 'vi',
  idempotencyKey = generateJdIdempotencyKey(),
  accessToken,
  baseUrl = API_BASE_URL,
  fetchImpl = globalThis.fetch,
} = {}) {
  if (!accessToken) {
    throw new JobDescriptionApiError({
      status: 401,
      code: 'UNAUTHORIZED',
      messageKey: 'auth.required',
      retryable: false,
    });
  }

  const trimmedKey = typeof idempotencyKey === 'string' ? idempotencyKey.trim() : '';
  if (trimmedKey.length < 16 || trimmedKey.length > 128) {
    throw new JobDescriptionApiError({
      status: 400,
      code: 'INVALID_IDEMPOTENCY_KEY',
      messageKey: 'idempotency.key.invalid_length',
      fields: ['Idempotency-Key'],
      retryable: false,
    });
  }

  const trimmedUrl = typeof sourceUrl === 'string' ? sourceUrl.trim() : '';
  const body = {
    text,
    taskLang,
    feedbackLang,
  };
  if (trimmedUrl.length > 0) {
    body.sourceUrl = trimmedUrl;
  }

  let response;
  try {
    response = await fetchImpl(`${baseUrl.replace(/\/+$/, '')}/api/v1/job-descriptions`, {
      method: 'POST',
      headers: {
        Accept: 'application/json',
        'Content-Type': 'application/json',
        Authorization: `Bearer ${accessToken}`,
        'Idempotency-Key': trimmedKey,
      },
      body: JSON.stringify(body),
    });
  } catch {
    throw new JobDescriptionApiError({
      status: 0,
      code: 'NETWORK_ERROR',
      messageKey: 'jd.network.error',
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
    throw new JobDescriptionApiError({
      status: 502,
      code: 'INVALID_RESPONSE',
      messageKey: 'jd.response.invalid',
      retryable: true,
    });
  }

  const validJdId = typeof data?.jdVersionId === 'string' && data.jdVersionId.trim().length > 0;
  const validJobId = typeof data?.jobId === 'string' && data.jobId.trim().length > 0;
  if (response.status !== 202 || !validJdId || !validJobId) {
    throw new JobDescriptionApiError({
      status: response.status,
      code: 'INVALID_RESPONSE',
      messageKey: 'jd.response.invalid',
      retryable: true,
    });
  }

  return {
    jdVersionId: data.jdVersionId,
    jobId: data.jobId,
    idempotencyKey: trimmedKey,
  };
}

export async function fetchJobStatus({
  jobId,
  accessToken,
  baseUrl = API_BASE_URL,
  fetchImpl = globalThis.fetch,
} = {}) {
  if (!accessToken) {
    throw new JobDescriptionApiError({
      status: 401,
      code: 'UNAUTHORIZED',
      messageKey: 'auth.required',
      retryable: false,
    });
  }

  let response;
  try {
    response = await fetchImpl(
      `${baseUrl.replace(/\/+$/, '')}/api/v1/jobs/${encodeURIComponent(jobId)}`,
      {
        method: 'GET',
        headers: {
          Accept: 'application/json',
          Authorization: `Bearer ${accessToken}`,
        },
      }
    );
  } catch {
    throw new JobDescriptionApiError({
      status: 0,
      code: 'NETWORK_ERROR',
      messageKey: 'jd.network.error',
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
    throw new JobDescriptionApiError({
      status: 502,
      code: 'INVALID_RESPONSE',
      messageKey: 'jd.response.invalid',
      retryable: true,
    });
  }

  if (!data || typeof data.state !== 'string') {
    throw new JobDescriptionApiError({
      status: 502,
      code: 'INVALID_RESPONSE',
      messageKey: 'jd.response.invalid',
      retryable: true,
    });
  }

  return data;
}

export async function pollJobUntilDone({
  jobId,
  accessToken,
  baseUrl = API_BASE_URL,
  fetchImpl = globalThis.fetch,
  onStateChange,
  pollIntervalMs = 350,
  maxAttempts = 25,
  signal,
} = {}) {
  for (let attempt = 1; attempt <= maxAttempts; attempt += 1) {
    if (signal?.aborted) {
      throw new JobDescriptionApiError({
        status: 0,
        code: 'POLL_ABORTED',
        messageKey: 'jd.poll.aborted',
        retryable: true,
      });
    }

    const job = await fetchJobStatus({ jobId, accessToken, baseUrl, fetchImpl });
    if (typeof onStateChange === 'function') {
      onStateChange(job);
    }

    if (job.state === 'SUCCEEDED') {
      return job;
    }

    if (job.state === 'FAILED' || job.state === 'CANCELLED') {
      throw new JobDescriptionApiError({
        status: 500,
        code: job.errorCode || `JOB_${job.state}`,
        messageKey: 'jd.job.failed',
        retryable: true,
      });
    }

    if (!ACTIVE_JOB_STATES.has(job.state)) {
      throw new JobDescriptionApiError({
        status: 502,
        code: 'INVALID_JOB_STATE',
        messageKey: 'jd.response.invalid',
        retryable: true,
      });
    }

    if (attempt < maxAttempts) {
      const waitMs =
        Number.isFinite(job.retryAfter) && job.retryAfter > 0
          ? Math.min(job.retryAfter * 1000, pollIntervalMs)
          : pollIntervalMs;
      await new Promise((resolve) => setTimeout(resolve, waitMs));
    }
  }

  throw new JobDescriptionApiError({
    status: 504,
    code: 'JOB_POLL_TIMEOUT',
    messageKey: 'jd.job.timeout',
    retryable: true,
  });
}
