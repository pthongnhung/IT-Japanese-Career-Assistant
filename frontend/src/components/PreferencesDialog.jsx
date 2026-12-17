import { useCallback, useEffect, useId, useRef, useState } from 'react';
import { usePreferences } from '../hooks/usePreferences.js';
import {
  AlertTriangleIcon,
  CheckIcon,
  CloseIcon,
  InfoCircleIcon,
  SpinnerIcon,
  XCircleIcon,
} from './Icons.jsx';
import TimezoneCombobox from './TimezoneCombobox.jsx';

function LanguageSegmentedField({
  id,
  label,
  value,
  onChange,
  disabled = false,
}) {
  return (
    <div className="space-y-1.5">
      <span id={id} className="block text-[13px] font-medium text-[#203432] sm:text-sm">
        {label}
      </span>
      <div
        role="radiogroup"
        aria-labelledby={id}
        className="grid grid-cols-2 gap-1 rounded-[10px] border border-[#DCE3DF] bg-[#F2F3EF] p-1"
      >
        {[
          { code: 'vi', label: 'Tiếng Việt' },
          { code: 'ja', label: '日本語' },
        ].map((option) => {
          const isSelected = value === option.code;
          return (
            <button
              key={option.code}
              type="button"
              role="radio"
              lang={option.code}
              aria-checked={isSelected}
              disabled={disabled}
              onClick={() => onChange(option.code)}
              className={`inline-flex min-h-[44px] cursor-pointer items-center justify-center gap-1.5 rounded-[7px] px-3 text-[13px] font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] disabled:cursor-not-allowed disabled:opacity-60 sm:min-h-[38px] ${
                isSelected
                  ? 'bg-[#E8EFEB] text-[#285C57]'
                  : 'text-[#526763] hover:text-[#203432]'
              }`}
            >
              {isSelected && <CheckIcon className="h-3.5 w-3.5 shrink-0 text-[#285C57]" />}
              <span>{option.label}</span>
            </button>
          );
        })}
      </div>
    </div>
  );
}

/**
 * Hộp thoại Cài đặt Ngôn ngữ & Múi giờ (T004C) đồng bộ với Google Stitch:
 * - Desktop (`sm:`+): Modal căn giữa rộng ~500px (`34fe4e439a0a44239c4d07aa5dbc800c`).
 * - Mobile (`< sm`): Bottom Sheet bo góc trên 20px, vùng chạm >= 44px (`76172f7e1d834171b1a0b4c10211cbd0`).
 * - Quản lý bản nháp độc lập; xem trước `uiLang` không ghi đè lưu trữ; Hủy/X/Escape khôi phục cấu hình cũ.
 */
