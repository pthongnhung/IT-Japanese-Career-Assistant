import { StrictMode, useEffect, useMemo, useRef, useState } from 'react';
import { createRoot } from 'react-dom/client';
import Header from '../../../src/components/Header.jsx';
import PreferencesDialog from '../../../src/components/PreferencesDialog.jsx';
import { PreferencesProvider } from '../../../src/context/PreferencesContext.jsx';
import { usePreferences } from '../../../src/hooks/usePreferences.js';
import '../../../src/index.css';
import {
  fetchAccountPreferences,
  saveAccountPreferences,
  syncGuestPreferencesToAccount,
} from '../../../src/services/preferencesApi.js';

/**
 * Test fixture riêng cho kiểm thử Playwright T004C (TC-019, TC-020, IME, scroll/cursor, API 412).
 * KHÔNG được import bởi src/main.jsx và KHÔNG xuất hiện trong bundle production (dist/).
 */
function HarnessWorkspace({ mode, etagState }) {
  const {
    preferences,
    activeUiLang,
    t,
    isLoadingLanguage,
    languageError,
    toast,
    quickSwitchUiLang,
    retryLanguageLoad,
  } = usePreferences();

  const [isSettingsOpen, setIsSettingsOpen] = useState(false);
  const [draftAnswer, setDraftAnswer] = useState('');
  const [imeLog, setImeLog] = useState([]);
  const [syncResult, setSyncResult] = useState(null);

  // Chụp cấu hình tác vụ tại thời điểm tạo (BR-009: tác vụ đã tạo giữ nguyên cấu hình ban đầu)
  const [frozenTaskSnapshot] = useState(() => ({
    taskLang: preferences.taskLang,
    feedbackLang: preferences.feedbackLang,
    zone: preferences.zone,
  }));

  const settingsBtnRef = useRef(null);
  const answerRef = useRef(null);
  const scrollBoxRef = useRef(null);

  // Gắn helper kiểm thử API opt-in sync vào window chỉ trong fixture test
  useEffect(() => {
    window.__ijcaTestSyncGuest = async ({ userConfirmedSync, isCreate = false }) => {
      const res = await syncGuestPreferencesToAccount({
        guestPreferences: preferences,
        userConfirmedSync,
        etag: etagState?.current || null,
        isCreate,
        accessToken: 'mock-test-jwt-token-not-real',
      });
      setSyncResult(res);
      return res;
    };
    return () => {
      delete window.__ijcaTestSyncGuest;
    };
  }, [preferences, etagState]);

  return (
    <div className="min-h-screen bg-[#F2F3EF] text-[#203432]">
      <Header
        lang={activeUiLang}
        onChangeLang={quickSwitchUiLang}
        onOpenSettings={() => setIsSettingsOpen(true)}
        settingsButtonRef={settingsBtnRef}
        isLoadingLanguage={isLoadingLanguage}
        t={t}
      />

      <main className="mx-auto max-w-[960px] space-y-4 px-4 py-5">
        {languageError && (
          <div
            role="alert"
            data-testid="harness-lang-error"
            className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-[#E8CACA] bg-[#FBF3F3] px-4 py-3 text-sm"
          >
            <div>
              <p className="font-medium text-[#B34F4F]">{t.preferences.languageLoadErrorTitle}</p>
              <p className="text-xs text-[#526763]">{t.preferences.languageLoadErrorDetail}</p>
            </div>
            <button
              type="button"
              data-testid="harness-retry-lang"
              onClick={retryLanguageLoad}
              className="rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3 py-1.5 text-xs font-medium text-[#285C57]"
            >
              {t.preferences.retryButton}
            </button>
          </div>
        )}

        <section className="rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4">
          <h1 data-testid="harness-heading" className="text-lg font-semibold">
            {t.pageTitle} · Test Fixture ({mode})
          </h1>

          <div data-testid="active-preferences" className="mt-2 grid grid-cols-2 gap-2 font-mono text-xs sm:grid-cols-4">
            <span data-testid="pref-uiLang">uiLang={preferences.uiLang}</span>
            <span data-testid="pref-taskLang">taskLang={preferences.taskLang}</span>
            <span data-testid="pref-feedbackLang">feedbackLang={preferences.feedbackLang}</span>
            <span data-testid="pref-zone">zone={preferences.zone}</span>
          </div>

          <div data-testid="frozen-task-snapshot" className="mt-2 font-mono text-xs text-[#526763]">
            frozen: taskLang={frozenTaskSnapshot.taskLang}, feedbackLang={frozenTaskSnapshot.feedbackLang}, zone={frozenTaskSnapshot.zone}
          </div>
        </section>

        <section className="rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4">
          <label htmlFor="draft-answer-input" className="block text-sm font-medium">
            Draft Answer Input (TC-019 / TC-020)
          </label>
          <textarea
            id="draft-answer-input"
            ref={answerRef}
            data-testid="draft-answer"
            rows={4}
            value={draftAnswer}
            onChange={(e) => setDraftAnswer(e.target.value)}
            onCompositionStart={() => setImeLog((prev) => [...prev, 'start'])}
            onCompositionEnd={() => setImeLog((prev) => [...prev, 'end'])}
            className="mt-2 w-full rounded-lg border border-[#DCE3DF] bg-white p-3 text-sm"
          />
          <div data-testid="ime-log" className="mt-1 font-mono text-xs text-[#526763]">
            {imeLog.join(',')}
          </div>
        </section>

        <div
          ref={scrollBoxRef}
          data-testid="scroll-container"
          className="h-32 overflow-y-auto rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-3 text-xs"
        >
          <div className="h-[480px]">Scrollable draft workspace content</div>
        </div>

        {syncResult && (
          <pre data-testid="sync-result" className="rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] p-2 font-mono text-xs">
            {JSON.stringify(syncResult)}
          </pre>
        )}

        {toast && (
          <div role="status" data-testid="harness-toast" className="rounded-lg border border-[#DCE3DF] bg-[#E8EFEB] px-3 py-2 text-xs">
            {toast.message}
          </div>
        )}
      </main>

      <PreferencesDialog
        isOpen={isSettingsOpen}
        onClose={() => setIsSettingsOpen(false)}
        triggerRef={settingsBtnRef}
      />
    </div>
  );
}

function HarnessRoot() {
  const params = new URLSearchParams(window.location.search);
  const mode = params.get('mode') || 'guest';
  const etagRef = useRef('"v1"');

  const accountAdapter = useMemo(() => {
    if (mode !== 'account-mock') {
      return null;
    }
    return {
      async fetchLatest() {
        const res = await fetchAccountPreferences({
          accessToken: 'mock-test-jwt-token-not-real',
        });
        if (res.etag) {
          etagRef.current = res.etag;
        }
        return res;
      },
      async save(nextPrefs) {
        const res = await saveAccountPreferences({
          preferences: nextPrefs,
          etag: etagRef.current,
          isCreate: false,
          accessToken: 'mock-test-jwt-token-not-real',
        });
        if (res.etag) {
          etagRef.current = res.etag;
        }
        return res;
      },
    };
  }, [mode]);

  return (
    <PreferencesProvider accountAdapter={accountAdapter}>
      <HarnessWorkspace mode={mode} etagState={etagRef} />
    </PreferencesProvider>
  );
}

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <HarnessRoot />
  </StrictMode>
);
