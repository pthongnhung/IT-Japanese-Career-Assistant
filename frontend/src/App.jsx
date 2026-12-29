import { useCallback, useEffect, useRef, useState } from 'react';
import ApiResponseAccordion from './components/ApiResponseAccordion.jsx';
import CareerTargetPage from './components/CareerTargetPage.jsx';
import CvBuilderPage from './components/CvBuilderPage.jsx';
import Header from './components/Header.jsx';
import JobDescriptionPage from './components/JobDescriptionPage.jsx';
import ProfilePage from './components/ProfilePage.jsx';
import {
  AlertTriangleIcon,
  BrowserIcon,
  CheckCircleIcon,
  CloseIcon,
  DatabaseIcon,
  MinusCircleIcon,
  RefreshIcon,
  ServerIcon,
  SpinnerIcon,
  XCircleIcon,
} from './components/Icons.jsx';
import PreferencesDialog from './components/PreferencesDialog.jsx';
import StatusBadge from './components/StatusBadge.jsx';
import { usePreferences } from './hooks/usePreferences.js';
import { formatCheckedTimestamp } from './i18n/translations.js';
import { API_BASE_URL, checkSystemConnectivity } from './services/systemApi.js';

function OverallStatusBar({ state, message, timestampText, timeZone, t }) {
  const styles = {
    loading: {
      container: 'border-[#DCE3DF] bg-[#E8EFEB]/70 text-[#203432]',
      iconClass: 'text-[#6B9188]',
      Icon: SpinnerIcon,
    },
    healthy: {
      container: 'border-[#DCE3DF] bg-[#E8EFEB] text-[#203432]',
      iconClass: 'text-[#287052]',
      Icon: CheckCircleIcon,
    },
    degraded: {
      container: 'border-[#E6D5B8] bg-[#FBF6EE] text-[#203432]',
      iconClass: 'text-[#92601D]',
      Icon: AlertTriangleIcon,
    },
    error: {
      container: 'border-[#E8CACA] bg-[#FBF3F3] text-[#203432]',
      iconClass: 'text-[#B34F4F]',
      Icon: XCircleIcon,
    },
    nodata: {
      container: 'border-[#DCE3DF] bg-[#FAFBF8] text-[#203432]',
      iconClass: 'text-[#526763]',
      Icon: MinusCircleIcon,
    },
  };

  const { container, iconClass, Icon } = styles[state] || styles.nodata;

  return (
    <div
      role="status"
      aria-live="polite"
      className={`flex flex-wrap items-center justify-between gap-2 rounded-xl border px-4 py-3 sm:px-5 sm:py-3.5 ${container}`}
    >
      <div className="flex items-center gap-2.5 text-sm font-medium sm:text-[15px]">
        <Icon className={`h-4 w-4 shrink-0 ${iconClass}`} />
        <span>{message}</span>
      </div>
      <div className="text-[13px] text-[#526763]">
        <span>{t.lastCheckedLabel}: </span>
        <span data-testid="checked-timestamp" data-timezone={timeZone} className="font-mono text-[#203432]">
          {timestampText}
        </span>
      </div>
    </div>
  );
}

function ServiceRow({ icon, name, stack, technicalInfo, state, statusLabels }) {
  return (
    <div className="grid grid-cols-[minmax(0,1fr)_auto] items-start gap-x-3 gap-y-2 px-4 py-3.5 sm:px-5 sm:py-4 lg:grid-cols-[minmax(0,1fr)_auto_auto] lg:items-center lg:gap-x-5 lg:gap-y-0">
      <div className="flex min-w-0 items-start gap-3 lg:items-center">
        <span className="inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-lg border border-[#DCE3DF] bg-[#F2F3EF] text-[#526763]">
          {icon}
        </span>
        <div className="flex min-w-0 flex-col sm:flex-row sm:flex-wrap sm:items-baseline sm:gap-x-2.5 sm:gap-y-0.5">
          <span className="text-[15px] font-semibold text-[#203432]">{name}</span>
          <span className="text-[13px] text-[#526763] sm:text-sm">{stack}</span>
        </div>
      </div>

      <div className="col-start-2 row-start-1 justify-self-end lg:col-start-3">
        <StatusBadge state={state} labels={statusLabels} />
      </div>

      <span className="col-span-2 min-w-0 break-words [overflow-wrap:anywhere] font-mono text-xs leading-relaxed text-[#526763] sm:pl-11 sm:text-[13px] lg:col-span-1 lg:col-start-2 lg:row-start-1 lg:pl-0 lg:text-right">
        {technicalInfo}
      </span>
    </div>
  );
}

