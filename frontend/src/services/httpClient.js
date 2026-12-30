export const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081';

/**
 * Lỗi phản hồi chuẩn hóa từ Backend (application/problem+json, SRS Ch. 16).
 */
export class ApiProblemError extends Error {
  constructor({
    status = 0,
    code = 'NETWORK_ERROR',
    messageKey = 'network.error',
    fields = [],
    retryable = true,
    traceId = null,
  }) {
    super(`${code} (${status}): ${messageKey}`);
    this.name = 'ApiProblemError';
    this.status = status;
    this.code = code;
    this.messageKey = messageKey;
    this.fields = Array.isArray(fields) ? fields : [];
    this.retryable = Boolean(retryable);
    this.traceId = traceId;
  }
}

let authHooks = {
  getAccessToken: () => null,
  getCsrfToken: () => null,
  setSession: () => {},
  clearSession: () => {},
};

let refreshInFlight = null;

export function configureAuthClient(hooks) {
  authHooks = { ...authHooks, ...hooks };
}

export function createIdempotencyKey(prefix = 'ijca') {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return `${prefix}-${crypto.randomUUID()}`;
  }
  const rand = `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 14)}`;
  return `${prefix}-${rand}`.padEnd(24, '0');
}

function readCookieValue(name) {
  if (typeof document === 'undefined' || !document.cookie) {
    return null;
  }
  const cookies = document.cookie.split(';');
  for (const part of cookies) {
    const trimmed = part.trim();
    if (trimmed.startsWith(`${name}=`)) {
      return decodeURIComponent(trimmed.slice(name.length + 1));
    }
  }
  return null;
}

async function parseErrorResponse(response) {
  let payload = null;
  try {
    payload = await response.json();
  } catch {
    payload = null;
  }
  return new ApiProblemError({
    status: response.status,
    code: payload?.code || `HTTP_${response.status}`,
    messageKey: payload?.messageKey || 'request.failed',
    fields: payload?.fields || [],
    retryable: payload?.retryable ?? response.status >= 500,
    traceId: payload?.traceId || null,
  });
}

/**
 * Gia hạn AccessJWT với cơ chế single-flight lock: nhiều request 401 đồng thời
 * chỉ phát đúng 1 POST /api/v1/sessions/refresh và cùng chờ kết quả.
 */
export async function performSingleFlightRefresh() {
  if (refreshInFlight) {
    return refreshInFlight;
  }

  refreshInFlight = (async () => {
    const csrfToken = authHooks.getCsrfToken() || readCookieValue('IJCA_CSRF');
    if (!csrfToken) {
      authHooks.clearSession();
      throw new ApiProblemError({
        status: 401,
        code: 'MISSING_CSRF_TOKEN',
        messageKey: 'auth.refresh.csrf_invalid',
        retryable: false,
      });
    }

    let response;
    try {
      response = await fetch(`${API_BASE_URL}/api/v1/sessions/refresh`, {
        method: 'POST',
        credentials: 'include',
        headers: {
          Accept: 'application/json',
          'X-CSRF-Token': csrfToken,
        },
      });
    } catch {
      throw new ApiProblemError({
        status: 0,
        code: 'NETWORK_ERROR',
        messageKey: 'network.error',
        retryable: true,
      });
    }

    if (!response.ok) {
      authHooks.clearSession();
      throw await parseErrorResponse(response);
    }

    const data = await response.json();
    const nextCsrf = data.csrfToken || response.headers.get('X-CSRF-Token') || csrfToken;
    const nextSession = {
      accessToken: data.accessToken,
      expiresIn: data.expiresIn,
      sessionId: data.sessionId,
      csrfToken: nextCsrf,
      role: data.role || 'CANDIDATE',
    };
    authHooks.setSession(nextSession);
    return nextSession;
  })();

  try {
    return await refreshInFlight;
  } finally {
    refreshInFlight = null;
  }
}

export async function apiRequest(
  path,
  {
    method = 'GET',
    body = undefined,
    auth = false,
    credentials = 'same-origin',
    idempotencyKey = null,
    requireIdempotency = false,
    headers: extraHeaders = {},
    retryOnUnauthorized = true,
  } = {}
) {
  const headers = {
    Accept: 'application/json',
    ...extraHeaders,
  };

  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }

  if (requireIdempotency || idempotencyKey) {
    headers['Idempotency-Key'] = idempotencyKey || createIdempotencyKey('req');
  }

  if (auth) {
    const token = authHooks.getAccessToken();
    if (token) {
      headers.Authorization = `Bearer ${token}`;
    }
  }

  let response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      method,
      credentials,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiProblemError({
      status: 0,
      code: 'NETWORK_ERROR',
      messageKey: 'network.error',
      retryable: true,
    });
  }

  if (response.status === 401 && auth && retryOnUnauthorized) {
    try {
      const refreshed = await performSingleFlightRefresh();
      return apiRequest(path, {
        method,
        body,
        auth,
        credentials,
        idempotencyKey: headers['Idempotency-Key'] || null,
        requireIdempotency: false,
        headers: {
          ...extraHeaders,
          Authorization: `Bearer ${refreshed.accessToken}`,
        },
        retryOnUnauthorized: false,
      });
    } catch {
      throw await parseErrorResponse(response);
    }
  }

  if (!response.ok) {
    throw await parseErrorResponse(response);
  }

  if (response.status === 204) {
    return { status: 204, data: null, headers: response.headers };
  }

  const data = await response.json();
  return { status: response.status, data, headers: response.headers };
}
