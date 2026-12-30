import { useCallback, useEffect, useRef, useState } from 'react';
import Header from '../Header.jsx';
import { CheckCircleIcon, SpinnerIcon, XCircleIcon } from '../Icons.jsx';
import PreferencesDialog from '../PreferencesDialog.jsx';
import { useAuth } from '../../context/AuthContext.jsx';
import { usePreferences } from '../../hooks/usePreferences.js';
import { formatCheckedTimestamp } from '../../i18n/translations.js';
import { listDataGrants, revokeDataGrant, upsertDataGrant } from '../../services/dataGrantApi.js';

const DEFAULT_GRANT_ID = '11111111-1111-4111-8111-111111111111';
const SOURCE_CATALOG = [
  { id: '22222222-2222-4222-8222-222222222221', labelKey: 'sourceProfile' },
  { id: '22222222-2222-4222-8222-222222222222', labelKey: 'sourceJd' },
];

export default function DataConsentPage({ onNavigate }) {
  const { preferences, activeUiLang, t, isLoadingLanguage, quickSwitchUiLang } = usePreferences();
  const { isAuthenticated } = useAuth();
  const [isSettingsOpen, setIsSettingsOpen] = useState(false);
  const settingsButtonRef = useRef(null);

  // FR-DATA-001: KHÔNG BAO GIỜ chọn sẵn nguồn dữ liệu mặc định (unchecked by default!)
  const [selectedSources, setSelectedSources] = useState([]);
  const [purpose, setPurpose] = useState('JD_ANALYSIS');
  const [provider, setProvider] = useState('IJCA Structured AI Gateway');
  const [policyVersion, setPolicyVersion] = useState('policy-2026.1');
  const [grants, setGrants] = useState([]);
  const [history, setHistory] = useState([]);
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [banner, setBanner] = useState(null);

  const navT = t.s01.securityNav;
  const privT = t.s01.privacy;

  const loadGrants = useCallback(async () => {
    if (!isAuthenticated) {
      setGrants([]);
      setHistory([]);
      return;
    }
    setLoading(true);
    try {
      const data = await listDataGrants();
      setGrants(Array.isArray(data?.items) ? data.items : []);
      setHistory(Array.isArray(data?.history) ? data.history : []);
    } catch {
      setBanner({ type: 'error', key: 'loadFailed' });
    } finally {
      setLoading(false);
    }
  }, [isAuthenticated]);

  useEffect(() => {
    loadGrants();
  }, [loadGrants]);

  const toggleSource = (sourceId) => {
    setSelectedSources((prev) =>
      prev.includes(sourceId) ? prev.filter((id) => id !== sourceId) : [...prev, sourceId]
    );
  };

  const handleDecision = async (decision) => {
    setBanner(null);
    if (selectedSources.length === 0) {
      setBanner({ type: 'error', key: 'sourcesRequired' });
      return;
    }
    setBusy(true);
    try {
      await upsertDataGrant(DEFAULT_GRANT_ID, {
        sources: selectedSources,
        purpose,
        provider: provider.trim() || 'IJCA Structured AI Gateway',
        decision,
        policyVersion: policyVersion.trim() || 'policy-2026.1',
      });
      setBanner({ type: 'success', key: decision === 'GRANT' ? 'granted' : 'revoked' });
      await loadGrants();
    } catch {
      setBanner({ type: 'error', key: 'actionFailed' });
    } finally {
      setBusy(false);
    }
  };

  const handleDeleteGrant = async (grantId) => {
    setBanner(null);
    setBusy(true);
    try {
      await revokeDataGrant(grantId);
      setBanner({ type: 'success', key: 'deleted' });
      await loadGrants();
    } catch {
      setBanner({ type: 'error', key: 'actionFailed' });
    } finally {
      setBusy(false);
    }
  };

  const hasActiveGrant = grants.some((g) => g.decision === 'GRANT');
  const bannerMessage = banner
    ? banner.type === 'error'
      ? privT.errors[banner.key]
      : privT.messages[banner.key]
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
            onClick={() => onNavigate && onNavigate('/settings/sessions')}
            className="min-h-[40px] cursor-pointer rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3.5 text-sm font-medium text-[#203432] hover:bg-[#E8EFEB]"
          >
            {navT.tabSessions}
          </button>
          <button
            type="button"
            className="min-h-[40px] rounded-lg bg-[#285C57] px-3.5 text-sm font-medium text-white"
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
            data-testid="privacy-banner"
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
          <section className="space-y-6 rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-5 sm:p-6">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <h2 className="text-lg font-semibold text-[#203432]">{privT.sectionTitle}</h2>
              <span
                data-testid="consent-status-pill"
                className={`inline-flex items-center rounded-full px-3 py-1 text-xs font-medium ${
                  hasActiveGrant
                    ? 'bg-[#E8EFEB] text-[#287052]'
                    : 'border border-[#DCE3DF] bg-[#F2F3EF] text-[#526763]'
                }`}
              >
                {hasActiveGrant ? privT.badgeGranted : privT.badgeClosed}
              </span>
            </div>

            <div className="space-y-3">
              <p className="text-sm font-medium text-[#203432]">{privT.sourcesLabel}</p>
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                {SOURCE_CATALOG.map((src) => {
                  const checked = selectedSources.includes(src.id);
                  return (
                    <label
                      key={src.id}
                      className={`flex min-h-[48px] cursor-pointer items-center gap-3 rounded-lg border px-3.5 py-2.5 text-sm transition-colors ${
                        checked
                          ? 'border-[#285C57] bg-[#E8EFEB]/60 text-[#203432]'
                          : 'border-[#DCE3DF] bg-white text-[#203432]'
                      }`}
                    >
                      <input
                        type="checkbox"
                        checked={checked}
                        onChange={() => toggleSource(src.id)}
                        className="h-4 w-4 shrink-0 accent-[#285C57]"
                      />
                      <span>{privT[src.labelKey]}</span>
                    </label>
                  );
                })}
              </div>
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <div>
                <label htmlFor="grant-purpose" className="block text-xs font-medium text-[#526763]">
                  {privT.purposeLabel}
                </label>
                <select
                  id="grant-purpose"
                  value={purpose}
                  onChange={(e) => setPurpose(e.target.value)}
                  className="mt-1.5 w-full rounded-lg border border-[#DCE3DF] bg-white px-3 py-2.5 text-sm text-[#203432]"
                >
                  <option value="JD_ANALYSIS">{privT.purposeJd}</option>
                  <option value="CV_REVIEW">{privT.purposeCv}</option>
                </select>
              </div>
              <div>
                <label htmlFor="grant-provider" className="block text-xs font-medium text-[#526763]">
                  {privT.providerLabel}
                </label>
                <input
                  id="grant-provider"
                  type="text"
                  value={provider}
                  onChange={(e) => setProvider(e.target.value)}
                  className="mt-1.5 w-full rounded-lg border border-[#DCE3DF] bg-white px-3 py-2.5 text-sm text-[#203432]"
                />
              </div>
              <div>
                <label htmlFor="grant-policy" className="block text-xs font-medium text-[#526763]">
                  {privT.policyVersionLabel}
                </label>
                <input
                  id="grant-policy"
                  type="text"
                  value={policyVersion}
                  onChange={(e) => setPolicyVersion(e.target.value)}
                  className="mt-1.5 w-full rounded-lg border border-[#DCE3DF] bg-white px-3 py-2.5 font-mono text-sm text-[#203432]"
                />
              </div>
            </div>

            <div className="flex flex-col gap-2.5 sm:flex-row">
              <button
                type="button"
                disabled={busy}
                onClick={() => handleDecision('GRANT')}
                className="inline-flex min-h-[44px] cursor-pointer items-center justify-center gap-2 rounded-[10px] bg-[#285C57] px-5 text-sm font-medium text-white hover:bg-[#204A46] disabled:opacity-60"
              >
                {busy && <SpinnerIcon className="h-4 w-4 animate-spin" />}
                <span>{privT.grantButton}</span>
              </button>
              <button
                type="button"
                disabled={busy}
                onClick={() => handleDecision('REVOKE')}
                className="inline-flex min-h-[44px] cursor-pointer items-center justify-center rounded-[10px] border border-[#E8CACA] bg-[#FBF3F3] px-5 text-sm font-medium text-[#B34F4F] hover:bg-[#F5E4E4] disabled:opacity-60"
              >
                {privT.revokeButton}
              </button>
            </div>

            <div className="border-t border-[#DCE3DF] pt-5">
              <h3 className="text-sm font-semibold text-[#203432]">{privT.activeGrantsTitle}</h3>
              {loading ? (
                <p className="mt-2 text-xs text-[#526763]">{t.status.loading}</p>
              ) : grants.length === 0 ? (
                <p className="mt-2 text-xs text-[#526763]">{privT.emptyGrants}</p>
              ) : (
                <div className="mt-3 space-y-2">
                  {grants.map((g) => (
                    <div
                      key={g.grantId}
                      data-testid="grant-item-row"
                      className="flex flex-col gap-2 rounded-lg border border-[#DCE3DF] bg-white px-3.5 py-3 text-xs sm:flex-row sm:items-center sm:justify-between"
                    >
                      <div className="min-w-0 space-y-0.5">
                        <p className="font-mono font-semibold text-[#203432]">
                          {g.purpose} · {g.decision} · {privT.revisionLabel} #{g.revision}
                        </p>
                        <p className="break-words [overflow-wrap:anywhere] text-[#526763]">
                          {g.provider} · {g.policyVersion}
                        </p>
                      </div>
                      <button
                        type="button"
                        disabled={busy}
                        onClick={() => handleDeleteGrant(g.grantId)}
                        className="inline-flex min-h-[36px] shrink-0 cursor-pointer items-center justify-center rounded-md border border-[#E8CACA] bg-[#FBF3F3] px-3 font-medium text-[#B34F4F] hover:bg-[#F5E4E4]"
                      >
                        {privT.deleteGrantButton}
                      </button>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="border-t border-[#DCE3DF] pt-5">
              <h3 className="text-xs font-semibold tracking-wider text-[#526763] uppercase">
                {privT.historyTitle}
              </h3>
              {history.length === 0 ? (
                <p className="mt-2 text-xs text-[#526763]">{privT.emptyHistory}</p>
              ) : (
                <div className="mt-3 divide-y divide-[#DCE3DF] rounded-lg border border-[#DCE3DF] bg-white">
                  {history.map((rev) => (
                    <div
                      key={`${rev.grantId}-${rev.revision}`}
                      data-testid="grant-history-row"
                      className="flex flex-wrap items-center justify-between gap-2 px-3.5 py-2.5 text-xs"
                    >
                      <span className="font-mono text-[#526763]">
                        {formatCheckedTimestamp(rev.createdAt, activeUiLang, preferences.zone, '—')}
                      </span>
                      <span className="font-mono font-semibold text-[#203432]">
                        {rev.decision} (rev {rev.revision})
                      </span>
                      <span className="font-mono text-[#526763]">{rev.policyVersion}</span>
                    </div>
                  ))}
                </div>
              )}
            </div>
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