function SystemCheckPage() {
  const {
    preferences,
    activeUiLang,
    t,
    isLoadingLanguage,
    languageError,
    toast,
    quickSwitchUiLang,
    retryLanguageLoad,
    clearLanguageError,
    dismissToast,
  } = usePreferences();

  const [loading, setLoading] = useState(true);
  const [result, setResult] = useState(null);
  const [isSettingsOpen, setIsSettingsOpen] = useState(false);

  const settingsButtonRef = useRef(null);

  const runCheck = useCallback(async () => {
    setLoading(true);
    const data = await checkSystemConnectivity();
    setResult(data);
    setLoading(false);
  }, []);

  useEffect(() => {
    runCheck();
  }, [runCheck]);

  const systemCheck = result?.systemCheck;
  const actuatorHealth = result?.actuatorHealth;
  const systemPayload = systemCheck?.data;
  const actuatorPayload = actuatorHealth?.data;
  const dbInfo = systemPayload?.database;

  const backendReachable = Boolean(systemCheck?.httpStatus);
  const dbConnected = Boolean(dbInfo?.connected);

  const backendState = loading
    ? 'loading'
    : !result
      ? 'nodata'
      : !backendReachable
        ? 'error'
        : systemPayload?.status === 'UP'
          ? 'connected'
          : 'warning';

  const databaseState = loading
    ? 'loading'
    : !result
      ? 'nodata'
      : !backendReachable
        ? 'error'
        : dbConnected
          ? 'connected'
          : 'error';

  const overallState = loading
    ? 'loading'
    : !result
      ? 'nodata'
      : !backendReachable
        ? 'error'
        : dbConnected && systemPayload?.status === 'UP'
          ? 'healthy'
          : 'degraded';

  const backendTechSummary = loading
    ? t.status.loading
    : !result
      ? t.services.noDataDetail
      : backendReachable
        ? `${t.services.httpLabel} ${systemCheck.httpStatus}${systemCheck.httpStatus === 200 ? ' OK' : ''} · ${systemCheck.elapsedMs} ms · ${t.services.actuatorLabel}: ${actuatorPayload?.status || 'N/A'}`
        : systemCheck?.errorCode === 'NETWORK_ERROR'
          ? t.services.networkError
          : t.status.error;

  const databaseStackLabel =
    dbInfo?.product && dbInfo?.version && dbInfo.version !== 'N/A'
      ? `${dbInfo.product} ${dbInfo.version}`
      : t.services.databaseEngineFallback;

  const databaseTechSummary = loading
    ? t.status.loading
    : !result
      ? t.services.noDataDetail
      : !backendReachable
        ? t.services.noDataDetail
        : dbConnected
          ? `${dbInfo.databaseName} · ${t.services.querySuccess}`
          : `${dbInfo?.databaseName && dbInfo.databaseName !== 'N/A' ? `${dbInfo.databaseName} · ` : ''}${t.services.queryFailed}`;

  const timestampText = formatCheckedTimestamp(
    result?.checkedAt,
    activeUiLang,
    preferences.zone,
    t.noTimestamp
  );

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

      <main className="mx-auto max-w-[1120px] space-y-4 px-4 py-5 sm:space-y-5 sm:px-6 sm:py-6">
        {/* Thông báo lỗi tải gói ngôn ngữ từ Header (TC-020) */}
        {languageError && (
          <div
            role="alert"
            data-testid="language-load-error"
            className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#E8CACA] bg-[#FBF3F3] px-4 py-3 text-sm text-[#203432]"
          >
            <div className="flex min-w-0 items-start gap-2.5">
              <XCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#B34F4F]" />
              <div className="min-w-0">
                <p className="font-medium text-[#B34F4F]">{t.preferences.languageLoadErrorTitle}</p>
                <p className="mt-0.5 text-[13px] text-[#526763]">
                  {t.preferences.languageLoadErrorDetail}
                </p>
              </div>
            </div>
            <div className="flex shrink-0 items-center gap-2">
              <button
                type="button"
                onClick={retryLanguageLoad}
                className="inline-flex min-h-[36px] cursor-pointer items-center rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3 py-1 text-xs font-medium text-[#285C57] hover:bg-[#E8EFEB]"
              >
                {t.preferences.retryButton}
              </button>
              <button
                type="button"
                onClick={clearLanguageError}
                aria-label={t.preferences.dismissButton}
                className="inline-flex min-h-[36px] min-w-[36px] cursor-pointer items-center justify-center rounded-lg text-[#526763] hover:bg-[#F2F3EF]"
              >
                <CloseIcon className="h-4 w-4" />
              </button>
            </div>
          </div>
        )}

        {/* Title & Primary Action Row */}
        <section className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h1 className="text-2xl font-semibold tracking-tight text-[#203432] sm:text-[26px]">
              {t.pageTitle}
            </h1>
            <p className="mt-1 text-sm text-[#526763] sm:text-[15px]">{t.pageSubtitle}</p>
          </div>

          <button
            type="button"
            onClick={runCheck}
            disabled={loading}
            className="inline-flex min-h-[44px] w-full shrink-0 cursor-pointer items-center justify-center gap-2 rounded-[10px] bg-[#285C57] px-4 text-sm font-medium text-white transition-colors hover:bg-[#204A46] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] disabled:cursor-not-allowed disabled:opacity-65 sm:h-[42px] sm:min-h-0 sm:w-auto sm:text-[15px]"
          >
            {loading ? (
              <SpinnerIcon className="h-4 w-4 animate-spin" />
            ) : (
              <RefreshIcon className="h-4 w-4" />
            )}
            <span>{loading ? t.checkingButton : t.recheckButton}</span>
          </button>
        </section>

        {/* Compact Overall Status Strip */}
        <OverallStatusBar
          state={overallState}
          message={t.overall[overallState]}
          timestampText={timestampText}
          timeZone={preferences.zone}
          t={t}
        />

        {/* Explicit Error Guidance (only when Backend or Database has an issue) */}
        {!loading && (overallState === 'error' || overallState === 'degraded') && (
          <div
            role="alert"
            className="flex items-start gap-2.5 rounded-xl border border-[#E8CACA] bg-[#FBF3F3] px-4 py-3 text-sm text-[#203432]"
          >
            <XCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#B34F4F]" />
            <div>
              <p className="font-medium text-[#B34F4F]">{t.errorBannerTitle}</p>
              <p className="mt-0.5 text-[13px] text-[#526763]">
                {overallState === 'error' ? t.errorBackendHint : t.errorDatabaseHint}
              </p>
            </div>
          </div>
        )}

        {/* Unified Connection Status Panel (3 compact rows) */}
        <section className="overflow-hidden rounded-xl border border-[#DCE3DF] bg-[#FAFBF8]">
          <div className="border-b border-[#DCE3DF] px-4 py-3 sm:px-5 sm:py-3.5">
            <h2 className="text-base font-semibold text-[#203432] sm:text-[18px]">
              {t.sectionStatusTitle}
            </h2>
          </div>

          <div className="divide-y divide-[#DCE3DF]">
            <ServiceRow
              icon={<BrowserIcon className="h-4 w-4" />}
              name={t.services.frontendName}
              stack={t.services.frontendStack}
              technicalInfo={API_BASE_URL}
              state="connected"
              statusLabels={t.status}
            />
            <ServiceRow
              icon={<ServerIcon className="h-4 w-4" />}
              name={t.services.backendName}
              stack={t.services.backendStack}
              technicalInfo={backendTechSummary}
              state={backendState}
              statusLabels={t.status}
            />
            <ServiceRow
              icon={<DatabaseIcon className="h-4 w-4" />}
              name={t.services.databaseName}
              stack={databaseStackLabel}
              technicalInfo={databaseTechSummary}
              state={databaseState}
              statusLabels={t.status}
            />
          </div>
        </section>

        {/* Collapsible API Response Accordion (Collapsed by default) */}
        <ApiResponseAccordion
          systemCheck={systemCheck}
          actuatorHealth={actuatorHealth}
          t={t.apiSection}
        />
      </main>

      {/* Toast thông báo lưu tùy chọn thành công */}
      {toast && (
        <div
          role="status"
          aria-live="polite"
          data-testid="preferences-toast"
          className="fixed right-4 bottom-4 left-4 z-40 mx-auto flex max-w-md items-center justify-between gap-2.5 rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] px-4 py-3 text-sm text-[#203432] shadow-[0_8px_24px_rgba(32,52,50,0.12)] sm:left-auto"
        >
          <span className="flex min-w-0 items-center gap-2">
            <CheckCircleIcon className="h-4 w-4 shrink-0 text-[#287052]" />
            <span>{toast.message}</span>
          </span>
          <button
            type="button"
            onClick={dismissToast}
            aria-label={t.preferences.dismissButton}
            className="inline-flex h-7 w-7 shrink-0 cursor-pointer items-center justify-center rounded-md text-[#526763] hover:bg-[#F2F3EF]"
          >
            <CloseIcon className="h-3.5 w-3.5" />
          </button>
        </div>
      )}

      {/* Hộp thoại Cài đặt Ngôn ngữ & Múi giờ (Desktop Modal / Mobile Bottom Sheet) */}
      <PreferencesDialog
        isOpen={isSettingsOpen}
        onClose={() => setIsSettingsOpen(false)}
        triggerRef={settingsButtonRef}
      />
    </div>
  );
}

