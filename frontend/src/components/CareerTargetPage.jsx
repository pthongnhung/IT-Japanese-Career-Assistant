import { useCallback, useEffect, useId, useMemo, useRef, useState } from 'react';
import {
  CAREER_LEVELS,
  GOAL_MAX_LENGTH,
  JAPANESE_LEVELS,
  countGoalCodePoints,
  getGoalExamples,
  getJapaneseLevelLabel,
  getLevelLabel,
  getRoleLabel,
  normalizeGoal,
  validateCareerTargetDraft,
} from '../constants/careerTarget.js';
import { usePreferences } from '../hooks/usePreferences.js';
import {
  CareerTargetApiError,
  buildTargetRequestSignature,
  generateTargetIdempotencyKey,
  saveCareerTarget,
} from '../services/careerTargetApi.js';
import Header from './Header.jsx';
import {
  AlertTriangleIcon,
  CheckCircleIcon,
  CheckIcon,
  CloseIcon,
  InfoCircleIcon,
  SpinnerIcon,
  XCircleIcon,
} from './Icons.jsx';
import PreferencesDialog from './PreferencesDialog.jsx';
import RoleCombobox from './RoleCombobox.jsx';

const EMPTY_DRAFT = Object.freeze({
  roleCode: '',
  level: '',
  japaneseLevel: '',
  goal: '',
});

function getFieldErrorText(field, errorCode, validationLabels) {
  if (!errorCode) {
    return null;
  }
  if (field === 'roleCode') {
    return validationLabels.roleRequired;
  }
  if (field === 'level') {
    return validationLabels.levelRequired;
  }
  if (field === 'japaneseLevel') {
    return validationLabels.japaneseLevelRequired;
  }
  if (field === 'goal') {
    if (errorCode === 'TOO_SHORT') {
      return validationLabels.goalTooShort;
    }
    if (errorCode === 'TOO_LONG') {
      return validationLabels.goalTooLong;
    }
    return validationLabels.goalRequired;
  }
  return null;
}

/**
 * Trang “Mục tiêu ứng tuyển” 2 bước (T005C — FR-PRO-001, UC-005, UX-02, I18N-04, BR-005, BR-030).
 *
 * - Kế thừa Header (logo IJCA, đổi VI/JA, nút bánh răng T004) và Design System Pine Teal & Warm Stone.
 * - Dùng chung thanh tiến trình hai đoạn ngang ở cả Bước 1/2 và Bước 2/2 (không dịch chuyển vị trí/chiều rộng).
 * - Tối ưu laptop 1366×650 & 1280×620 (cân 2 hàng cho nhóm tiếng Nhật, không để riêng N1 một dòng)
 *   và Mobile 360px/390px/430px (một cột, vùng chạm >= 44×44px, không tràn ngang).
 * - Tách bạch chế độ xem thử Vite DEV (isDemoPreview) với luồng lưu thật (authSession từ T029 hoặc mock kiểm thử):
 *   bản thử KHÔNG gửi PUT thật, KHÔNG giả đăng nhập, KHÔNG ghi mục tiêu vào localStorage/URL/log.
 */
