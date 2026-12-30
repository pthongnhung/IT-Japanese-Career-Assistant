import { apiRequest, performSingleFlightRefresh } from './httpClient.js';

export async function registerAccount({ email, password, locale, termsVersion }, idempotencyKey) {
  const res = await apiRequest('/api/v1/accounts', {
    method: 'POST',
    body: { email, password, locale, termsVersion },
    requireIdempotency: true,
    idempotencyKey,
  });
  return res.data;
}

export async function resendVerification({ email, locale }, idempotencyKey) {
  const res = await apiRequest('/api/v1/verifications/resend', {
    method: 'POST',
    body: { email, locale },
    requireIdempotency: true,
    idempotencyKey,
  });
  return res.data;
}

export async function verifyEmail({ token }, idempotencyKey) {
  const res = await apiRequest('/api/v1/verifications', {
    method: 'POST',
    body: { token },
    requireIdempotency: true,
    idempotencyKey,
  });
  return res.data;
}

export async function loginSession({ email, password, otp }, idempotencyKey) {
  const payload = { email, password };
  if (otp && otp.trim()) {
    payload.otp = otp.trim();
  }
  const res = await apiRequest('/api/v1/sessions', {
    method: 'POST',
    body: payload,
    credentials: 'include',
    requireIdempotency: true,
    idempotencyKey,
  });
  const csrfToken = res.data.csrfToken || res.headers.get('X-CSRF-Token') || null;
  return {
    accessToken: res.data.accessToken,
    expiresIn: res.data.expiresIn,
    sessionId: res.data.sessionId,
    csrfToken,
    role: res.data.role || 'CANDIDATE',
  };
}

export async function refreshSession() {
  return performSingleFlightRefresh();
}

export async function listActiveSessions() {
  const res = await apiRequest('/api/v1/sessions', {
    method: 'GET',
    auth: true,
    credentials: 'include',
  });
  return res.data;
}

export async function revokeSessionById(sessionIdOrAll, idempotencyKey) {
  await apiRequest(`/api/v1/sessions/${encodeURIComponent(sessionIdOrAll)}`, {
    method: 'DELETE',
    auth: true,
    credentials: 'include',
    requireIdempotency: true,
    idempotencyKey,
  });
}

export async function requestPasswordReset({ email, locale }, idempotencyKey) {
  const res = await apiRequest('/api/v1/password-resets', {
    method: 'POST',
    body: { email, locale },
    requireIdempotency: true,
    idempotencyKey,
  });
  return res.data;
}

export async function confirmPasswordReset({ token, password }, idempotencyKey) {
  await apiRequest('/api/v1/password-resets/confirm', {
    method: 'POST',
    body: { token, password },
    requireIdempotency: true,
    idempotencyKey,
  });
}
