const rawBaseUrl = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';
export const API_BASE_URL = rawBaseUrl.replace(/\/+$/, '');

async function fetchJsonWithTiming(path) {
  const url = `${API_BASE_URL}${path}`;
  const start = performance.now();

  try {
    const response = await fetch(url, {
      method: 'GET',
      headers: {
        Accept: 'application/json',
      },
    });
    const elapsedMs = Math.round(performance.now() - start);
    const data = await response.json().catch(() => null);

    return {
      ok: response.ok,
      httpStatus: response.status,
      elapsedMs,
      url,
      data,
      errorCode: response.ok ? null : 'HTTP_ERROR',
    };
  } catch {
    const elapsedMs = Math.round(performance.now() - start);
    return {
      ok: false,
      httpStatus: null,
      elapsedMs,
      url,
      data: null,
      errorCode: 'NETWORK_ERROR',
    };
  }
}

export async function checkSystemConnectivity() {
  const [systemCheck, actuatorHealth] = await Promise.all([
    fetchJsonWithTiming('/internal/system-check'),
    fetchJsonWithTiming('/actuator/health'),
  ]);

  return {
    checkedAt: new Date().toISOString(),
    systemCheck,
    actuatorHealth,
  };
}
