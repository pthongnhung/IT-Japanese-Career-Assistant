import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { loginSession, refreshSession, revokeSessionById } from '../services/authApi.js';
import { configureAuthClient } from '../services/httpClient.js';

const AuthContext = createContext(null);

/**
 * Ngữ cảnh xác thực lưu AccessJWT & CSRF token CHỈ trong bộ nhớ RAM (React state + ref).
 * Tuyệt đối KHÔNG lưu accessToken, refreshToken hay mật khẩu vào localStorage/sessionStorage.
 */
export function AuthProvider({ children }) {
  const [session, setSessionState] = useState(null);
  const sessionRef = useRef(null);

  const setSession = useCallback((next) => {
    sessionRef.current = next;
    setSessionState(next);
  }, []);

  const clearSession = useCallback(() => {
    sessionRef.current = null;
    setSessionState(null);
  }, []);

  useEffect(() => {
    configureAuthClient({
      getAccessToken: () => sessionRef.current?.accessToken || null,
      getCsrfToken: () => sessionRef.current?.csrfToken || null,
      setSession,
      clearSession,
    });
  }, [setSession, clearSession]);

  const login = useCallback(
    async ({ email, password, otp }) => {
      const issued = await loginSession({ email, password, otp });
      setSession(issued);
      return issued;
    },
    [setSession]
  );

  const refreshNow = useCallback(async () => {
    const refreshed = await refreshSession();
    return refreshed;
  }, []);

  const logoutCurrent = useCallback(async () => {
    const sid = sessionRef.current?.sessionId;
    try {
      if (sid) {
        await revokeSessionById(sid);
      }
    } finally {
      clearSession();
    }
  }, [clearSession]);

  const logoutAll = useCallback(async () => {
    try {
      await revokeSessionById('all');
    } finally {
      clearSession();
    }
  }, [clearSession]);

  const value = useMemo(
    () => ({
      session,
      isAuthenticated: Boolean(session?.accessToken),
      login,
      refreshNow,
      logoutCurrent,
      logoutAll,
      clearSession,
    }),
    [session, login, refreshNow, logoutCurrent, logoutAll, clearSession]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return ctx;
}
