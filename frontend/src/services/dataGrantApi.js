import { apiRequest } from './httpClient.js';

export async function listDataGrants() {
  const res = await apiRequest('/api/v1/me/grants', {
    method: 'GET',
    auth: true,
    credentials: 'include',
  });
  return res.data;
}

export async function upsertDataGrant(grantId, payload, idempotencyKey) {
  const res = await apiRequest(`/api/v1/me/grants/${encodeURIComponent(grantId)}`, {
    method: 'PUT',
    auth: true,
    credentials: 'include',
    body: payload,
    requireIdempotency: true,
    idempotencyKey,
  });
  return res.data;
}

export async function revokeDataGrant(grantId, idempotencyKey) {
  await apiRequest(`/api/v1/me/grants/${encodeURIComponent(grantId)}`, {
    method: 'DELETE',
    auth: true,
    credentials: 'include',
    requireIdempotency: true,
    idempotencyKey,
  });
}
