import { useCallback, useEffect, useRef, useState } from 'react';
import Header from '../Header.jsx';
import { CheckCircleIcon, RefreshIcon, SpinnerIcon, XCircleIcon } from '../Icons.jsx';
import PreferencesDialog from '../PreferencesDialog.jsx';
import { useAuth } from '../../context/AuthContext.jsx';
import { usePreferences } from '../../hooks/usePreferences.js';
import { formatCheckedTimestamp } from '../../i18n/translations.js';
import { listActiveSessions, revokeSessionById } from '../../services/authApi.js';

export default function SessionsPage({ onNavigate }) {
  const { preferences, activeUiLang, t, isLoadingLanguage, quickSwitchUiLang } = usePreferences();
  const { isAuthenticated, refreshNow, logoutAll, clearSession } = useAuth();
  const [isSettingsOpen, setIsSettingsOpen] = useState(false);
  const settingsButtonRef = useRef(null);

  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(false);
  const [busyId, setBusyId] = useState(null);
  const [banner, setBanner] = useState(null);

  const navT = t.s01.securityNav;
  const sessT = t.s01.sessions;

  const loadSessions = useCallback(async () => {
    if (!isAuthenticated) {
      setItems([]);
      return;
    }
    setLoading(true);
    try {
      const data = await listActiveSessions();
      setItems(Array.isArray(data?.items) ? data.items : []);
    } catch {
      setBanner({ type: 'error', key: 'loadFailed' });
    } finally {
      setLoading(false);
    }
  }, [isAuthenticated]);

  useEffect(() => {
    loadSessions();
  }, [loadSessions]);

  const handleRefreshSession = async () => {
    setBanner(null);
    setBusyId('refresh');
    try {
      await refreshNow();
      setBanner({ type: 'success', key: 'refreshed' });
      await loadSessions();
    } catch {
      setBanner({ type: 'error', key: 'actionFailed' });
    } finally {
      setBusyId(null);
    }
  };

  const handleRevokeOne = async (sessionId, isCurrent) => {
    setBanner(null);
    setBusyId(sessionId);
    try {
      await revokeSessionById(sessionId);
      if (isCurrent) {
        clearSession();
        setItems([]);
      } else {
        await loadSessions();
      }
      setBanner({ type: 'success', key: 'revokedOne' });
    } catch {
      setBanner({ type: 'error', key: 'actionFailed' });
    } finally {
      setBusyId(null);
    }
  };

  const handleRevokeAll = async () => {
    setBanner(null);
    setBusyId('all');
    try {
      await logoutAll();
      setItems([]);
      setBanner({ type: 'success', key: 'revokedAll' });
    } catch {
      setBanner({ type: 'error', key: 'actionFailed' });
    } finally {
      setBusyId(null);
    }
  };

  const bannerMessage = banner
    ? banner.type === 'error'
      ? sessT.errors[banner.key]
      : sessT.messages[banner.key]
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

      <main className="mx-auto max-w-[1040px] space-y-5 px-4 py-6 sm:px-6 sm:py-8">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-[#203432] sm:text-[26px]">
            {navT.pageTitle}
          </h1>
          <p className="mt-1 text-sm text-[#526763]">{navT.pageSubtitle}</p>
        </div>

        <nav className="flex flex-wrap gap-2">
          <button
            type="button"
            className="min-h-[40px] rounded-lg bg-[#285C57] px-3.5 text-sm font-medium text-white"
          >
            {navT.tabSessions}
          </button>
          <button
            type="button"
            onClick={() => onNavigate && onNavigate('/settings/privacy')}
            className="min-h-[40px] cursor-pointer rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3.5 text-sm font-medium text-[#203432] hover:bg-[#E8EFEB]"
          >
            {navT.tabPrivacy}
          </button>
          <button
            type="button"
            onClick={() => onNavigate && onNavigate('/login')}
            className="min-h-[40px] cursor-pointer rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3.5 text-sm font-medium text-[#526763] hover:text-[#203432]"
          >
            {navT.backAuth}
          </button>
        </nav>

        {bannerMessage && (
          <div
            role={banner.type === 'error' ? 'alert' : 'status'}
            data-testid="sessions-banner"
            className={`flex items-start gap-2.5 rounded-xl border px-4 py-3 text-sm ${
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
            <span>{bannerMessage}</span>
          </div>
        )}

        {!isAuthenticated ? (
          <section className="rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-6">
            <h2 className="text-lg font-semibold text-[#203432]">{navT.authRequiredTitle}</h2>
            <p className="mt-1 text-sm text-[#526763]">{navT.authRequiredDetail}</p>
            <button
              type="button"
              onClick={() => onNavigate && onNavigate('/login')}
              className="mt-4 inline-flex min-h-[44px] cursor-pointer items-center justify-center rounded-[10px] bg-[#285C57] px-4 text-sm font-medium text-white hover:bg-[#204A46]"
            >
              {navT.goLoginButton}
            </button>
          </section>
        ) : (
          <section className="overflow-hidden rounded-xl border border-[#DCE3DF] bg-[#FAFBF8]">
            <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#DCE3DF] px-4 py-4 sm:px-6">
              <h2 className="text-lg font-semibold text-[#203432]">{sessT.sectionTitle}</h2>
              <div className="flex flex-wrap items-center gap-2">
                <button
                  type="button"
                  disabled={busyId !== null}
                  onClick={handleRefreshSession}
                  className="inline-flex min-h-[40px] cursor-pointer items-center gap-1.5 rounded-lg border border-[#DCE3DF] bg-white px-3 text-xs font-medium text-[#285C57] hover:bg-[#E8EFEB]"
                >
                  {busyId === 'refresh' ? (
                    <SpinnerIcon className="h-3.5 w-3.5 animate-spin" />
                  ) : (
                    <RefreshIcon className="h-3.5 w-3.5" />
                  )}
                  <span>{sessT.refreshTokenButton}</span>
                </button>
                <button
                  type="button"
                  disabled={busyId !== null}
                  onClick={handleRevokeAll}
                  className="inline-flex min-h-[40px] cursor-pointer items-center rounded-lg border border-[#E8CACA] bg-[#FBF3F3] px-3 text-xs font-medium text-[#B34F4F] hover:bg-[#F5E4E4]"
                >
                  {sessT.logoutAllButton}
                </button>
              </div>
            </div>

            {loading ? (
              <div className="flex items-center gap-2 px-6 py-8 text-sm text-[#526763]">
                <SpinnerIcon className="h-4 w-4 animate-spin text-[#6B9188]" />
                <span>{t.status.loading}</span>
              </div>
            ) : items.length === 0 ? (
              <p className="px-6 py-8 text-sm text-[#526763]">{sessT.emptyState}</p>
            ) : (
              <div className="divide-y divide-[#DCE3DF]">
                {items.map((item) => (
                  <div
                    key={item.sessionId}
                    data-testid="session-row"
                    className="flex flex-col gap-3 px-4 py-4 sm:flex-row sm:items-center sm:justify-between sm:px-6"
                  >
                    <div className="min-w-0 space-y-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="break-words [overflow-wrap:anywhere] text-sm font-semibold text-[#203432]">
                          {item.deviceInfo}
                        </span>
                        {item.current && (
                          <span className="inline-flex items-center rounded-full bg-[#E8EFEB] px-2.5 py-0.5 text-xs font-medium text-[#285C57]">
                            {sessT.currentBadge}
                          </span>
                        )}
                      </div>
                      <p className="text-xs text-[#526763]">
                        {sessT.lastActiveLabel}:{' '}
                        <span className="font-mono text-[#203432]">
                          {formatCheckedTimestamp(item.lastActiveAt, activeUiLang, preferences.zone, '—')}
                        </span>{' '}
                        · {sessT.expiresAtLabel}:{' '}
                        <span className="font-mono text-[#203432]">
                          {formatCheckedTimestamp(item.absoluteExpiresAt, activeUiLang, preferences.zone, '—')}
                        </span>
                      </p>
                    </div>
                    <button
                      type="button"
                      disabled={busyId !== null}
                      onClick={() => handleRevokeOne(item.sessionId, item.current)}
                      className="inline-flex min-h-[40px] shrink-0 cursor-pointer items-center justify-center rounded-lg border border-[#DCE3DF] bg-white px-3.5 text-xs font-medium text-[#203432] hover:border-[#E8CACA] hover:bg-[#FBF3F3] hover:text-[#B34F4F]"
                    >
                      {sessT.revokeButton}
                    </button>
                  </div>
                ))}
              </div>
            )}
          </section>
        )}
      </main>

      <PreferencesDialog
        isOpen={isSettingsOpen}
        onClose={() => setIsSettingsOpen(false)}
        triggerRef={settingsButtonRef}
      />
    </div>
  );
}
