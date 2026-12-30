import { useRef, useState } from 'react';
import Header from '../Header.jsx';
import { CheckCircleIcon, SpinnerIcon, XCircleIcon } from '../Icons.jsx';
import PreferencesDialog from '../PreferencesDialog.jsx';
import { useAuth } from '../../context/AuthContext.jsx';
import { usePreferences } from '../../hooks/usePreferences.js';
import {
  confirmPasswordReset,
  registerAccount,
  requestPasswordReset,
  resendVerification,
  verifyEmail,
} from '../../services/authApi.js';

function mapApiErrorKey(err) {
  const code = err?.code || '';
  if (code === 'NETWORK_ERROR') return 'network';
  if (code === 'INVALID_CREDENTIALS') return 'invalidCredentials';
  if (code === 'EMAIL_NOT_VERIFIED') return 'emailNotVerified';
  if (code === 'MFA_REQUIRED') return 'mfaRequired';
  if (code === 'INVALID_OTP' || code === 'OTP_ALREADY_USED') return 'invalidOtp';
  if (code === 'TOKEN_EXPIRED_OR_USED' || err?.status === 410) return 'tokenGone';
  if (code === 'PASSWORD_SAME_AS_CURRENT') return 'samePassword';
  if (code === 'RATE_LIMITED' || err?.status === 429) return 'rateLimited';
  return 'generic';
}