export default function PreferencesDialog({ isOpen, onClose, triggerRef }) {
  const {
    preferences,
    activeUiLang,
    t,
    isLoadingLanguage,
    isAuthenticatedMode,
    previewUiLang,
    restoreCommittedUiLang,
    savePreferences,
    reloadLatestFromAccount,
  } = usePreferences();

  const [draft, setDraft] = useState(preferences);
  const [isSaving, setIsSaving] = useState(false);
  const [dialogError, setDialogError] = useState(null);
  const [isOffline, setIsOffline] = useState(() =>
    typeof navigator !== 'undefined' ? !navigator.onLine : false
  );

  const dialogRef = useRef(null);
  const closeButtonRef = useRef(null);
  const wasOpenRef = useRef(false);

  const titleId = useId();
  const subtitleId = useId();
  const uiLangId = useId();
  const taskLangId = useId();
  const feedbackLangId = useId();

  // Đồng bộ trạng thái mạng ngoại tuyến
  useEffect(() => {
    const onOnline = () => setIsOffline(false);
    const onOffline = () => setIsOffline(true);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, []);

  // Khởi tạo bản nháp mới mỗi khi mở hộp thoại và khôi phục focus khi đóng
  useEffect(() => {
    if (isOpen && !wasOpenRef.current) {
      setDraft({ ...preferences });
      setDialogError(null);
      setIsSaving(false);
      window.setTimeout(() => {
        closeButtonRef.current?.focus();
      }, 0);
    } else if (!isOpen && wasOpenRef.current) {
      window.setTimeout(() => {
        triggerRef?.current?.focus();
      }, 0);
    }
    wasOpenRef.current = isOpen;
  }, [isOpen, preferences, triggerRef]);

  const handleCancel = useCallback(() => {
    restoreCommittedUiLang();
    setDialogError(null);
    onClose();
  }, [restoreCommittedUiLang, onClose]);

  // Hỗ trợ phím Escape và giữ vòng focus (focus trap) bên trong hộp thoại
  useEffect(() => {
    if (!isOpen) {
      return;
    }

    const handleKeyDown = (event) => {
      if (event.key === 'Escape') {
        event.preventDefault();
        handleCancel();
        return;
      }

      if (event.key === 'Tab' && dialogRef.current) {
        const focusable = Array.from(
          dialogRef.current.querySelectorAll(
            'button:not([disabled]), input:not([disabled]), [tabindex]:not([tabindex="-1"])'
          )
        );
        if (focusable.length === 0) {
          return;
        }
        const first = focusable[0];
        const last = focusable[focusable.length - 1];
        if (event.shiftKey && document.activeElement === first) {
          event.preventDefault();
          last.focus();
        } else if (!event.shiftKey && document.activeElement === last) {
          event.preventDefault();
          first.focus();
        }
      }
    };

    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, handleCancel]);

  if (!isOpen) {
    return null;
  }

  const p = t.preferences;

  const handlePreviewUiLangChange = async (nextLang) => {
    setDialogError(null);
    const result = await previewUiLang(nextLang);
    if (result.stale) {
      return;
    }
    if (result.ok) {
      // Chỉ cập nhật uiLang trong bản nháp — KHÔNG tự đổi taskLang, feedbackLang hay zone (BR-009)
      setDraft((prev) => ({ ...prev, uiLang: nextLang }));
    } else {
      // Giữ nguyên ngôn ngữ cũ và bản nháp đang có; hiển thị lỗi và cho phép thử lại (TC-020)
      setDialogError({ type: 'LANGUAGE_LOAD_FAILED', targetLang: nextLang });
    }
  };

  const handleRetryPreview = async () => {
    if (!dialogError?.targetLang) {
      return;
    }
    await handlePreviewUiLangChange(dialogError.targetLang);
  };

  const handleSave = async () => {
    setIsSaving(true);
    setDialogError(null);
    const result = await savePreferences(draft);
    setIsSaving(false);

    if (result.stale) {
      return;
    }

    if (result.ok) {
      onClose();
      return;
    }

    if (result.errorType === 'LANGUAGE_LOAD_FAILED') {
      setDialogError({ type: 'LANGUAGE_LOAD_FAILED', targetLang: draft.uiLang });
    } else if (result.errorType === 'CONFLICT_412') {
      setDialogError({ type: 'CONFLICT_412' });
    } else if (result.errorType === 'VALIDATION') {
      setDialogError({ type: 'VALIDATION' });
    } else {
      setDialogError({ type: 'SAVE_ERROR' });
    }
  };

  const handleReloadLatest = async () => {
    setIsSaving(true);
    const res = await reloadLatestFromAccount();
    setIsSaving(false);
    if (res.ok && res.preferences) {
      setDraft({ ...res.preferences });
      setDialogError(null);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-end justify-center bg-[#203432]/35 sm:items-center sm:p-4"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) {
          handleCancel();
        }
      }}
    >
      <div
        ref={dialogRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        aria-describedby={subtitleId}
        data-testid="preferences-dialog"
        className="flex max-h-[90dvh] w-full max-w-full flex-col overflow-hidden rounded-t-[20px] border border-[#DCE3DF] bg-[#FAFBF8] shadow-[0_12px_32px_rgba(32,52,50,0.14)] sm:max-h-[calc(100dvh-32px)] sm:max-w-[500px] sm:rounded-[14px]"
      >
        {/* Drag handle indicator trên Mobile Bottom Sheet */}
        <div className="flex justify-center pt-2.5 pb-1 sm:hidden" aria-hidden="true">
          <span className="h-1 w-10 rounded-full bg-[#DCE3DF]" />
        </div>

        {/* Header hộp thoại */}
        <div className="flex shrink-0 items-start justify-between gap-3 px-4 pt-3 pb-3 sm:px-6 sm:pt-5">
          <div className="min-w-0">
            <h2
              id={titleId}
              className="text-lg font-semibold tracking-tight text-[#203432] sm:text-xl"
            >
              {p.title}
            </h2>
            <p id={subtitleId} className="mt-1 hidden text-sm text-[#526763] sm:block">
              {p.subtitle}
            </p>
          </div>

          <button
            ref={closeButtonRef}
            type="button"
            onClick={handleCancel}
            aria-label={p.closeLabel}
            className="inline-flex min-h-[44px] min-w-[44px] shrink-0 cursor-pointer items-center justify-center rounded-lg text-[#526763] transition-colors hover:bg-[#F2F3EF] hover:text-[#203432] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] sm:h-9 sm:w-9 sm:min-h-0 sm:min-w-0"
          >
            <CloseIcon className="h-[18px] w-[18px]" />
          </button>
        </div>

        {/* Nội dung biểu mẫu cuộn dọc tự nhiên khi màn hình thấp hoặc bàn phím Mobile mở */}
        <div className="min-h-0 flex-1 space-y-3.5 overflow-y-auto px-4 pb-4 sm:px-6 sm:pb-5">
          {isOffline && !isAuthenticatedMode && (
            <div
              role="status"
              className="flex items-start gap-2 rounded-lg border border-[#E6D5B8] bg-[#FBF6EE] px-3 py-2 text-xs text-[#92601D]"
            >
              <InfoCircleIcon className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{p.offlineNotice}</span>
            </div>
          )}

          {dialogError?.type === 'LANGUAGE_LOAD_FAILED' && (
            <div
              role="alert"
              className="space-y-2 rounded-lg border border-[#E8CACA] bg-[#FBF3F3] px-3.5 py-2.5 text-xs text-[#203432]"
            >
              <div className="flex items-start gap-2">
                <XCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#B34F4F]" />
                <div>
                  <p className="font-medium text-[#B34F4F]">{p.languageLoadErrorTitle}</p>
                  <p className="mt-0.5 text-[#526763]">{p.languageLoadErrorDetail}</p>
                </div>
              </div>
              <div className="pl-6">
                <button
                  type="button"
                  onClick={handleRetryPreview}
                  className="inline-flex min-h-[36px] cursor-pointer items-center rounded-md border border-[#DCE3DF] bg-[#FAFBF8] px-3 py-1 text-xs font-medium text-[#285C57] hover:bg-[#E8EFEB]"
                >
                  {p.retryButton}
                </button>
              </div>
            </div>
          )}

          {dialogError?.type === 'CONFLICT_412' && (
            <div
              role="alert"
              className="space-y-2 rounded-lg border border-[#E6D5B8] bg-[#FBF6EE] px-3.5 py-2.5 text-xs text-[#203432]"
            >
              <div className="flex items-start gap-2">
                <AlertTriangleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#92601D]" />
                <div>
                  <p className="font-medium text-[#92601D]">{p.conflict412Title}</p>
                  <p className="mt-0.5 text-[#526763]">{p.conflict412Detail}</p>
                </div>
              </div>
              <div className="flex flex-wrap gap-2 pl-6">
                <button
                  type="button"
                  onClick={handleReloadLatest}
                  className="inline-flex min-h-[36px] cursor-pointer items-center rounded-md border border-[#DCE3DF] bg-[#FAFBF8] px-3 py-1 text-xs font-medium text-[#285C57] hover:bg-[#E8EFEB]"
                >
                  {p.reloadLatestButton}
                </button>
              </div>
            </div>
          )}

          {(dialogError?.type === 'VALIDATION' || dialogError?.type === 'SAVE_ERROR') && (
            <div
              role="alert"
              className="flex items-start gap-2 rounded-lg border border-[#E8CACA] bg-[#FBF3F3] px-3.5 py-2.5 text-xs text-[#203432]"
            >
              <XCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#B34F4F]" />
              <div>
                <p className="font-medium text-[#B34F4F]">
                  {dialogError.type === 'VALIDATION' ? p.validationError : p.saveErrorTitle}
                </p>
                {dialogError.type === 'SAVE_ERROR' && (
                  <p className="mt-0.5 text-[#526763]">{p.saveErrorDetail}</p>
                )}
              </div>
            </div>
          )}

          <LanguageSegmentedField
            id={uiLangId}
            label={p.uiLangLabel}
            value={draft.uiLang}
            disabled={isSaving}
            onChange={handlePreviewUiLangChange}
          />

          <LanguageSegmentedField
            id={taskLangId}
            label={p.taskLangLabel}
            value={draft.taskLang}
            disabled={isSaving}
            onChange={(nextTaskLang) =>
              setDraft((prev) => ({ ...prev, taskLang: nextTaskLang }))
            }
          />

          <LanguageSegmentedField
            id={feedbackLangId}
            label={p.feedbackLangLabel}
            value={draft.feedbackLang}
            disabled={isSaving}
            onChange={(nextFeedbackLang) =>
              setDraft((prev) => ({ ...prev, feedbackLang: nextFeedbackLang }))
            }
          />

          <div className="space-y-1.5">
            <span className="block text-[13px] font-medium text-[#203432] sm:text-sm">
              {p.timezoneLabel}
            </span>
            <TimezoneCombobox
              value={draft.zone}
              lang={activeUiLang}
              labels={p}
              disabled={isSaving}
              onChange={(nextZone) => setDraft((prev) => ({ ...prev, zone: nextZone }))}
            />
            <p className="hidden text-xs text-[#526763] sm:block">{p.timezoneHint}</p>
          </div>

          {!isAuthenticatedMode && (
            <div className="flex items-center gap-2 rounded-lg border border-[#DCE3DF] bg-[#F2F3EF] px-3 py-2.5 text-xs text-[#526763] sm:text-[13px]">
              <InfoCircleIcon className="h-4 w-4 shrink-0 text-[#526763]" />
              <span>{p.guestNotice}</span>
            </div>
          )}
        </div>

        {/* Sticky Footer: luôn hiển thị rõ ràng kể cả khi màn hình thấp hoặc bàn phím Mobile mở */}
        <div className="grid shrink-0 grid-cols-2 gap-2.5 border-t border-[#DCE3DF] bg-[#FAFBF8] px-4 py-3.5 sm:flex sm:items-center sm:justify-end sm:px-6 sm:py-4">
          <button
            type="button"
            onClick={handleCancel}
            disabled={isSaving}
            className="inline-flex min-h-[44px] cursor-pointer items-center justify-center rounded-[10px] border border-[#DCE3DF] bg-[#FAFBF8] px-4 text-sm font-medium text-[#203432] transition-colors hover:bg-[#F2F3EF] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] disabled:cursor-not-allowed disabled:opacity-60 sm:h-[42px] sm:min-h-0"
          >
            {p.cancelButton}
          </button>
          <button
            type="button"
            onClick={handleSave}
            disabled={isSaving || isLoadingLanguage}
            className="inline-flex min-h-[44px] cursor-pointer items-center justify-center gap-2 rounded-[10px] bg-[#285C57] px-5 text-sm font-medium text-white transition-colors hover:bg-[#204A46] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] disabled:cursor-not-allowed disabled:opacity-65 sm:h-[42px] sm:min-h-0"
          >
            {(isSaving || isLoadingLanguage) && <SpinnerIcon className="h-4 w-4 animate-spin" />}
            <span>{isSaving ? p.savingButton : p.saveButton}</span>
          </button>
        </div>
      </div>
    </div>
  );
}
