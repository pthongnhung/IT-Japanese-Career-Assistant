import { createContext, useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  getCachedTranslationBundle,
  getFallbackTranslationBundle,
  loadTranslationBundle,
} from '../i18n/loader.js';
import {
  loadGuestPreferences,
  saveGuestPreferences,
  validatePreferences,
} from '../services/preferencesStorage.js';

export const PreferencesContext = createContext(null);

/**
 * Provider quản lý tập trung 4 tùy chọn độc lập (uiLang, taskLang, feedbackLang, zone),
 * nạp gói bản dịch an toàn (giữ nguyên giao diện cũ + bản nháp nếu tải gói thất bại — TC-020),
 * hỗ trợ xem trước uiLang trong hộp thoại cài đặt và lưu cục bộ cho khách (localStorage).
 *
 * Tham số accountAdapter (tùy chọn, mặc định null cho chế độ khách trước T029) cho phép
 * gắn adapter gọi API thật /api/v1/me/preferences ở T029 hoặc kiểm thử mock 412/ETag ở T004C.
 */
export function PreferencesProvider({ children, accountAdapter = null }) {
  const initialPreferences = useMemo(() => loadGuestPreferences(), []);

  // Bộ tùy chọn đã lưu chính thức (chỉ đổi khi nhấn Lưu hoặc chuyển ngôn ngữ nhanh thành công)
  const [preferences, setPreferences] = useState(initialPreferences);
  // Ngôn ngữ giao diện đang hiển thị thực tế (có thể là bản xem trước khi hộp thoại đang mở)
  const [activeUiLang, setActiveUiLang] = useState(() =>
    getCachedTranslationBundle(initialPreferences.uiLang) ? initialPreferences.uiLang : 'vi'
  );
  const [activeBundle, setActiveBundle] = useState(
    () => getCachedTranslationBundle(initialPreferences.uiLang) || getFallbackTranslationBundle()
  );

  const [isLoadingLanguage, setIsLoadingLanguage] = useState(false);
  const [languageError, setLanguageError] = useState(null);
  const [toast, setToast] = useState(null);

  const toastTimerRef = useRef(null);
  const isMountedRef = useRef(true);
  // Bộ đếm tuần tự ngăn thao tác tải gói dịch bất đồng bộ cũ ghi đè lựa chọn mới hoặc sau khi Hủy
  const languageSwitchSeqRef = useRef(0);

  useEffect(() => {
    isMountedRef.current = true;
    return () => {
      isMountedRef.current = false;
      if (toastTimerRef.current) {
        window.clearTimeout(toastTimerRef.current);
      }
    };
  }, []);

  // Nếu người dùng đã lưu uiLang = 'ja' từ lần truy cập trước, nạp gói 'ja' ngay khi khởi động
  useEffect(() => {
    if (initialPreferences.uiLang === 'ja' && !getCachedTranslationBundle('ja')) {
      const reqId = ++languageSwitchSeqRef.current;
      setIsLoadingLanguage(true);
      loadTranslationBundle('ja')
        .then((bundle) => {
          if (!isMountedRef.current || reqId !== languageSwitchSeqRef.current) return;
          setActiveBundle(bundle);
          setActiveUiLang('ja');
          setLanguageError(null);
        })
        .catch(() => {
          if (!isMountedRef.current || reqId !== languageSwitchSeqRef.current) return;
          setLanguageError({ targetLang: 'ja', source: 'init' });
        })
        .finally(() => {
          if (isMountedRef.current && reqId === languageSwitchSeqRef.current) {
            setIsLoadingLanguage(false);
          }
        });
    }
  }, [initialPreferences.uiLang]);

  // Đồng bộ thuộc tính lang và tiêu đề tài liệu theo activeUiLang
  useEffect(() => {
    document.documentElement.lang = activeUiLang;
    if (activeBundle?.documentTitle) {
      document.title = activeBundle.documentTitle;
    }
  }, [activeUiLang, activeBundle]);

  const showToast = useCallback((message, type = 'success') => {
    if (toastTimerRef.current) {
      window.clearTimeout(toastTimerRef.current);
    }
    setToast({ message, type });
    toastTimerRef.current = window.setTimeout(() => {
      if (isMountedRef.current) {
        setToast(null);
      }
    }, 3500);
  }, []);

  const dismissToast = useCallback(() => {
    if (toastTimerRef.current) {
      window.clearTimeout(toastTimerRef.current);
    }
    setToast(null);
  }, []);

  const clearLanguageError = useCallback(() => {
    setLanguageError(null);
  }, []);

  /**
   * Chuyển ngôn ngữ giao diện nhanh từ Header (chỉ đổi uiLang; giữ nguyên taskLang, feedbackLang, zone).
   * - Dùng languageSwitchSeqRef để bỏ qua phản hồi bất đồng bộ cũ khi người dùng chuyển liên tục.
   * - Nếu tải gói ngôn ngữ thất bại -> giữ nguyên ngôn ngữ cũ, không ghi đè localStorage, báo lỗi cho phép thử lại.
   * - Nếu localStorage bị từ chối quyền ghi / hết dung lượng -> vẫn áp dụng trên bộ nhớ và không báo nhầm lỗi tải gói.
   */
  const quickSwitchUiLang = useCallback(
    async (nextLang) => {
      if (nextLang !== 'vi' && nextLang !== 'ja') {
        return { ok: false };
      }
      if (
        nextLang === activeUiLang &&
        nextLang === preferences.uiLang &&
        !languageError &&
        !isLoadingLanguage
      ) {
        return { ok: true };
      }

      const reqId = ++languageSwitchSeqRef.current;
      setIsLoadingLanguage(true);
      try {
        const bundle = await loadTranslationBundle(nextLang);
        if (!isMountedRef.current || reqId !== languageSwitchSeqRef.current) {
          return { ok: false, stale: true };
        }
        setActiveBundle(bundle);
        setActiveUiLang(nextLang);
        setLanguageError(null);

        const nextPreferences = {
          uiLang: nextLang,
          taskLang: preferences.taskLang,
          feedbackLang: preferences.feedbackLang,
          zone: preferences.zone,
        };

        let storageError = false;
        if (!accountAdapter) {
          try {
            saveGuestPreferences(nextPreferences);
          } catch {
            // Trình duyệt từ chối localStorage hoặc hết dung lượng -> vẫn giữ đổi ngôn ngữ trong phiên hiện tại
            storageError = true;
          }
        }
        setPreferences(nextPreferences);
        return { ok: true, preferences: nextPreferences, storageError };
      } catch {
        if (!isMountedRef.current || reqId !== languageSwitchSeqRef.current) {
          return { ok: false, stale: true };
        }
        setLanguageError({ targetLang: nextLang, source: 'header' });
        return { ok: false, error: 'LANGUAGE_LOAD_FAILED' };
      } finally {
        if (isMountedRef.current && reqId === languageSwitchSeqRef.current) {
          setIsLoadingLanguage(false);
        }
      }
    },
    [activeUiLang, preferences, languageError, isLoadingLanguage, accountAdapter]
  );

  /**
   * Xem trước ngôn ngữ giao diện ngay trong hộp thoại cài đặt mà CHƯA ghi đè dữ liệu đã lưu.
   * Dùng languageSwitchSeqRef để tránh gói cũ ghi đè khi người dùng đổi liên tục hoặc nhấn Hủy lúc đang tải.
   */
  const previewUiLang = useCallback(async (nextLang) => {
    if (nextLang !== 'vi' && nextLang !== 'ja') {
      return { ok: false };
    }
    const reqId = ++languageSwitchSeqRef.current;
    setIsLoadingLanguage(true);
    try {
      const bundle = await loadTranslationBundle(nextLang);
      if (!isMountedRef.current || reqId !== languageSwitchSeqRef.current) {
        return { ok: false, stale: true };
      }
      setActiveBundle(bundle);
      setActiveUiLang(nextLang);
      setLanguageError(null);
      return { ok: true };
    } catch {
      if (!isMountedRef.current || reqId !== languageSwitchSeqRef.current) {
        return { ok: false, stale: true };
      }
      return { ok: false, error: 'LANGUAGE_LOAD_FAILED' };
    } finally {
      if (isMountedRef.current && reqId === languageSwitchSeqRef.current) {
        setIsLoadingLanguage(false);
      }
    }
  }, []);

  /**
   * Khôi phục ngôn ngữ giao diện về cấu hình đã lưu khi người dùng nhấn Hủy / X / Escape,
   * đồng thời vô hiệu hóa mọi yêu cầu tải gói dịch đang bay (in-flight) trước đó.
   */
  const restoreCommittedUiLang = useCallback(() => {
    languageSwitchSeqRef.current += 1;
    setIsLoadingLanguage(false);
    const committedLang = preferences.uiLang;
    const cached = getCachedTranslationBundle(committedLang);
    if (cached) {
      setActiveBundle(cached);
      setActiveUiLang(committedLang);
    } else {
      setActiveBundle(getFallbackTranslationBundle());
      setActiveUiLang('vi');
    }
  }, [preferences.uiLang]);

  /**
   * Lưu chính thức 4 tùy chọn độc lập (chỉ gọi khi nhấn "Lưu thay đổi").
   */
  const savePreferences = useCallback(
    async (draftPreferences) => {
      const invalidFields = validatePreferences(draftPreferences);
      if (invalidFields.length > 0) {
        return { ok: false, errorType: 'VALIDATION', fields: invalidFields };
      }

      const nextPreferences = {
        uiLang: draftPreferences.uiLang,
        taskLang: draftPreferences.taskLang,
        feedbackLang: draftPreferences.feedbackLang,
        zone: draftPreferences.zone,
      };

      // Bảo đảm gói ngôn ngữ đích tải thành công trước khi ghi đè tùy chọn đã lưu (TC-020)
      const reqId = ++languageSwitchSeqRef.current;
      let targetBundle;
      setIsLoadingLanguage(true);
      try {
        targetBundle = await loadTranslationBundle(nextPreferences.uiLang);
      } catch {
        if (isMountedRef.current && reqId === languageSwitchSeqRef.current) {
          setIsLoadingLanguage(false);
        }
        return { ok: false, errorType: 'LANGUAGE_LOAD_FAILED' };
      } finally {
        if (isMountedRef.current && reqId === languageSwitchSeqRef.current) {
          setIsLoadingLanguage(false);
        }
      }

      if (!isMountedRef.current || reqId !== languageSwitchSeqRef.current) {
        return { ok: false, stale: true };
      }

      if (accountAdapter && typeof accountAdapter.save === 'function') {
        try {
          const savedResult = await accountAdapter.save(nextPreferences);
          const committed = savedResult?.preferences || nextPreferences;
          if (!isMountedRef.current) {
            return { ok: false };
          }
          setPreferences(committed);
          setActiveBundle(targetBundle);
          setActiveUiLang(committed.uiLang);
          setLanguageError(null);
          showToast(targetBundle.preferences.savedAccountToast, 'success');
          return { ok: true, preferences: committed, etag: savedResult?.etag || null };
        } catch (err) {
          return {
            ok: false,
            errorType: err?.isVersionConflict ? 'CONFLICT_412' : 'API_ERROR',
            error: err,
          };
        }
      }

      // Chế độ khách: lưu 4 trường hợp lệ vào localStorage, không gọi API cần đăng nhập
      try {
        const persisted = saveGuestPreferences(nextPreferences);
        if (!isMountedRef.current) {
          return { ok: false };
        }
        setPreferences(persisted);
        setActiveBundle(targetBundle);
        setActiveUiLang(persisted.uiLang);
        setLanguageError(null);
        showToast(targetBundle.preferences.savedToast, 'success');
        return { ok: true, preferences: persisted };
      } catch (err) {
        return { ok: false, errorType: 'STORAGE_ERROR', error: err };
      }
    },
    [accountAdapter, showToast]
  );

  const retryLanguageLoad = useCallback(async () => {
    if (!languageError?.targetLang) {
      return { ok: true };
    }
    return quickSwitchUiLang(languageError.targetLang);
  }, [languageError, quickSwitchUiLang]);

  const reloadLatestFromAccount = useCallback(async () => {
    if (!accountAdapter || typeof accountAdapter.fetchLatest !== 'function') {
      return { ok: false };
    }
    const latest = await accountAdapter.fetchLatest();
    if (latest?.preferences) {
      const bundle = await loadTranslationBundle(latest.preferences.uiLang).catch(() => activeBundle);
      if (isMountedRef.current) {
        setPreferences(latest.preferences);
        setActiveBundle(bundle);
        setActiveUiLang(latest.preferences.uiLang);
      }
      return { ok: true, preferences: latest.preferences, etag: latest.etag || null };
    }
    return { ok: false };
  }, [accountAdapter, activeBundle]);

  const value = useMemo(
    () => ({
      preferences,
      activeUiLang,
      t: activeBundle,
      isLoadingLanguage,
      languageError,
      toast,
      isAuthenticatedMode: Boolean(accountAdapter),
      quickSwitchUiLang,
      previewUiLang,
      restoreCommittedUiLang,
      savePreferences,
      retryLanguageLoad,
      clearLanguageError,
      dismissToast,
      reloadLatestFromAccount,
    }),
    [
      preferences,
      activeUiLang,
      activeBundle,
      isLoadingLanguage,
      languageError,
      toast,
      accountAdapter,
      quickSwitchUiLang,
      previewUiLang,
      restoreCommittedUiLang,
      savePreferences,
      retryLanguageLoad,
      clearLanguageError,
      dismissToast,
      reloadLatestFromAccount,
    ]
  );

  return <PreferencesContext.Provider value={value}>{children}</PreferencesContext.Provider>;
}