export default function AuthPage({ initialMode = 'login', onNavigate }) {
  const { activeUiLang, t, isLoadingLanguage, quickSwitchUiLang } = usePreferences();
  const { isAuthenticated, session, login, logoutCurrent } = useAuth();
  const [isSettingsOpen, setIsSettingsOpen] = useState(false);
  const settingsButtonRef = useRef(null);

  const [mode, setMode] = useState(initialMode);
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [otp, setOtp] = useState('');
  const [showOtp, setShowOtp] = useState(false);
  const [termsAccepted, setTermsAccepted] = useState(false);
  const [token, setToken] = useState('');
  const [busy, setBusy] = useState(false);
  const [banner, setBanner] = useState(null);

  const authT = t.s01.auth;

  const switchMode = (nextMode, path) => {
    setMode(nextMode);
    setBanner(null);
    if (onNavigate && path) {
      onNavigate(path);
    }
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setBanner(null);

    if (mode === 'register') {
      if (!email.includes('@')) {
        setBanner({ type: 'error', key: 'emailInvalid' });
        return;
      }
      if (password.length < 12 || password.length > 128) {
        setBanner({ type: 'error', key: 'passwordLength' });
        return;
      }
      if (!termsAccepted) {
        setBanner({ type: 'error', key: 'termsRequired' });
        return;
      }
      setBusy(true);
      try {
        await registerAccount({
          email: email.trim(),
          password,
          locale: activeUiLang,
          termsVersion: '2026-01',
        });
        setBanner({ type: 'success', key: 'registerAccepted' });
      } catch (err) {
        setBanner({ type: 'error', key: mapApiErrorKey(err) });
      } finally {
        setBusy(false);
      }
      return;
    }

    if (mode === 'verify') {
      if (!token.trim()) {
        setBanner({ type: 'error', key: 'tokenRequired' });
        return;
      }
      setBusy(true);
      try {
        await verifyEmail({ token: token.trim() });
        setBanner({ type: 'success', key: 'verifySuccess' });
        setToken('');
      } catch (err) {
        setBanner({ type: 'error', key: mapApiErrorKey(err) });
      } finally {
        setBusy(false);
      }
      return;
    }

    if (mode === 'forgot') {
      if (!email.includes('@')) {
        setBanner({ type: 'error', key: 'emailInvalid' });
        return;
      }
      setBusy(true);
      try {
        await requestPasswordReset({ email: email.trim(), locale: activeUiLang });
        setBanner({ type: 'success', key: 'forgotAccepted' });
      } catch (err) {
        setBanner({ type: 'error', key: mapApiErrorKey(err) });
      } finally {
        setBusy(false);
      }
      return;
    }

    if (mode === 'reset') {
      if (!token.trim()) {
        setBanner({ type: 'error', key: 'tokenRequired' });
        return;
      }
      if (password.length < 12 || password.length > 128) {
        setBanner({ type: 'error', key: 'passwordLength' });
        return;
      }
      setBusy(true);
      try {
        await confirmPasswordReset({ token: token.trim(), password });
        setBanner({ type: 'success', key: 'resetSuccess' });
        setToken('');
        setPassword('');
      } catch (err) {
        setBanner({ type: 'error', key: mapApiErrorKey(err) });
      } finally {
        setBusy(false);
      }
      return;
    }

    // Default: login
    if (!email.includes('@')) {
      setBanner({ type: 'error', key: 'emailInvalid' });
      return;
    }
    if (password.length < 12 || password.length > 128) {
      setBanner({ type: 'error', key: 'passwordLength' });
      return;
    }
    setBusy(true);
    try {
      await login({ email: email.trim(), password, otp: showOtp ? otp : undefined });
      setBanner({ type: 'success', key: 'loginSuccess' });
      setPassword('');
      setOtp('');
    } catch (err) {
      if (err?.code === 'MFA_REQUIRED') {
        setShowOtp(true);
      }
      setBanner({ type: 'error', key: mapApiErrorKey(err) });
    } finally {
      setBusy(false);
    }
  };

  const handleResend = async () => {
    setBanner(null);
    if (!email.includes('@')) {
      setBanner({ type: 'error', key: 'emailInvalid' });
      return;
    }
    setBusy(true);
    try {
      await resendVerification({ email: email.trim(), locale: activeUiLang });
      setBanner({ type: 'success', key: 'resendAccepted' });
    } catch (err) {
      setBanner({ type: 'error', key: mapApiErrorKey(err) });
    } finally {
      setBusy(false);
    }
  };

  const handleLogout = async () => {
    setBusy(true);
    try {
      await logoutCurrent();
      setBanner({ type: 'success', key: 'logoutSuccess' });
    } finally {
      setBusy(false);
    }
  };

  const headingMap = {
    login: authT.loginHeading,
    register: authT.registerHeading,
    verify: authT.verifyHeading,
    forgot: authT.forgotHeading,
    reset: authT.resetHeading,
  };

  const bannerMessage = banner
    ? banner.type === 'error'
      ? authT.errors[banner.key]
      : authT.messages[banner.key]
    : null;

  return (
    <div className="min-h-screen bg-[#F2F3EF] text-[#203432]">
      <Header
        lang={activeUiLang}
        onChangeLang={quickSwitchUiLang}
        onOpenSettings={() => setIsSettingsOpen(true)}
        settingsButtonRef={settingsButtonRef}
        isLoadingLanguage={isLoadingLanguage}
        t={t}
      />

      <main className="mx-auto flex max-w-[1120px] flex-col items-center px-4 py-8 sm:px-6 sm:py-12">
        <section className="w-full max-w-[460px] rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-5 sm:p-7">
          {(mode === 'login' || mode === 'register') && (
            <div
              role="tablist"
              className="mb-6 grid grid-cols-2 rounded-lg border border-[#DCE3DF] bg-[#F2F3EF] p-1"
            >
              <button
                type="button"
                role="tab"
                aria-selected={mode === 'login'}
                onClick={() => switchMode('login', '/login')}
                className={`min-h-[40px] cursor-pointer rounded-md text-sm font-medium transition-colors ${
                  mode === 'login'
                    ? 'bg-[#FAFBF8] text-[#203432] shadow-xs'
                    : 'text-[#526763] hover:text-[#203432]'
                }`}
              >
                {authT.tabLogin}
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={mode === 'register'}
                onClick={() => switchMode('register', '/register')}
                className={`min-h-[40px] cursor-pointer rounded-md text-sm font-medium transition-colors ${
                  mode === 'register'
                    ? 'bg-[#FAFBF8] text-[#203432] shadow-xs'
                    : 'text-[#526763] hover:text-[#203432]'
                }`}
              >
                {authT.tabRegister}
              </button>
            </div>
          )}

          <h1 className="text-xl font-semibold tracking-tight text-[#203432] sm:text-2xl">
            {headingMap[mode]}
          </h1>

          {bannerMessage && (
            <div
              role={banner.type === 'error' ? 'alert' : 'status'}
              data-testid="auth-banner"
              className={`mt-4 flex items-start gap-2.5 rounded-lg border px-3.5 py-2.5 text-sm ${
                banner.type === 'error'
                  ? 'border-[#E8CACA] bg-[#FBF3F3] text-[#B34F4F]'
                  : 'border-[#C8DDD4] bg-[#E8EFEB] text-[#203432]'
              }`}
            >
              {banner.type === 'error' ? (
                <XCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#B34F4F]" />
              ) : (
                <CheckCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#287052]" />
              )}
              <span className="min-w-0 break-words [overflow-wrap:anywhere]">{bannerMessage}</span>
            </div>
          )}

          {isAuthenticated && session ? (
            <div data-testid="auth-signed-in-panel" className="mt-5 space-y-4">
              <div className="rounded-lg border border-[#DCE3DF] bg-[#E8EFEB]/70 p-4 text-sm">
                <p className="font-semibold text-[#203432]">{authT.signedInTitle}</p>
                <p className="mt-1 text-xs text-[#526763]">
                  {authT.signedInRole}: <span className="font-mono text-[#203432]">{session.role}</span>
                </p>
                <p className="mt-0.5 break-words [overflow-wrap:anywhere] text-xs text-[#526763]">
                  {authT.signedInSessionId}:{' '}
                  <span data-testid="active-session-id" className="font-mono text-[#203432]">
                    {session.sessionId}
                  </span>
                </p>
              </div>
              <div className="flex flex-col gap-2.5">
                <button
                  type="button"
                  onClick={() => onNavigate && onNavigate('/settings/sessions')}
                  className="inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center rounded-[10px] bg-[#285C57] px-4 text-sm font-medium text-white hover:bg-[#204A46]"
                >
                  {authT.goSessions}
                </button>
                <button
                  type="button"
                  onClick={() => onNavigate && onNavigate('/settings/privacy')}
                  className="inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center rounded-[10px] border border-[#DCE3DF] bg-[#FAFBF8] px-4 text-sm font-medium text-[#203432] hover:bg-[#E8EFEB]"
                >
                  {authT.goPrivacy}
                </button>
                <button
                  type="button"
                  disabled={busy}
                  onClick={handleLogout}
                  className="inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center rounded-[10px] border border-[#E8CACA] bg-[#FBF3F3] px-4 text-sm font-medium text-[#B34F4F] hover:bg-[#F5E4E4]"
                >
                  {authT.logoutButton}
                </button>
              </div>
            </div>
          ) : (
            <form onSubmit={handleSubmit} className="mt-5 space-y-4" noValidate>
              {(mode === 'login' || mode === 'register' || mode === 'forgot' || mode === 'verify') && (
                <div>
                  <label htmlFor="auth-email" className="block text-sm font-medium text-[#203432]">
                    {authT.emailLabel}
                  </label>
                  <input
                    id="auth-email"
                    name="email"
                    type="email"
                    autoComplete="email"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder={authT.emailPlaceholder}
                    className="mt-1.5 w-full rounded-lg border border-[#DCE3DF] bg-white px-3.5 py-2.5 text-sm text-[#203432] placeholder:text-[#869693] focus:border-[#285C57] focus:outline-none"
                  />
                </div>
              )}

              {(mode === 'verify' || mode === 'reset') && (
                <div>
                  <label htmlFor="auth-token" className="block text-sm font-medium text-[#203432]">
                    {authT.tokenLabel}
                  </label>
                  <input
                    id="auth-token"
                    name="token"
                    type="text"
                    value={token}
                    onChange={(e) => setToken(e.target.value)}
                    placeholder={authT.tokenPlaceholder}
                    className="mt-1.5 w-full rounded-lg border border-[#DCE3DF] bg-white px-3.5 py-2.5 font-mono text-sm text-[#203432] placeholder:text-[#869693] focus:border-[#285C57] focus:outline-none"
                  />
                </div>
              )}

              {(mode === 'login' || mode === 'register' || mode === 'reset') && (
                <div>
                  <div className="flex flex-wrap items-baseline justify-between gap-2">
                    <label htmlFor="auth-password" className="text-sm font-medium text-[#203432]">
                      {mode === 'reset' ? authT.newPasswordLabel : authT.passwordLabel}
                    </label>
                    <span className="text-xs text-[#526763]">{authT.passwordHint}</span>
                  </div>
                  <input
                    id="auth-password"
                    name="password"
                    type="password"
                    autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    className="mt-1.5 w-full rounded-lg border border-[#DCE3DF] bg-white px-3.5 py-2.5 text-sm text-[#203432] focus:border-[#285C57] focus:outline-none"
                  />
                </div>
              )}

              {mode === 'login' && (
                <div>
                  <button
                    type="button"
                    onClick={() => setShowOtp((prev) => !prev)}
                    className="inline-flex min-h-[36px] cursor-pointer items-center gap-1.5 text-xs font-medium text-[#526763] hover:text-[#285C57]"
                  >
                    <span>{showOtp ? '▾' : '▸'}</span>
                    <span>{authT.otpToggleLabel}</span>
                  </button>
                  {showOtp && (
                    <input
                      id="auth-otp"
                      name="otp"
                      type="text"
                      inputMode="numeric"
                      maxLength={6}
                      value={otp}
                      onChange={(e) => setOtp(e.target.value.replace(/[^0-9]/g, ''))}
                      placeholder={authT.otpPlaceholder}
                      className="mt-1.5 w-full rounded-lg border border-[#DCE3DF] bg-white px-3.5 py-2.5 font-mono text-sm tracking-widest text-[#203432] focus:border-[#285C57] focus:outline-none"
                    />
                  )}
                </div>
              )}

              {mode === 'register' && (
                <label className="flex cursor-pointer items-start gap-2.5 text-xs leading-relaxed text-[#526763]">
                  <input
                    id="auth-terms"
                    type="checkbox"
                    checked={termsAccepted}
                    onChange={(e) => setTermsAccepted(e.target.checked)}
                    className="mt-0.5 h-4 w-4 shrink-0 accent-[#285C57]"
                  />
                  <span>{authT.termsCheckboxLabel}</span>
                </label>
              )}

              <button
                type="submit"
                disabled={busy}
                className="inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center gap-2 rounded-[10px] bg-[#285C57] px-4 text-sm font-medium text-white transition-colors hover:bg-[#204A46] disabled:cursor-not-allowed disabled:opacity-65"
              >
                {busy && <SpinnerIcon className="h-4 w-4 animate-spin" />}
                <span>
                  {busy
                    ? authT.submitting
                    : mode === 'register'
                      ? authT.submitRegister
                      : mode === 'verify'
                        ? authT.submitVerify
                        : mode === 'forgot'
                          ? authT.submitForgot
                          : mode === 'reset'
                            ? authT.submitReset
                            : authT.submitLogin}
                </span>
              </button>

              {mode === 'verify' && (
                <button
                  type="button"
                  disabled={busy}
                  onClick={handleResend}
                  className="inline-flex min-h-[42px] w-full cursor-pointer items-center justify-center rounded-[10px] border border-[#DCE3DF] bg-[#FAFBF8] px-4 text-sm font-medium text-[#285C57] hover:bg-[#E8EFEB]"
                >
                  {authT.submitResend}
                </button>
              )}
            </form>
          )}

          <div className="mt-5 flex flex-wrap items-center justify-between gap-2 border-t border-[#DCE3DF] pt-4 text-xs">
            {mode !== 'forgot' && (
              <button
                type="button"
                onClick={() => switchMode('forgot', '/forgot-password')}
                className="cursor-pointer font-medium text-[#285C57] hover:underline"
              >
                {authT.linkForgot}
              </button>
            )}
            {mode !== 'verify' && (
              <button
                type="button"
                onClick={() => switchMode('verify', '/verify-email')}
                className="cursor-pointer font-medium text-[#285C57] hover:underline"
              >
                {authT.linkVerify}
              </button>
            )}
            {(mode === 'forgot' || mode === 'verify' || mode === 'reset') && (
              <button
                type="button"
                onClick={() => switchMode('login', '/login')}
                className="cursor-pointer font-medium text-[#526763] hover:text-[#203432] hover:underline"
              >
                {authT.linkBackLogin}
              </button>
            )}
            {mode === 'forgot' && (
              <button
                type="button"
                onClick={() => switchMode('reset', '/reset-password')}
                className="cursor-pointer font-medium text-[#285C57] hover:underline"
              >
                {authT.resetHeading}
              </button>
            )}
          </div>

          <p className="mt-4 text-xs leading-relaxed text-[#526763]">{authT.securityNote}</p>
        </section>
      </main>

      <PreferencesDialog
        isOpen={isSettingsOpen}
        onClose={() => setIsSettingsOpen(false)}
        triggerRef={settingsButtonRef}
      />
    </div>
  );
}
