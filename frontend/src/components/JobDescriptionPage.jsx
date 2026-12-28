import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import Header from './Header.jsx';
import {
  AlertTriangleIcon,
  CheckCircleIcon,
  CloseIcon,
  InfoCircleIcon,
  RefreshIcon,
  SpinnerIcon,
  XCircleIcon,
} from './Icons.jsx';
import PreferencesDialog from './PreferencesDialog.jsx';
import {
  JD_MAX_LENGTH,
  SAMPLE_JD_NO_JLPT,
  SAMPLE_JD_T007,
  countCodePoints,
  simulateLocalJdExtraction,
  validateJdForm,
} from '../constants/jobDescription.js';
import { usePreferences } from '../hooks/usePreferences.js';
import {
  JobDescriptionApiError,
  buildJdRequestSignature,
  generateJdIdempotencyKey,
  pollJobUntilDone,
  submitJobDescription,
} from '../services/jobDescriptionApi.js';
import { API_BASE_URL } from '../services/systemApi.js';

function CategoryBadge({ category, labels }) {
  const config = {
    MUST: {
      classes: 'border-[#E8CACA] bg-[#FBF3F3] text-[#B34F4F]',
      Icon: CheckCircleIcon,
    },
    PREFERRED: {
      classes: 'border-[#E6D5B8] bg-[#FBF6EE] text-[#92601D]',
      Icon: InfoCircleIcon,
    },
    UNCLEAR: {
      classes: 'border-[#DCE3DF] bg-[#F2F3EF] text-[#526763]',
      Icon: AlertTriangleIcon,
    },
  };
  const { classes, Icon } = config[category] || config.UNCLEAR;
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-semibold ${classes}`}
    >
      <Icon className="h-3.5 w-3.5 shrink-0" />
      <span>{labels[category] || category}</span>
    </span>
  );
}

function renderVerbatimWithHighlight(originalText, selectedReq) {
  if (typeof originalText !== 'string') {
    return null;
  }
  if (
    !selectedReq ||
    typeof selectedReq.startOffset !== 'number' ||
    typeof selectedReq.endOffset !== 'number'
  ) {
    return originalText;
  }
  const { startOffset, endOffset } = selectedReq;
  if (startOffset < 0 || endOffset <= startOffset || endOffset > originalText.length) {
    return originalText;
  }
  const before = originalText.slice(0, startOffset);
  const highlighted = originalText.slice(startOffset, endOffset);
  const after = originalText.slice(endOffset);

  return (
    <>
      {before}
      <mark
        data-testid="jd-source-highlight"
        data-start={startOffset}
        data-end={endOffset}
        className="rounded bg-[#F5E6C8] px-0.5 text-[#203432] ring-1 ring-[#C6A66B]/60"
      >
        {highlighted}
      </mark>
      {after}
    </>
  );
}

export default function JobDescriptionPage({
  isDemoPreview = false,
  accessToken = null,
  apiBaseUrl = API_BASE_URL,
  fetchImpl = globalThis.fetch,
  pollIntervalMs = 350,
  onNavigateToTarget = null,
}) {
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

  const jdt = t.jobDescription;

  const [jdText, setJdText] = useState('');
  const [sourceUrl, setSourceUrl] = useState('');
  const [contentConfirmed, setContentConfirmed] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});

  const [submitState, setSubmitState] = useState('idle'); // idle | submitting | polling | succeeded | error
  const [activeJobInfo, setActiveJobInfo] = useState(null); // { jdVersionId, jobId, state }
  const [extractionResult, setExtractionResult] = useState(null);
  const [selectedReqId, setSelectedReqId] = useState(null);
  const [activeFilter, setActiveFilter] = useState('ALL');
  const [apiFeedback, setApiFeedback] = useState(null);

  const [isSettingsOpen, setIsSettingsOpen] = useState(false);
  const settingsButtonRef = useRef(null);
  const inFlightRef = useRef(false);
  const abortControllerRef = useRef(null);
  const lastIdempotencyRef = useRef({ signature: null, key: null });

  useEffect(() => {
    if (typeof document !== 'undefined' && jdt?.documentTitle) {
      document.title = jdt.documentTitle;
    }
  }, [jdt?.documentTitle]);

  useEffect(() => {
    return () => {
      if (abortControllerRef.current) {
        abortControllerRef.current.abort();
      }
    };
  }, []);

  const codePointLength = useMemo(() => countCodePoints(jdText), [jdText]);

  const requirements = useMemo(
    () => (Array.isArray(extractionResult?.requirements) ? extractionResult.requirements : []),
    [extractionResult]
  );

  const categoryCounts = useMemo(() => {
    const counts = { ALL: requirements.length, MUST: 0, PREFERRED: 0, UNCLEAR: 0 };
    for (const req of requirements) {
      if (req.category === 'MUST') counts.MUST += 1;
      else if (req.category === 'PREFERRED') counts.PREFERRED += 1;
      else counts.UNCLEAR += 1;
    }
    return counts;
  }, [requirements]);

  const filteredRequirements = useMemo(() => {
    if (activeFilter === 'ALL') return requirements;
    return requirements.filter((req) => req.category === activeFilter);
  }, [requirements, activeFilter]);

  const selectedRequirement = useMemo(
    () => requirements.find((req) => req.id === selectedReqId) || null,
    [requirements, selectedReqId]
  );

  const mapApiErrorToFeedback = useCallback(
    (err) => {
      const fb = jdt.feedback;
      if (err instanceof JobDescriptionApiError) {
        if (err.isUnauthorized) {
          return { type: 'auth', title: fb.authRequiredTitle, detail: fb.authRequiredDetail, retryable: false };
        }
        if (err.isTargetIncomplete) {
          return {
            type: 'targetIncomplete',
            title: fb.targetIncompleteTitle,
            detail: fb.targetIncompleteDetail,
            retryable: false,
          };
        }
        if (err.isContentPermissionRequired) {
          return {
            type: 'permissionDenied',
            title: fb.permissionDeniedTitle,
            detail: fb.permissionDeniedDetail,
            retryable: false,
          };
        }
        if (err.isForbidden) {
          return { type: 'forbidden', title: fb.forbiddenTitle, detail: fb.forbiddenDetail, retryable: false };
        }
        if (err.isNotFound) {
          return { type: 'notFound', title: fb.notFoundTitle, detail: fb.notFoundDetail, retryable: true };
        }
        if (err.isIdempotencyConflict) {
          return {
            type: 'idempotencyConflict',
            title: fb.idempotencyConflictTitle,
            detail: fb.idempotencyConflictDetail,
            retryable: true,
            resetKey: true,
          };
        }
        if (err.isValidationError) {
          return { type: 'validation', title: fb.validationTitle, detail: fb.validationDetail, retryable: false };
        }
        if (err.isNetworkError) {
          return { type: 'network', title: fb.networkTitle, detail: fb.networkDetail, retryable: true };
        }
      }
      return { type: 'server', title: fb.serverTitle, detail: fb.serverDetail, retryable: true };
    },
    [jdt.feedback]
  );

  const runExtraction = useCallback(
    async ({ forceNewIdempotencyKey = false } = {}) => {
      if (inFlightRef.current) {
        return;
      }

      const validation = validateJdForm({
        text: jdText,
        sourceUrl,
        contentConfirmed,
      });
      if (!validation.valid) {
        setFieldErrors(validation.errors);
        setApiFeedback(null);
        return;
      }
      setFieldErrors({});
      setApiFeedback(null);

      // Chế độ xem thử DEV (?demo=1): chạy mô phỏng cục bộ động, KHÔNG gọi mạng và KHÔNG ghi storage
      if (isDemoPreview) {
        inFlightRef.current = true;
        setSubmitState('polling');
        setActiveJobInfo({
          jdVersionId: 'demo-jd-version',
          jobId: 'demo-job',
          state: 'QUEUED',
        });

        await new Promise((resolve) => setTimeout(resolve, 60));

        const extracted = simulateLocalJdExtraction(jdText, preferences.feedbackLang || activeUiLang);
        const result = {
          jdVersionId: 'demo-jd-version',
          rootId: 'demo-jd-version',
          rev: 1,
          originalText: jdText,
          sourceUrl: sourceUrl.trim() || null,
          taskLang: preferences.taskLang || 'ja',
          feedbackLang: preferences.feedbackLang || activeUiLang,
          approvedAt: null,
          draft: true,
          requirements: extracted,
        };
        setExtractionResult(result);
        setActiveFilter('ALL');
        const firstHighlightable = extracted.find((r) => typeof r.startOffset === 'number');
        setSelectedReqId(firstHighlightable ? firstHighlightable.id : extracted[0]?.id || null);
        setActiveJobInfo({ jdVersionId: result.jdVersionId, jobId: 'demo-job', state: 'SUCCEEDED' });
        setSubmitState('succeeded');
        inFlightRef.current = false;
        return;
      }

      // Ngoài chế độ DEV demo: chưa có JWT thật (T029) -> chặn gửi POST và giữ bản nháp
      if (!accessToken) {
        setSubmitState('error');
        setApiFeedback({
          type: 'auth',
          title: jdt.feedback.authRequiredTitle,
          detail: jdt.feedback.authRequiredDetail,
          retryable: false,
        });
        return;
      }

      const payloadParams = {
        text: jdText,
        sourceUrl: sourceUrl.trim(),
        taskLang: preferences.taskLang || 'ja',
        feedbackLang: preferences.feedbackLang || 'vi',
      };
      const signature = buildJdRequestSignature(payloadParams);
      let idempotencyKey;
      if (
        !forceNewIdempotencyKey &&
        lastIdempotencyRef.current.signature === signature &&
        lastIdempotencyRef.current.key
      ) {
        idempotencyKey = lastIdempotencyRef.current.key;
      } else {
        idempotencyKey = generateJdIdempotencyKey();
        lastIdempotencyRef.current = { signature, key: idempotencyKey };
      }

      inFlightRef.current = true;
      setSubmitState('submitting');
      const controller = new AbortController();
      abortControllerRef.current = controller;

      try {
        const accepted = await submitJobDescription({
          ...payloadParams,
          idempotencyKey,
          accessToken,
          baseUrl: apiBaseUrl,
          fetchImpl,
        });

        // 202 Accepted: KHÔNG coi là hoàn tất; chuyển sang trạng thái đang xử lý & thăm dò GET /api/v1/jobs/{id}
        setSubmitState('polling');
        setActiveJobInfo({
          jdVersionId: accepted.jdVersionId,
          jobId: accepted.jobId,
          state: 'QUEUED',
        });

        const completedJob = await pollJobUntilDone({
          jobId: accepted.jobId,
          accessToken,
          baseUrl: apiBaseUrl,
          fetchImpl,
          pollIntervalMs,
          signal: controller.signal,
          onStateChange: (job) => {
            setActiveJobInfo({
              jdVersionId: accepted.jdVersionId,
              jobId: accepted.jobId,
              state: job.state,
            });
          },
        });

        const result = completedJob.result;
        if (!result || !Array.isArray(result.requirements)) {
          throw new JobDescriptionApiError({
            status: 502,
            code: 'INVALID_RESPONSE',
            messageKey: 'jd.response.invalid',
            retryable: true,
          });
        }

        setExtractionResult(result);
        setActiveFilter('ALL');
        const firstHighlightable = result.requirements.find((r) => typeof r.startOffset === 'number');
        setSelectedReqId(
          firstHighlightable ? firstHighlightable.id : result.requirements[0]?.id || null
        );
        setSubmitState('succeeded');
        lastIdempotencyRef.current = { signature: null, key: null };
      } catch (err) {
        const feedback = mapApiErrorToFeedback(err);
        if (feedback.resetKey) {
          lastIdempotencyRef.current = { signature: null, key: null };
        }
        setApiFeedback(feedback);
        setSubmitState('error');
      } finally {
        inFlightRef.current = false;
      }
    },
    [
      accessToken,
      activeUiLang,
      apiBaseUrl,
      contentConfirmed,
      fetchImpl,
      isDemoPreview,
      jdText,
      jdt.feedback.authRequiredDetail,
      jdt.feedback.authRequiredTitle,
      mapApiErrorToFeedback,
      pollIntervalMs,
      preferences.feedbackLang,
      preferences.taskLang,
      sourceUrl,
    ]
  );

  const handleSubmit = (event) => {
    event.preventDefault();
    runExtraction();
  };

  const handleLoadSample = (sampleText, sampleUrl = '') => {
    setJdText(sampleText);
    setSourceUrl(sampleUrl);
    setContentConfirmed(true);
    setFieldErrors({});
    setApiFeedback(null);
  };

  const handleClearDemo = () => {
    setJdText('');
    setSourceUrl('');
    setContentConfirmed(false);
    setFieldErrors({});
    setExtractionResult(null);
    setSelectedReqId(null);
    setActiveJobInfo(null);
    setSubmitState('idle');
    setApiFeedback(null);
  };

  const isBusy = submitState === 'submitting' || submitState === 'polling';

  const statusPill = useMemo(() => {
    if (isBusy) {
      return {
        text: jdt.statusBadgeProcessing,
        classes: 'border-[#DCE3DF] bg-[#E8EFEB] text-[#285C57]',
        dot: 'bg-[#285C57]',
      };
    }
    if (extractionResult) {
      return {
        text: jdt.statusBadgeDraft,
        classes: 'border-[#DCE3DF] bg-[#FAFBF8] text-[#526763]',
        dot: 'bg-[#526763]',
      };
    }
    if (submitState === 'error') {
      return {
        text: jdt.statusBadgeError,
        classes: 'border-[#E8CACA] bg-[#FBF3F3] text-[#B34F4F]',
        dot: 'bg-[#B34F4F]',
      };
    }
    return {
      text: jdt.statusBadgeIdle,
      classes: 'border-[#DCE3DF] bg-[#FAFBF8] text-[#526763]',
      dot: 'bg-[#6B9188]',
    };
  }, [extractionResult, isBusy, jdt, submitState]);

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

        {/* Biểu ngữ chế độ xem thử DEV (?demo=1 — tắt hoàn toàn trên production build) */}
        {isDemoPreview && (
          <div
            role="status"
            data-testid="jd-demo-banner"
            className="flex flex-col gap-3 rounded-xl border border-[#C6A66B]/60 bg-[#FBF6EE] px-4 py-3 text-sm text-[#203432] sm:flex-row sm:items-center sm:justify-between"
          >
            <div className="flex min-w-0 items-start gap-2.5">
              <InfoCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#92601D]" />
              <div className="min-w-0">
                <p className="font-semibold text-[#92601D]">{jdt.demoBanner}</p>
                <p className="mt-0.5 text-[13px] text-[#526763]">{jdt.demoBannerHint}</p>
              </div>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <button
                type="button"
                data-testid="demo-load-t007"
                onClick={() =>
                  handleLoadSample(SAMPLE_JD_T007, 'https://careers.example.co.jp/jobs/backend-intern')
                }
                className="inline-flex min-h-[36px] cursor-pointer items-center rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3 py-1.5 text-xs font-medium text-[#285C57] transition-colors hover:bg-[#E8EFEB]"
              >
                {jdt.demoLoadSampleT007}
              </button>
              <button
                type="button"
                data-testid="demo-load-no-jlpt"
                onClick={() => handleLoadSample(SAMPLE_JD_NO_JLPT, '')}
                className="inline-flex min-h-[36px] cursor-pointer items-center rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3 py-1.5 text-xs font-medium text-[#203432] transition-colors hover:bg-[#E8EFEB]"
              >
                {jdt.demoLoadSampleNoJlpt}
              </button>
              {jdText.length > 0 && (
                <button
                  type="button"
                  data-testid="demo-clear-jd"
                  onClick={handleClearDemo}
                  className="inline-flex min-h-[36px] cursor-pointer items-center rounded-lg border border-transparent px-2.5 py-1.5 text-xs font-medium text-[#526763] hover:bg-[#E8EFEB]/60"
                >
                  {jdt.demoClearButton}
                </button>
              )}
            </div>
          </div>
        )}

        {/* Thông báo khi chưa có tài khoản xác minh ngoài chế độ DEV demo */}
        {!isDemoPreview && !accessToken && (
          <div
            role="note"
            data-testid="jd-guest-notice"
            className="flex items-start gap-2.5 rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] px-4 py-3 text-sm text-[#203432]"
          >
            <InfoCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#285C57]" />
            <div className="min-w-0">
              <p className="font-medium text-[#203432]">{jdt.guestAuthNoticeTitle}</p>
              <p className="mt-0.5 text-[13px] text-[#526763]">{jdt.guestAuthNoticeDetail}</p>
            </div>
          </div>
        )}

        {/* Tiêu đề trang & trạng thái Nháp */}
        <section className="flex flex-col gap-2.5 sm:flex-row sm:items-start sm:justify-between">
          <div className="min-w-0">
            <h1 className="text-2xl font-semibold tracking-tight text-[#203432] sm:text-[26px]">
              {jdt.pageTitle}
            </h1>
            <p className="mt-1 text-sm text-[#526763] sm:text-[15px]">{jdt.pageSubtitle}</p>
          </div>

          <span
            data-testid="jd-status-pill"
            className={`inline-flex w-fit shrink-0 items-center gap-2 rounded-full border px-3 py-1 text-xs font-medium sm:text-[13px] ${statusPill.classes}`}
          >
            <span className={`h-2 w-2 rounded-full ${statusPill.dot}`} aria-hidden="true" />
            <span>{statusPill.text}</span>
          </span>
        </section>

        {/* Thông báo phản hồi lỗi API / quyền / mục tiêu */}
        {apiFeedback && (
          <div
            role="alert"
            data-testid="jd-api-feedback"
            data-feedback-type={apiFeedback.type}
            className="flex flex-col gap-3 rounded-xl border border-[#E8CACA] bg-[#FBF3F3] px-4 py-3 text-sm text-[#203432] sm:flex-row sm:items-center sm:justify-between"
          >
            <div className="flex min-w-0 items-start gap-2.5">
              <XCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#B34F4F]" />
              <div className="min-w-0">
                <p className="font-semibold text-[#B34F4F]">{apiFeedback.title}</p>
                <p className="mt-0.5 text-[13px] text-[#526763]">{apiFeedback.detail}</p>
              </div>
            </div>

            <div className="flex shrink-0 flex-wrap items-center gap-2">
              {apiFeedback.type === 'targetIncomplete' && onNavigateToTarget && (
                <button
                  type="button"
                  data-testid="jd-goto-target-btn"
                  onClick={onNavigateToTarget}
                  className="inline-flex min-h-[40px] cursor-pointer items-center rounded-lg bg-[#285C57] px-3.5 py-1.5 text-xs font-medium text-white hover:bg-[#204A46]"
                >
                  {jdt.feedback.goToTargetButton}
                </button>
              )}
              {apiFeedback.retryable && (
                <button
                  type="button"
                  data-testid="jd-retry-btn"
                  disabled={isBusy}
                  onClick={() => runExtraction({ forceNewIdempotencyKey: Boolean(apiFeedback.resetKey) })}
                  className="inline-flex min-h-[40px] cursor-pointer items-center gap-1.5 rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3.5 py-1.5 text-xs font-medium text-[#285C57] hover:bg-[#E8EFEB] disabled:opacity-60"
                >
                  <RefreshIcon className="h-3.5 w-3.5" />
                  <span>{jdt.feedback.retryButton}</span>
                </button>
              )}
            </div>
          </div>
        )}

        {/* Bố cục chính: Split-pane 2 cột trên Desktop (>= lg), 1 cột trên Mobile */}
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2 lg:items-start lg:gap-5">
          {/* Cột trái: Biểu mẫu dán JD + Trình xem nguyên văn có tô sáng */}
          <div className="min-w-0 space-y-4">
            <form
              onSubmit={handleSubmit}
              noValidate
              className="rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4 sm:p-5"
            >
              <div className="flex flex-wrap items-baseline justify-between gap-2">
                <label
                  htmlFor="jd-source-textarea"
                  className="text-base font-semibold text-[#203432]"
                >
                  {jdt.sourceCardTitle}
                </label>
                <span
                  data-testid="jd-char-counter"
                  className={`font-mono text-xs ${
                    codePointLength > JD_MAX_LENGTH ? 'font-semibold text-[#B34F4F]' : 'text-[#526763]'
                  }`}
                >
                  {jdt.charCounter(codePointLength, JD_MAX_LENGTH)}
                </span>
              </div>

              <textarea
                id="jd-source-textarea"
                data-testid="jd-textarea"
                rows={7}
                value={jdText}
                onChange={(e) => {
                  setJdText(e.target.value);
                  if (fieldErrors.text) {
                    setFieldErrors((prev) => ({ ...prev, text: undefined }));
                  }
                }}
                placeholder={jdt.jdPlaceholder}
                aria-invalid={Boolean(fieldErrors.text)}
                aria-describedby={fieldErrors.text ? 'jd-text-error' : undefined}
                className={`mt-2.5 w-full resize-y rounded-[10px] border bg-white px-3.5 py-3 text-sm leading-relaxed text-[#203432] placeholder:text-[#6B9188] focus:outline-none focus:ring-2 focus:ring-[#285C57]/25 sm:text-[15px] ${
                  fieldErrors.text
                    ? 'border-[#B34F4F] focus:border-[#B34F4F]'
                    : 'border-[#DCE3DF] focus:border-[#285C57]'
                }`}
              />
              {fieldErrors.text && (
                <p
                  id="jd-text-error"
                  data-testid="jd-text-error"
                  role="alert"
                  className="mt-1.5 flex items-center gap-1.5 text-xs font-medium text-[#B34F4F]"
                >
                  <XCircleIcon className="h-3.5 w-3.5 shrink-0" />
                  <span>{jdt.validation[fieldErrors.text]}</span>
                </p>
              )}

              {/* Liên kết tham chiếu HTTPS (tùy chọn) */}
              <div className="mt-4">
                <label
                  htmlFor="jd-source-url"
                  className="block text-sm font-medium text-[#203432]"
                >
                  {jdt.sourceUrlLabel}
                </label>
                <input
                  id="jd-source-url"
                  data-testid="jd-source-url"
                  type="url"
                  inputMode="url"
                  value={sourceUrl}
                  onChange={(e) => {
                    setSourceUrl(e.target.value);
                    if (fieldErrors.sourceUrl) {
                      setFieldErrors((prev) => ({ ...prev, sourceUrl: undefined }));
                    }
                  }}
                  placeholder={jdt.sourceUrlPlaceholder}
                  aria-invalid={Boolean(fieldErrors.sourceUrl)}
                  aria-describedby={fieldErrors.sourceUrl ? 'jd-url-error' : 'jd-url-hint'}
                  className={`mt-1.5 min-h-[44px] w-full rounded-[10px] border bg-white px-3.5 py-2 text-sm text-[#203432] placeholder:text-[#6B9188] focus:outline-none focus:ring-2 focus:ring-[#285C57]/25 ${
                    fieldErrors.sourceUrl
                      ? 'border-[#B34F4F] focus:border-[#B34F4F]'
                      : 'border-[#DCE3DF] focus:border-[#285C57]'
                  }`}
                />
                {fieldErrors.sourceUrl ? (
                  <p
                    id="jd-url-error"
                    data-testid="jd-url-error"
                    role="alert"
                    className="mt-1.5 flex items-center gap-1.5 text-xs font-medium text-[#B34F4F]"
                  >
                    <XCircleIcon className="h-3.5 w-3.5 shrink-0" />
                    <span>{jdt.validation[fieldErrors.sourceUrl]}</span>
                  </p>
                ) : (
                  <p id="jd-url-hint" className="mt-1 text-xs text-[#526763]">
                    {jdt.sourceUrlHint}
                  </p>
                )}
              </div>

              {/* Xác nhận quyền cung cấp / sử dụng nội dung JD (BR-006 / BR-018) */}
              <div className="mt-4 border-t border-[#DCE3DF] pt-4">
                <label
                  htmlFor="jd-permission-checkbox"
                  className="flex min-h-[44px] cursor-pointer items-start gap-3 text-sm text-[#203432]"
                >
                  <input
                    id="jd-permission-checkbox"
                    data-testid="jd-permission-checkbox"
                    type="checkbox"
                    checked={contentConfirmed}
                    onChange={(e) => {
                      setContentConfirmed(e.target.checked);
                      if (fieldErrors.contentConfirmed) {
                        setFieldErrors((prev) => ({ ...prev, contentConfirmed: undefined }));
                      }
                    }}
                    className="mt-0.5 h-5 w-5 shrink-0 cursor-pointer rounded border-[#DCE3DF] accent-[#285C57]"
                  />
                  <span className="leading-snug">{jdt.permissionLabel}</span>
                </label>
                {fieldErrors.contentConfirmed && (
                  <p
                    data-testid="jd-permission-error"
                    role="alert"
                    className="mt-1 flex items-center gap-1.5 text-xs font-medium text-[#B34F4F]"
                  >
                    <XCircleIcon className="h-3.5 w-3.5 shrink-0" />
                    <span>{jdt.validation[fieldErrors.contentConfirmed]}</span>
                  </p>
                )}

                <button
                  type="submit"
                  data-testid="jd-submit-btn"
                  disabled={isBusy}
                  className="mt-3 inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center gap-2 rounded-[10px] bg-[#285C57] px-4 py-2.5 text-sm font-medium text-white transition-colors hover:bg-[#204A46] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] disabled:cursor-not-allowed disabled:opacity-65 sm:text-[15px]"
                >
                  {isBusy && <SpinnerIcon className="h-4 w-4 animate-spin" />}
                  <span>
                    {submitState === 'submitting'
                      ? jdt.submittingButton
                      : submitState === 'polling'
                        ? jdt.pollingButton
                        : jdt.submitButton}
                  </span>
                </button>
              </div>
            </form>

            {/* Trình xem JD nguyên văn có tô sáng chính xác đoạn trích [startOffset, endOffset) */}
            {extractionResult && (
              <section
                aria-label={jdt.verbatimViewerTitle}
                data-testid="jd-verbatim-viewer"
                className="rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4 sm:p-5"
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <h2 className="text-base font-semibold text-[#203432]">
                    {jdt.verbatimViewerTitle}
                  </h2>
                  <span className="text-xs font-medium text-[#526763]">
                    {selectedRequirement && typeof selectedRequirement.startOffset === 'number'
                      ? jdt.verbatimSelectedBadge
                      : jdt.verbatimNoQuoteBadge}
                  </span>
                </div>
                <div
                  data-testid="jd-verbatim-text"
                  className="mt-3 max-h-[320px] overflow-y-auto rounded-[10px] border border-[#DCE3DF] bg-[#F2F3EF]/60 p-3.5 text-sm leading-relaxed whitespace-pre-wrap break-words [overflow-wrap:anywhere] text-[#203432]"
                >
                  {renderVerbatimWithHighlight(extractionResult.originalText, selectedRequirement)}
                </div>
              </section>
            )}
          </div>

          {/* Cột phải: Danh sách yêu cầu trích xuất dạng Nháp */}
          <section
            aria-label={jdt.resultsCardTitle}
            data-testid="jd-results-panel"
            className="min-w-0 rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4 sm:p-5"
          >
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-base font-semibold text-[#203432] sm:text-[18px]">
                {jdt.resultsCardTitle}
              </h2>
            </div>

            {/* Trạng thái đang xử lý sau HTTP 202 Accepted */}
            {isBusy && (
              <div
                role="status"
                aria-live="polite"
                data-testid="jd-processing-banner"
                className="mt-3 flex items-start gap-2.5 rounded-xl border border-[#DCE3DF] bg-[#E8EFEB] px-4 py-3 text-sm text-[#203432]"
              >
                <SpinnerIcon className="mt-0.5 h-4 w-4 shrink-0 animate-spin text-[#285C57]" />
                <div className="min-w-0">
                  <p className="font-semibold text-[#203432]">{jdt.processingTitle}</p>
                  <p className="mt-0.5 text-[13px] text-[#526763]">
                    {jdt.processingDetail(activeJobInfo?.state || 'QUEUED')}
                  </p>
                </div>
              </div>
            )}

            {/* Thanh lọc phân loại có cả biểu tượng/chữ lẫn bộ đếm */}
            {extractionResult && (
              <div
                role="group"
                aria-label={jdt.resultsCardTitle}
                className="mt-3 flex flex-wrap gap-2"
              >
                {[
                  { id: 'ALL', label: jdt.filterAll(categoryCounts.ALL) },
                  { id: 'MUST', label: jdt.filterMust(categoryCounts.MUST) },
                  { id: 'PREFERRED', label: jdt.filterPreferred(categoryCounts.PREFERRED) },
                  { id: 'UNCLEAR', label: jdt.filterUnclear(categoryCounts.UNCLEAR) },
                ].map((chip) => {
                  const active = activeFilter === chip.id;
                  return (
                    <button
                      key={chip.id}
                      type="button"
                      data-testid={`jd-filter-${chip.id.toLowerCase()}`}
                      aria-pressed={active}
                      onClick={() => setActiveFilter(chip.id)}
                      className={`inline-flex min-h-[36px] cursor-pointer items-center rounded-full border px-3 py-1 text-xs font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] ${
                        active
                          ? 'border-[#285C57] bg-[#E8EFEB] text-[#285C57]'
                          : 'border-[#DCE3DF] bg-[#F2F3EF] text-[#526763] hover:text-[#203432]'
                      }`}
                    >
                      {chip.label}
                    </button>
                  );
                })}
              </div>
            )}

            {/* Trạng thái trống ban đầu */}
            {!isBusy && !extractionResult && (
              <div
                data-testid="jd-empty-state"
                className="mt-4 rounded-xl border border-dashed border-[#DCE3DF] bg-[#F2F3EF]/50 px-4 py-8 text-center"
              >
                <p className="text-sm font-semibold text-[#203432]">{jdt.resultsEmptyTitle}</p>
                <p className="mt-1.5 text-[13px] leading-relaxed text-[#526763]">
                  {jdt.resultsEmptyDetail}
                </p>
              </div>
            )}

            {/* Danh sách thẻ yêu cầu nháp */}
            {extractionResult && (
              <div className="mt-3.5 space-y-2.5" data-testid="jd-requirements-list">
                {filteredRequirements.length === 0 ? (
                  <p className="rounded-lg border border-[#DCE3DF] bg-[#F2F3EF]/40 px-4 py-4 text-center text-sm text-[#526763]">
                    {jdt.filterEmptyNote}
                  </p>
                ) : (
                  filteredRequirements.map((req) => {
                    const isSelected = req.id === selectedReqId;
                    const hasQuote = typeof req.quote === 'string' && req.quote.length > 0;
                    return (
                      <button
                        key={req.id}
                        type="button"
                        data-testid="jd-requirement-card"
                        data-category={req.category}
                        data-skill-code={req.skillCode || ''}
                        data-start={req.startOffset ?? ''}
                        data-end={req.endOffset ?? ''}
                        aria-pressed={isSelected}
                        onClick={() => setSelectedReqId(req.id)}
                        className={`block w-full min-h-[44px] cursor-pointer rounded-xl border p-3.5 text-left transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] ${
                          isSelected
                            ? 'border-[#285C57] bg-[#E8EFEB]/80'
                            : 'border-[#DCE3DF] bg-white hover:border-[#6B9188]'
                        }`}
                      >
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <CategoryBadge category={req.category} labels={jdt.categoryLabel} />
                          {isSelected && hasQuote && (
                            <span
                              data-testid="jd-highlighting-indicator"
                              className="inline-flex items-center gap-1.5 text-xs font-medium text-[#285C57]"
                            >
                              <span className="h-1.5 w-1.5 rounded-full bg-[#285C57]" aria-hidden="true" />
                              <span>{jdt.highlightingTag}</span>
                            </span>
                          )}
                        </div>

                        <p className="mt-2 text-sm font-semibold leading-snug text-[#203432] sm:text-[15px]">
                          {req.text ?? req.criterion}
                        </p>

                        {hasQuote ? (
                          <p
                            data-testid="jd-requirement-quote"
                            className="mt-1.5 break-words [overflow-wrap:anywhere] text-[13px] leading-relaxed text-[#526763]"
                          >
                            「{req.quote}」
                          </p>
                        ) : (
                          <p
                            data-testid="jd-requirement-no-quote"
                            className="mt-1.5 text-[13px] italic text-[#526763]"
                          >
                            {jdt.noSourceQuoteNote}
                          </p>
                        )}
                      </button>
                    );
                  })
                )}
              </div>
            )}

            {/* Ghi chú phạm vi Nháp (chưa sửa / chưa duyệt — dành cho T008–T009) */}
            <p className="mt-4 border-t border-[#DCE3DF] pt-3 text-xs leading-relaxed text-[#526763]">
              {jdt.draftFooterNote}
            </p>
          </section>
        </div>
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

      <PreferencesDialog
        isOpen={isSettingsOpen}
        onClose={() => setIsSettingsOpen(false)}
        triggerRef={settingsButtonRef}
      />
    </div>
  );
}