function isCareerTargetRoute(pathname) {
  return pathname === '/onboarding/target' || pathname === '/onboarding/target/';
}

function isProfileRoute(pathname) {
  return pathname === '/profile' || pathname === '/profile/';
}

function isJobDescriptionsRoute(pathname) {
  return pathname === '/job-descriptions' || pathname === '/job-descriptions/';
}

function isCvsRoute(pathname) {
  return pathname === '/cvs' || pathname === '/cvs/';
}

export default function App() {
  const [locationState, setLocationState] = useState(() => ({
    pathname: typeof window !== 'undefined' ? window.location.pathname : '/',
    search: typeof window !== 'undefined' ? window.location.search : '',
  }));

  useEffect(() => {
    const syncLocation = () => {
      setLocationState({
        pathname: window.location.pathname,
        search: window.location.search,
      });
    };
    window.addEventListener('popstate', syncLocation);
    return () => window.removeEventListener('popstate', syncLocation);
  }, []);

  const navigateTo = useCallback((nextPath, nextSearch = '') => {
    if (typeof window === 'undefined') {
      return;
    }
    const target = `${nextPath}${nextSearch}`;
    window.history.pushState({}, '', target);
    setLocationState({ pathname: nextPath, search: nextSearch });
  }, []);

  // Chế độ xem thử CHỈ hoạt động trong Vite DEV khi bật tường minh ?demo=1 (tắt hoàn toàn ở production build)
  const isDemoPreview =
    import.meta.env.DEV && new URLSearchParams(locationState.search).get('demo') === '1';

  if (isCareerTargetRoute(locationState.pathname)) {
    return (
      <CareerTargetPage
        isDemoPreview={isDemoPreview}
        onSkipToManualProfile={null}
      />
    );
  }

  if (isProfileRoute(locationState.pathname)) {
    return (
      <ProfilePage
        isDemoPreview={isDemoPreview}
        onNavigateToTarget={() =>
          navigateTo('/onboarding/target', isDemoPreview ? '?demo=1' : '')
        }
      />
    );
  }

  if (isJobDescriptionsRoute(locationState.pathname)) {
    return (
      <JobDescriptionPage
        isDemoPreview={isDemoPreview}
        onNavigateToTarget={() =>
          navigateTo('/onboarding/target', isDemoPreview ? '?demo=1' : '')
        }
      />
    );
  }

  if (isCvsRoute(locationState.pathname)) {
    return <CvBuilderPage isDemoPreview={isDemoPreview} />;
  }

  return <SystemCheckPage />;
}