export default function CareerTargetPage({
  isDemoPreview = false,
  authSession = null,
  onSkipToManualProfile = null,
  onSavedNavigateToAiSelection = null,
  fetchImpl = undefined,
}) {
  const {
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

  const ct = t.careerTarget;

  // Lần đầu truy cập để trống 4 trường (không chọn sẵn đáp án minh họa)
  const [step, setStep] = useState(1);
  const [draft, setDraft] = useState(() => ({ ...EMPTY_DRAFT }));
  const [fieldErrors, setFieldErrors] = useState({});
  const [showExamples, setShowExamples] = useState(false);
  const [skippedNotice, setSkippedNotice] = useState(false);
  const [isSettingsOpen, setIsSettingsOpen] = useState(false);

  // Trạng thái lưu bước 2
  const [isSaving, setIsSaving] = useState(false);
  const [saveFeedback, setSaveFeedback] = useState(null);
  const [savedReceipt, setSavedReceipt] = useState(null);
  const [sessionVersion, setSessionVersion] = useState(() => ({
    isCreate: authSession?.isCreate ?? false,
    etag: authSession?.etag ?? null,
  }));

  const settingsButtonRef = useRef(null);
  const roleTriggerRef = useRef(null);
  const levelGroupRef = useRef(null);
  const jpGroupRef = useRef(null);
  const goalTextareaRef = useRef(null);
  const isSubmittingRef = useRef(false);
  // Giữ cùng Idempotency-Key khi thử lại cùng yêu cầu chưa rõ kết quả; đổi khóa khi đổi nội dung hoặc ETag
  const pendingIdempotencyRef = useRef({ signature: null, key: null });

  const roleInputId = useId();
  const roleErrorId = useId();
  const levelLabelId = useId();
  const levelErrorId = useId();
  const jpLabelId = useId();
  const jpHintId = useId();
  const jpErrorId = useId();
  const goalInputId = useId();
  const goalErrorId = useId();

  useEffect(() => {
    setSessionVersion({
      isCreate: authSession?.isCreate ?? false,
      etag: authSession?.etag ?? null,
    });
  }, [authSession?.isCreate, authSession?.etag]);

  // Đồng bộ tiêu đề tab trình duyệt theo ngôn ngữ đang chọn cho trang mục tiêu
  useEffect(() => {
    if (ct?.documentTitle) {
      document.title = ct.documentTitle;
    }
  }, [ct]);

  const trimmedGoalCount = useMemo(() => countGoalCodePoints(draft.goal), [draft.goal]);
  const levelExamples = useMemo(
    () => getGoalExamples(draft.level, activeUiLang),
    [draft.level, activeUiLang]
  );

  // Chia nhóm cấp độ (3 + 2) và trình độ tiếng Nhật (3 + 3) thành 2 hàng cân đối để tránh Senior/N1 rơi lẻ 1 dòng
  const levelRows = useMemo(
    () => [CAREER_LEVELS.slice(0, 3), CAREER_LEVELS.slice(3, 5)],
    []
  );
  const japaneseRows = useMemo(
    () => [JAPANESE_LEVELS.slice(0, 3), JAPANESE_LEVELS.slice(3, 6)],
    []
  );

  const clearFieldError = useCallback((field) => {
    setFieldErrors((prev) => {
      if (!prev[field]) {
        return prev;
      }
      const next = { ...prev };
      delete next[field];
      return next;
    });
  }, []);

  const focusFirstInvalidField = useCallback((errors) => {
    if (errors.roleCode) {
      roleTriggerRef.current?.focus();
      return;
    }
    if (errors.level) {
      levelGroupRef.current?.querySelector('button')?.focus();
      return;
    }
    if (errors.japaneseLevel) {
      jpGroupRef.current?.querySelector('button')?.focus();
      return;
    }
    if (errors.goal) {
      goalTextareaRef.current?.focus();
    }
  }, []);

  const handleGoToReview = (event) => {
    event.preventDefault();
    setSkippedNotice(false);
    setSaveFeedback(null);

    const check = validateCareerTargetDraft(draft);
    if (!check.isValid) {
      setFieldErrors(check.errors);
      focusFirstInvalidField(check.errors);
      return;
    }

    setFieldErrors({});
    setStep(2);
  };

  const handleBackToEdit = () => {
    if (isSaving) {
      return;
    }
    setSaveFeedback(null);
    setStep(1);
  };

  const handleSkip = () => {
    if (typeof onSkipToManualProfile === 'function') {
      onSkipToManualProfile();
      return;
    }
    // Không gửi dữ liệu thiếu lên máy chủ và không mở đánh giá cá nhân hóa AI
    setFieldErrors({});
    setSaveFeedback(null);
    setSkippedNotice(true);
  };

  const handleInsertExampleIfEmpty = (exampleText) => {
    // Tuyệt đối không ghi đè nội dung người dùng đang nhập
    if (normalizeGoal(draft.goal).length > 0) {
      return;
    }
    setDraft((prev) => ({ ...prev, goal: exampleText }));
    clearFieldError('goal');
    goalTextareaRef.current?.focus();
  };

  const handleConfirmSave = async () => {
    if (isSubmittingRef.current) {
      return;
    }

    const check = validateCareerTargetDraft(draft);
    if (!check.isValid) {
      setFieldErrors(check.errors);
      setStep(1);
      window.setTimeout(() => focusFirstInvalidField(check.errors), 0);
      return;
    }

    // Chế độ xem thử Vite DEV: KHÔNG gửi PUT thật, KHÔNG giả đăng nhập, KHÔNG ghi localStorage
    if (isDemoPreview) {
      setSaveFeedback({ type: 'DEMO_BLOCKED' });
      return;
    }

    // Chưa có phiên tài khoản đã xác minh (chờ T029): không gọi PUT trái phép, không lưu giả
    if (!authSession?.accessToken) {
      setSaveFeedback({ type: 'UNAUTHORIZED' });
      return;
    }

    isSubmittingRef.current = true;
    setIsSaving(true);
    setSaveFeedback(null);

    const signature = buildTargetRequestSignature({
      target: draft,
      isCreate: sessionVersion.isCreate,
      etag: sessionVersion.etag,
    });

    let idempotencyKey;
    if (
      pendingIdempotencyRef.current.signature === signature &&
      pendingIdempotencyRef.current.key
    ) {
      idempotencyKey = pendingIdempotencyRef.current.key;
    } else {
      idempotencyKey = generateTargetIdempotencyKey();
      pendingIdempotencyRef.current = { signature, key: idempotencyKey };
    }

    try {
      const response = await saveCareerTarget({
        target: draft,
        isCreate: sessionVersion.isCreate,
        etag: sessionVersion.etag,
        idempotencyKey,
        accessToken: authSession.accessToken,
        baseUrl: authSession.baseUrl,
        fetchImpl,
      });

      // Thành công thực sự (200 kèm targetId & revision hợp lệ) -> dọn khóa chờ và cập nhật ETag
      pendingIdempotencyRef.current = { signature: null, key: null };
      setSessionVersion({ isCreate: false, etag: response.etag });
      setSavedReceipt(response);
      setSaveFeedback({ type: 'SUCCESS', receipt: response });

      if (typeof onSavedNavigateToAiSelection === 'function') {
        onSavedNavigateToAiSelection(response);
      }
    } catch (err) {
      if (err instanceof CareerTargetApiError) {
        if (err.isValidationError) {
          pendingIdempotencyRef.current = { signature: null, key: null };
          const serverErrors = {};
          for (const field of err.fields) {
            if (field === 'roleCode') serverErrors.roleCode = 'REQUIRED';
            if (field === 'level') serverErrors.level = 'REQUIRED';
            if (field === 'japaneseLevel') serverErrors.japaneseLevel = 'REQUIRED';
            if (field === 'goal') {
              const len = countGoalCodePoints(draft.goal);
              serverErrors.goal =
                len === 0 ? 'REQUIRED' : len < 5 ? 'TOO_SHORT' : len > 500 ? 'TOO_LONG' : 'REQUIRED';
            }
          }
          setFieldErrors(serverErrors);
          setSaveFeedback({ type: 'VALIDATION', fields: err.fields });
        } else if (err.isVersionConflict) {
          pendingIdempotencyRef.current = { signature: null, key: null };
          setSaveFeedback({
            type: 'CONFLICT_412',
            currentServerTarget: authSession?.currentServerTarget || null,
          });
        } else if (err.isIdempotencyConflict) {
          pendingIdempotencyRef.current = { signature: null, key: null };
          setSaveFeedback({ type: 'CONFLICT_409' });
        } else if (err.isUnauthorized) {
          pendingIdempotencyRef.current = { signature: null, key: null };
          setSaveFeedback({ type: 'UNAUTHORIZED' });
        } else if (err.isForbidden) {
          pendingIdempotencyRef.current = { signature: null, key: null };
          setSaveFeedback({ type: 'FORBIDDEN' });
        } else if (err.isNotFound) {
          pendingIdempotencyRef.current = { signature: null, key: null };
          setSaveFeedback({ type: 'NOT_FOUND' });
        } else if (err.isNetworkError) {
          // Giữ nguyên pendingIdempotencyRef để bấm Thử lại giữ đúng Idempotency-Key
          setSaveFeedback({ type: 'NETWORK', retryable: true });
        } else {
          // Lỗi 5xx / phản hồi không chắc chắn -> giữ nguyên khóa để thử lại an toàn
          setSaveFeedback({ type: 'SERVER', retryable: true });
        }
      } else {
        setSaveFeedback({ type: 'SERVER', retryable: true });
      }
    } finally {
      isSubmittingRef.current = false;
      setIsSaving(false);
    }
  };

  const roleErrorText = getFieldErrorText('roleCode', fieldErrors.roleCode, ct.validation);
  const levelErrorText = getFieldErrorText('level', fieldErrors.level, ct.validation);
  const jpErrorText = getFieldErrorText('japaneseLevel', fieldErrors.japaneseLevel, ct.validation);
  const goalErrorText = getFieldErrorText('goal', fieldErrors.goal, ct.validation);

  const goalIsEmpty = normalizeGoal(draft.goal).length === 0;
  const aiSelectionReady = typeof onSavedNavigateToAiSelection === 'function';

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

      <main className="mx-auto max-w-[1120px] px-4 py-3.5 sm:px-6 sm:py-3.5">
        <div className="mx-auto max-w-[780px] space-y-2.5">
          {/* Cảnh báo lỗi tải gói ngôn ngữ từ Header (TC-020) */}
          {languageError && (
            <div
              role="alert"
              data-testid="language-load-error"
              className="flex flex-wrap items-center justify-between gap-2.5 rounded-xl border border-[#E8CACA] bg-[#FBF3F3] px-4 py-2.5 text-sm text-[#203432]"
            >
              <div className="flex min-w-0 items-start gap-2">
                <XCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#B34F4F]" />
                <div className="min-w-0">
                  <p className="font-medium text-[#B34F4F]">{t.preferences.languageLoadErrorTitle}</p>
                  <p className="mt-0.5 text-xs text-[#526763]">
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

          {/* Nhãn chế độ xem thử chỉ bật tường minh trong Vite DEV (?demo=1) */}
          {isDemoPreview && (
            <div
              role="status"
              data-testid="demo-preview-banner"
              className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-[#E6D5B8] bg-[#FBF6EE] px-3.5 py-2 text-xs text-[#92601D]"
            >
              <span className="flex items-center gap-2 font-medium">
                <InfoCircleIcon className="h-4 w-4 shrink-0" />
                <span>{ct.demoBanner}</span>
              </span>
              <span className="text-[#526763]">{ct.demoBannerHint}</span>
            </div>
          )}

          {/* Thẻ chính cho cả Bước 1/2 và Bước 2/2 */}
          <section
            data-testid="career-target-card"
            className="rounded-[14px] border border-[#DCE3DF] bg-[#FAFBF8] px-4 py-4 sm:px-6 sm:py-4"
          >
            {/* Thanh tiến trình 2 đoạn ngang đồng nhất vị trí & chiều rộng ở cả hai bước */}
            <div
              aria-label={ct.progressAriaLabel}
              data-testid="career-target-progress"
              className="space-y-1.5"
            >
              <span
                data-testid="career-target-step-label"
                className="block text-xs font-medium text-[#526763]"
              >
                {step === 1 ? ct.step1Label : ct.step2Label}
              </span>
              <div className="grid w-full grid-cols-2 gap-2">
                <span
                  data-testid="progress-segment-1"
                  data-active="true"
                  className="h-1 rounded-full bg-[#285C57]"
                />
                <span
                  data-testid="progress-segment-2"
                  data-active={step === 2 ? 'true' : 'false'}
                  className={`h-1 rounded-full ${
                    step === 2 ? 'bg-[#285C57]' : 'bg-[#DCE3DF]'
                  }`}
                />
              </div>
            </div>

            {step === 1 ? (
              <form
                onSubmit={handleGoToReview}
                noValidate
                data-testid="career-target-step1-form"
                className="mt-3 space-y-3"
              >
                <div>
                  <h1 className="text-xl font-semibold tracking-tight text-[#203432] sm:text-[22px]">
                    {ct.formTitle}
                  </h1>
                  <p className="mt-0.5 text-[13px] text-[#526763] sm:text-sm">{ct.formSubtitle}</p>
                </div>

                {skippedNotice && (
                  <div
                    role="status"
                    data-testid="skip-notice"
                    className="flex flex-wrap items-start justify-between gap-2 rounded-xl border border-[#DCE3DF] bg-[#F2F3EF] px-3.5 py-2.5 text-xs text-[#203432]"
                  >
                    <div className="flex min-w-0 items-start gap-2">
                      <InfoCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#285C57]" />
                      <div className="min-w-0">
                        <p className="font-medium text-[#203432]">{ct.skipNoticeTitle}</p>
                        <p className="mt-0.5 text-[#526763]">{ct.skipNoticeDetail}</p>
                      </div>
                    </div>
                    <div className="flex flex-wrap items-center gap-2">
                      <button
                        type="button"
                        data-testid="skip-go-to-profile-btn"
                        onClick={() => {
                          if (typeof onSkipToManualProfile === 'function') {
                            onSkipToManualProfile();
                            return;
                          }
                          if (typeof window !== 'undefined') {
                            window.location.assign(isDemoPreview ? '/profile?demo=1' : '/profile');
                          }
                        }}
                        className="inline-flex min-h-[36px] shrink-0 cursor-pointer items-center rounded-lg bg-[#285C57] px-3 text-xs font-medium text-white hover:bg-[#204A46]"
                      >
                        {ct.skipGoToProfileButton}
                      </button>
                      <button
                        type="button"
                        onClick={() => setSkippedNotice(false)}
                        className="inline-flex min-h-[36px] shrink-0 cursor-pointer items-center rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3 text-xs font-medium text-[#285C57] hover:bg-[#E8EFEB]"
                      >
                        {ct.resumeTargetButton}
                      </button>
                    </div>
                  </div>
                )}

                {/* Trường 1: Vị trí ứng tuyển (roleCode — toàn chiều ngang thẻ) */}
                <div className="space-y-1">
                  <label
                    htmlFor={roleInputId}
                    className="block text-[13px] font-medium text-[#203432] sm:text-sm"
                  >
                    {ct.roleLabel} <span className="text-[#B34F4F]" aria-hidden="true">*</span>
                  </label>
                  <RoleCombobox
                    id={roleInputId}
                    value={draft.roleCode}
                    lang={activeUiLang}
                    labels={ct}
                    errorId={roleErrorId}
                    hasError={Boolean(roleErrorText)}
                    triggerRef={roleTriggerRef}
                    onChange={(nextRoleCode) => {
                      setDraft((prev) => ({ ...prev, roleCode: nextRoleCode }));
                      clearFieldError('roleCode');
                      setSkippedNotice(false);
                    }}
                  />
                  {roleErrorText && (
                    <p
                      id={roleErrorId}
                      role="alert"
                      data-testid="error-roleCode"
                      className="flex items-center gap-1.5 text-xs font-medium text-[#B34F4F]"
                    >
                      <AlertTriangleIcon className="h-3.5 w-3.5 shrink-0" />
                      <span>{roleErrorText}</span>
                    </p>
                  )}
                </div>

                {/* Trường 2 & 3: Cấp độ ứng tuyển & Trình độ tiếng Nhật cạnh nhau trên laptop */}
                <div className="grid grid-cols-1 gap-3 md:grid-cols-[minmax(0,1fr)_minmax(0,1.18fr)] md:gap-4">
                  {/* Trường 2: Cấp độ ứng tuyển (level) */}
                  <div className="min-w-0 space-y-1.5">
                    <span
                      id={levelLabelId}
                      className="block text-[13px] font-medium text-[#203432] sm:text-sm"
                    >
                      {ct.levelLabel} <span className="text-[#B34F4F]" aria-hidden="true">*</span>
                    </span>
                    <div
                      ref={levelGroupRef}
                      role="radiogroup"
                      aria-labelledby={levelLabelId}
                      aria-invalid={levelErrorText ? 'true' : 'false'}
                      aria-describedby={levelErrorText ? levelErrorId : undefined}
                      className="space-y-1.5"
                    >
                      {levelRows.map((row, rowIndex) => (
                        <div key={rowIndex} className="flex flex-wrap gap-1.5">
                          {row.map((item) => {
                            const isSelected = draft.level === item.code;
                            const label = activeUiLang === 'ja' ? item.labelJa : item.labelVi;
                            return (
                              <button
                                key={item.code}
                                type="button"
                                role="radio"
                                aria-checked={isSelected}
                                data-testid={`level-option-${item.code}`}
                                onClick={() => {
                                  setDraft((prev) => ({ ...prev, level: item.code }));
                                  clearFieldError('level');
                                  setSkippedNotice(false);
                                }}
                                className={`inline-flex min-h-[44px] min-w-[44px] cursor-pointer items-center justify-center gap-1.5 rounded-full border px-3.5 text-[13px] font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] sm:min-h-[36px] sm:px-3 ${
                                  isSelected
                                    ? 'border-[#285C57] bg-[#E8EFEB] text-[#285C57]'
                                    : 'border-[#DCE3DF] bg-[#FAFBF8] text-[#203432] hover:border-[#6B9188]'
                                }`}
                              >
                                {isSelected && (
                                  <CheckIcon className="h-3.5 w-3.5 shrink-0 text-[#285C57]" />
                                )}
                                <span>{label}</span>
                              </button>
                            );
                          })}
                        </div>
                      ))}
                    </div>
                    {levelErrorText && (
                      <p
                        id={levelErrorId}
                        role="alert"
                        data-testid="error-level"
                        className="flex items-center gap-1.5 text-xs font-medium text-[#B34F4F]"
                      >
                        <AlertTriangleIcon className="h-3.5 w-3.5 shrink-0" />
                        <span>{levelErrorText}</span>
                      </p>
                    )}
                  </div>

                  {/* Trường 3: Trình độ tiếng Nhật tự đánh giá (japaneseLevel — 2 hàng cân đối 3 + 3 trên laptop) */}
                  <div className="min-w-0 space-y-1.5">
                    <span
                      id={jpLabelId}
                      className="block text-[13px] font-medium text-[#203432] sm:text-sm"
                    >
                      {ct.japaneseLevelLabel}{' '}
                      <span className="text-[#B34F4F]" aria-hidden="true">*</span>
                    </span>
                    <div
                      ref={jpGroupRef}
                      role="radiogroup"
                      aria-labelledby={jpLabelId}
                      aria-invalid={jpErrorText ? 'true' : 'false'}
                      aria-describedby={jpErrorText ? `${jpHintId} ${jpErrorId}` : jpHintId}
                      className="space-y-1.5"
                    >
                      {japaneseRows.map((row, rowIndex) => (
                        <div key={rowIndex} className="flex flex-wrap gap-1.5">
                          {row.map((item) => {
                            const isSelected = draft.japaneseLevel === item.code;
                            const label = activeUiLang === 'ja' ? item.labelJa : item.labelVi;
                            return (
                              <button
                                key={item.code}
                                type="button"
                                role="radio"
                                aria-checked={isSelected}
                                data-testid={`jp-option-${item.code}`}
                                onClick={() => {
                                  setDraft((prev) => ({ ...prev, japaneseLevel: item.code }));
                                  clearFieldError('japaneseLevel');
                                  setSkippedNotice(false);
                                }}
                                className={`inline-flex min-h-[44px] min-w-[44px] cursor-pointer items-center justify-center gap-1.5 rounded-full border px-3 text-[13px] font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] sm:min-h-[36px] ${
                                  isSelected
                                    ? 'border-[#285C57] bg-[#E8EFEB] text-[#285C57]'
                                    : 'border-[#DCE3DF] bg-[#FAFBF8] text-[#203432] hover:border-[#6B9188]'
                                }`}
                              >
                                {isSelected && (
                                  <CheckIcon className="h-3.5 w-3.5 shrink-0 text-[#285C57]" />
                                )}
                                <span>{label}</span>
                              </button>
                            );
                          })}
                        </div>
                      ))}
                    </div>
                    <p id={jpHintId} className="text-xs text-[#526763]">
                      {ct.japaneseLevelHint}
                    </p>
                    {jpErrorText && (
                      <p
                        id={jpErrorId}
                        role="alert"
                        data-testid="error-japaneseLevel"
                        className="flex items-center gap-1.5 text-xs font-medium text-[#B34F4F]"
                      >
                        <AlertTriangleIcon className="h-3.5 w-3.5 shrink-0" />
                        <span>{jpErrorText}</span>
                      </p>
                    )}
                  </div>
                </div>

                {/* Trường 4: Mục tiêu nghề nghiệp (goal — 5..500 Unicode code points sau trim) */}
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <label
                      htmlFor={goalInputId}
                      className="block text-[13px] font-medium text-[#203432] sm:text-sm"
                    >
                      {ct.goalLabel} <span className="text-[#B34F4F]" aria-hidden="true">*</span>
                    </label>
                    <button
                      type="button"
                      data-testid="toggle-examples-btn"
                      aria-expanded={showExamples}
                      onClick={() => setShowExamples((prev) => !prev)}
                      className="cursor-pointer rounded px-1 py-0.5 text-xs font-medium text-[#285C57] underline-offset-2 hover:underline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57]"
                    >
                      {showExamples ? ct.hideExamplesLink : ct.viewExamplesLink}
                    </button>
                  </div>

                  {showExamples && (
                    <div
                      data-testid="goal-examples-panel"
                      className="space-y-2 rounded-[10px] border border-[#DCE3DF] bg-[#F2F3EF] px-3 py-2.5 text-xs text-[#203432]"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-1">
                        <span className="font-medium text-[#203432]">{ct.examplesHeading}</span>
                        <span className="text-[#526763]">{ct.examplesNoOverwriteNote}</span>
                      </div>
                      <ul className="space-y-1.5">
                        {levelExamples.map((example, idx) => (
                          <li
                            key={idx}
                            className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-2.5 py-2"
                          >
                            <span className="min-w-0 flex-1 break-words text-[#203432]">
                              {example}
                            </span>
                            {goalIsEmpty && (
                              <button
                                type="button"
                                data-testid={`insert-example-${idx}`}
                                onClick={() => handleInsertExampleIfEmpty(example)}
                                className="inline-flex min-h-[32px] shrink-0 cursor-pointer items-center rounded-md border border-[#DCE3DF] bg-[#E8EFEB] px-2.5 text-xs font-medium text-[#285C57] hover:bg-[#DCE7E1]"
                              >
                                {ct.useExampleButton}
                              </button>
                            )}
                          </li>
                        ))}
                      </ul>
                    </div>
                  )}

                  <textarea
                    id={goalInputId}
                    ref={goalTextareaRef}
                    rows={2}
                    value={draft.goal}
                    onChange={(event) => {
                      setDraft((prev) => ({ ...prev, goal: event.target.value }));
                      clearFieldError('goal');
                      setSkippedNotice(false);
                    }}
                    onKeyDown={(event) => {
                      // Bảo vệ tuyệt đối quá trình ghép ký tự IME tiếng Nhật
                      if (event.nativeEvent?.isComposing || event.keyCode === 229) {
                        return;
                      }
                    }}
                    placeholder={ct.goalPlaceholder}
                    aria-invalid={goalErrorText ? 'true' : 'false'}
                    aria-describedby={goalErrorText ? goalErrorId : undefined}
                    data-testid="goal-textarea"
                    className={`min-h-[76px] w-full resize-y rounded-[10px] border bg-[#FAFBF8] px-3 py-2 text-sm leading-relaxed text-[#203432] placeholder:text-[#6B9188] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] sm:min-h-[64px] ${
                      goalErrorText
                        ? 'border-[#B34F4F] bg-[#FBF3F3]/40'
                        : 'border-[#DCE3DF] hover:border-[#6B9188]'
                    }`}
                  />

                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0 flex-1">
                      {goalErrorText && (
                        <p
                          id={goalErrorId}
                          role="alert"
                          data-testid="error-goal"
                          className="flex items-center gap-1.5 text-xs font-medium text-[#B34F4F]"
                        >
                          <AlertTriangleIcon className="h-3.5 w-3.5 shrink-0" />
                          <span>{goalErrorText}</span>
                        </p>
                      )}
                    </div>
                    <span
                      data-testid="goal-counter"
                      className={`shrink-0 font-mono text-xs ${
                        trimmedGoalCount > GOAL_MAX_LENGTH ? 'font-medium text-[#B34F4F]' : 'text-[#526763]'
                      }`}
                    >
                      {trimmedGoalCount}/{GOAL_MAX_LENGTH}
                    </span>
                  </div>
                </div>

                {/* Hàng hành động Bước 1: Mobile xếp dọc (nút chính trên, phụ dưới); Desktop 1 hàng */}
                <div className="flex flex-col gap-2.5 border-t border-[#DCE3DF] pt-3 sm:flex-row-reverse sm:items-center sm:justify-between">
                  <button
                    type="submit"
                    data-testid="step1-review-btn"
                    className="inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center rounded-[10px] bg-[#285C57] px-5 text-sm font-medium text-white transition-colors hover:bg-[#204A46] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] sm:h-[42px] sm:min-h-0 sm:w-auto"
                  >
                    {ct.reviewButton}
                  </button>

                  <div className="flex flex-col items-center gap-1 sm:flex-row sm:items-center sm:gap-3">
                    <button
                      type="button"
                      data-testid="step1-skip-btn"
                      onClick={handleSkip}
                      className="inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center rounded-[10px] border border-[#DCE3DF] bg-[#FAFBF8] px-4 text-sm font-medium text-[#203432] transition-colors hover:bg-[#F2F3EF] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] sm:h-[42px] sm:min-h-0 sm:w-auto"
                    >
                      {ct.skipButton}
                    </button>
                    <span className="text-xs text-[#526763]">{ct.skipHelper}</span>
                  </div>
                </div>
              </form>
            ) : (
              /* Bước 2/2 — Xác nhận mục tiêu */
              <div data-testid="career-target-step2-review" className="mt-3 space-y-3.5">
                <div>
                  <h1 className="text-xl font-semibold tracking-tight text-[#203432] sm:text-[22px]">
                    {ct.reviewTitle}
                  </h1>
                  <p className="mt-0.5 text-[13px] text-[#526763] sm:text-sm">{ct.reviewSubtitle}</p>
                </div>

                {/* Bảng tóm tắt đủ 4 trường, xuống dòng tự nhiên kể cả mục tiêu dài */}
                <dl className="divide-y divide-[#DCE3DF] overflow-hidden rounded-xl border border-[#DCE3DF] bg-[#FAFBF8]">
                  <div className="flex flex-col gap-1 px-4 py-3 sm:flex-row sm:items-baseline sm:justify-between sm:gap-4">
                    <dt className="shrink-0 text-xs font-medium text-[#526763] sm:text-sm">
                      {ct.roleLabel}
                    </dt>
                    <dd
                      data-testid="review-role-value"
                      className="min-w-0 break-words text-sm font-semibold text-[#203432] sm:text-right"
                    >
                      {getRoleLabel(draft.roleCode, activeUiLang)}
                    </dd>
                  </div>

                  <div className="flex flex-col gap-1 px-4 py-3 sm:flex-row sm:items-baseline sm:justify-between sm:gap-4">
                    <dt className="shrink-0 text-xs font-medium text-[#526763] sm:text-sm">
                      {ct.levelLabel}
                    </dt>
                    <dd
                      data-testid="review-level-value"
                      className="min-w-0 break-words text-sm font-semibold text-[#203432] sm:text-right"
                    >
                      {getLevelLabel(draft.level, activeUiLang)}
                    </dd>
                  </div>

                  <div className="flex flex-col gap-1 px-4 py-3 sm:flex-row sm:items-baseline sm:justify-between sm:gap-4">
                    <dt className="shrink-0 text-xs font-medium text-[#526763] sm:text-sm">
                      {ct.japaneseLevelLabel}
                    </dt>
                    <dd
                      data-testid="review-jp-value"
                      className="flex min-w-0 flex-wrap items-center gap-2 text-sm font-semibold text-[#203432] sm:justify-end"
                    >
                      <span>{getJapaneseLevelLabel(draft.japaneseLevel, activeUiLang)}</span>
                      <span className="rounded-full border border-[#DCE3DF] bg-[#F2F3EF] px-2 py-0.5 text-[11px] font-normal text-[#526763]">
                        {ct.selfAssessedTag}
                      </span>
                    </dd>
                  </div>

                  <div className="flex flex-col gap-1.5 px-4 py-3 sm:flex-row sm:items-start sm:justify-between sm:gap-6">
                    <dt className="shrink-0 text-xs font-medium text-[#526763] sm:text-sm">
                      {ct.goalLabel}
                    </dt>
                    <dd
                      data-testid="review-goal-value"
                      className="min-w-0 break-words [overflow-wrap:anywhere] whitespace-pre-wrap text-sm font-medium leading-relaxed text-[#203432] sm:text-right"
                    >
                      {normalizeGoal(draft.goal)}
                    </dd>
                  </div>
                </dl>

                {/* Ghi chú trung thực về bước chọn dữ liệu AI (chỉ hứa chuyển thẳng khi bước đó đã sẵn sàng) */}
                <div
                  data-testid="review-next-step-notice"
                  className="flex items-start gap-2 rounded-xl border border-[#DCE3DF] bg-[#F2F3EF] px-3.5 py-2.5 text-xs text-[#526763]"
                >
                  <InfoCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#285C57]" />
                  <span>
                    {aiSelectionReady ? ct.aiNextStepReadyNotice : ct.aiNextStepPendingNotice}
                  </span>
                </div>

                {/* Phản hồi sau khi nhấn Xác nhận và lưu (Thành công, Demo, 422, 412, 409, 401/403/404, Mạng/5xx) */}
                {saveFeedback?.type === 'SUCCESS' && savedReceipt && (
                  <div
                    role="status"
                    data-testid="save-success-alert"
                    className="flex items-start gap-2.5 rounded-xl border border-[#DCE3DF] bg-[#E8EFEB] px-3.5 py-3 text-xs text-[#203432]"
                  >
                    <CheckCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#287052]" />
                    <div className="min-w-0">
                      <p className="font-semibold text-[#287052]">{ct.savedSuccessTitle}</p>
                      <p className="mt-0.5 text-[#526763]">
                        {ct.savedSuccessDetail} ({ct.savedRevisionLabel}: v{savedReceipt.revision})
                      </p>
                    </div>
                  </div>
                )}

                {saveFeedback?.type === 'DEMO_BLOCKED' && (
                  <div
                    role="status"
                    data-testid="demo-save-notice"
                    className="flex items-start gap-2.5 rounded-xl border border-[#E6D5B8] bg-[#FBF6EE] px-3.5 py-3 text-xs text-[#203432]"
                  >
                    <InfoCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#92601D]" />
                    <div className="min-w-0">
                      <p className="font-semibold text-[#92601D]">{ct.demoSaveBlockedTitle}</p>
                      <p className="mt-0.5 text-[#526763]">{ct.demoSaveBlockedDetail}</p>
                    </div>
                  </div>
                )}

                {saveFeedback &&
                  saveFeedback.type !== 'SUCCESS' &&
                  saveFeedback.type !== 'DEMO_BLOCKED' && (
                    <div
                      role="alert"
                      data-testid={`save-error-${saveFeedback.type.toLowerCase()}`}
                      className={`space-y-2 rounded-xl border px-3.5 py-3 text-xs text-[#203432] ${
                        saveFeedback.type === 'CONFLICT_412' || saveFeedback.type === 'CONFLICT_409'
                          ? 'border-[#E6D5B8] bg-[#FBF6EE]'
                          : 'border-[#E8CACA] bg-[#FBF3F3]'
                      }`}
                    >
                      <div className="flex items-start gap-2">
                        {saveFeedback.type === 'CONFLICT_412' ||
                        saveFeedback.type === 'CONFLICT_409' ? (
                          <AlertTriangleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#92601D]" />
                        ) : (
                          <XCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#B34F4F]" />
                        )}
                        <div className="min-w-0">
                          <p
                            className={`font-semibold ${
                              saveFeedback.type === 'CONFLICT_412' ||
                              saveFeedback.type === 'CONFLICT_409'
                                ? 'text-[#92601D]'
                                : 'text-[#B34F4F]'
                            }`}
                          >
                            {saveFeedback.type === 'UNAUTHORIZED' && ct.errors.unauthorizedTitle}
                            {saveFeedback.type === 'FORBIDDEN' && ct.errors.forbiddenTitle}
                            {saveFeedback.type === 'NOT_FOUND' && ct.errors.notFoundTitle}
                            {saveFeedback.type === 'VALIDATION' && ct.errors.validationTitle}
                            {saveFeedback.type === 'CONFLICT_412' && ct.errors.conflict412Title}
                            {saveFeedback.type === 'CONFLICT_409' && ct.errors.conflict409Title}
                            {saveFeedback.type === 'NETWORK' && ct.errors.networkTitle}
                            {saveFeedback.type === 'SERVER' && ct.errors.serverTitle}
                          </p>
                          <p className="mt-0.5 text-[#526763]">
                            {saveFeedback.type === 'UNAUTHORIZED' && ct.errors.unauthorizedDetail}
                            {saveFeedback.type === 'FORBIDDEN' && ct.errors.forbiddenDetail}
                            {saveFeedback.type === 'NOT_FOUND' && ct.errors.notFoundDetail}
                            {saveFeedback.type === 'VALIDATION' && ct.errors.validationDetail}
                            {saveFeedback.type === 'CONFLICT_412' && ct.errors.conflict412Detail}
                            {saveFeedback.type === 'CONFLICT_409' && ct.errors.conflict409Detail}
                            {saveFeedback.type === 'NETWORK' && ct.errors.networkDetail}
                            {saveFeedback.type === 'SERVER' && ct.errors.serverDetail}
                          </p>
                        </div>
                      </div>

                      {/* Đối chiếu bản hiện hành trên máy chủ nếu có nguồn dữ liệu (412) */}
                      {saveFeedback.type === 'CONFLICT_412' && saveFeedback.currentServerTarget && (
                        <div
                          data-testid="conflict-412-comparison"
                          className="ml-6 rounded-lg border border-[#E6D5B8] bg-[#FAFBF8] px-3 py-2 text-xs text-[#203432]"
                        >
                          <p className="font-medium text-[#92601D]">
                            {ct.errors.compareCurrentTitle}
                          </p>
                          <p className="mt-1 text-[#526763]">
                            {getRoleLabel(saveFeedback.currentServerTarget.roleCode, activeUiLang)}{' '}
                            · {getLevelLabel(saveFeedback.currentServerTarget.level, activeUiLang)}{' '}
                            ·{' '}
                            {getJapaneseLevelLabel(
                              saveFeedback.currentServerTarget.japaneseLevel,
                              activeUiLang
                            )}
                          </p>
                          <p className="mt-0.5 break-words text-[#203432]">
                            {saveFeedback.currentServerTarget.goal}
                          </p>
                        </div>
                      )}

                      <div className="flex flex-wrap gap-2 pl-6">
                        {saveFeedback.retryable && (
                          <button
                            type="button"
                            data-testid="step2-retry-btn"
                            disabled={isSaving}
                            onClick={handleConfirmSave}
                            className="inline-flex min-h-[36px] cursor-pointer items-center rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3 text-xs font-medium text-[#285C57] hover:bg-[#E8EFEB]"
                          >
                            {ct.retryButton}
                          </button>
                        )}
                        {saveFeedback.type === 'VALIDATION' && (
                          <button
                            type="button"
                            data-testid="step2-back-to-fix-btn"
                            onClick={handleBackToEdit}
                            className="inline-flex min-h-[36px] cursor-pointer items-center rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3 text-xs font-medium text-[#285C57] hover:bg-[#E8EFEB]"
                          >
                            {ct.backToFormButton}
                          </button>
                        )}
                      </div>
                    </div>
                  )}

                {/* Hàng hành động Bước 2: Mobile xếp dọc (Xác nhận trên, Chỉnh sửa dưới); Desktop 1 hàng */}
                <div className="flex flex-col gap-2.5 border-t border-[#DCE3DF] pt-3 sm:flex-row-reverse sm:items-center sm:justify-between">
                  <button
                    type="button"
                    data-testid="step2-save-btn"
                    disabled={isSaving}
                    onClick={handleConfirmSave}
                    className="inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center gap-2 rounded-[10px] bg-[#285C57] px-5 text-sm font-medium text-white transition-colors hover:bg-[#204A46] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] disabled:cursor-not-allowed disabled:opacity-65 sm:h-[42px] sm:min-h-0 sm:w-auto"
                  >
                    {isSaving && <SpinnerIcon className="h-4 w-4 animate-spin" />}
                    <span>{isSaving ? ct.savingButton : ct.saveButton}</span>
                  </button>

                  <button
                    type="button"
                    data-testid="step2-edit-btn"
                    disabled={isSaving}
                    onClick={handleBackToEdit}
                    className="inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center rounded-[10px] border border-[#DCE3DF] bg-[#FAFBF8] px-4 text-sm font-medium text-[#203432] transition-colors hover:bg-[#F2F3EF] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] disabled:cursor-not-allowed disabled:opacity-60 sm:h-[42px] sm:min-h-0 sm:w-auto"
                  >
                    {ct.editButton}
                  </button>
                </div>
              </div>
            )}
          </section>
        </div>
      </main>

      {/* Toast thông báo lưu cài đặt T004 */}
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

      {/* Hộp thoại Cài đặt Ngôn ngữ & Múi giờ (T004) */}
      <PreferencesDialog
        isOpen={isSettingsOpen}
        onClose={() => setIsSettingsOpen(false)}
        triggerRef={settingsButtonRef}
      />
    </div>
  );
}
