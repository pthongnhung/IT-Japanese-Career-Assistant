import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import Header from './Header.jsx';
import {
  AlertTriangleIcon,
  CheckCircleIcon,
  CloseIcon,
  SpinnerIcon,
  XCircleIcon,
} from './Icons.jsx';
import PreferencesDialog from './PreferencesDialog.jsx';
import { usePreferences } from '../hooks/usePreferences.js';
import {
  buildCreateCvSignature,
  createCv,
  fetchCatalogTemplates,
  generateCvIdempotencyKey,
  listCvs,
} from '../services/cvApi.js';
import {
  DEMO_APPROVED_JDS,
  DEMO_PROFILE_VERSIONS,
  DEMO_TEMPLATES,
  MAX_CV_NAME_CODE_POINTS,
  TEMPLATE_BILINGUAL_ID,
  assembleCvContentFromProfile,
  countCodePoints,
  createDemoCvRecord,
  getTemplateLocalizedDescription,
  getTemplateLocalizedName,
  templateSupportsLang,
} from '../utils/cvBuilder.js';

/**
 * Màn hình T010: Tạo và quản lý nhiều CV độc lập (FR-CV-003, UC-008, API-019, AUX-009, AUX-026).
 *
 * Triển khai theo hai mẫu Google Stitch đã xác nhận (Pine Teal & Warm Stone):
 * - Desktop VI: 2cb95800192b4851a151ad782dbe7367
 * - Mobile JA: 0d220bfde8364943b5003b558bd17a1e
 *
 * Chế độ hoạt động:
 * - DEV ?demo=1 (chỉ kích hoạt khi import.meta.env.DEV && isDemoPreview): hoạt động hoàn toàn
 *   trong bộ nhớ với dữ liệu giả, 0 request mạng nghiệp vụ, 0 ghi localStorage/URL dữ liệu CV.
 * - Live API / Contract Harness: gọi thật GET /api/v1/catalog, GET /api/v1/cvs, POST /api/v1/cvs
 *   với Idempotency-Key bảo toàn khi retry và khóa chống gửi đúp.
 */
export default function CvBuilderPage({
  isDemoPreview = false,
  apiBaseUrl,
  fetchImpl,
  initialProfileVersions = null,
  initialApprovedJds = null,
  initialTemplates = null,
  enableLegacyTemplateToggle = true,
}) {
  const effectiveDemoMode = Boolean(import.meta.env.DEV && isDemoPreview);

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

  const cvT = t.cvBuilder;
  const settingsButtonRef = useRef(null);

  const profileVersions = useMemo(
    () =>
      initialProfileVersions && initialProfileVersions.length > 0
        ? initialProfileVersions
        : effectiveDemoMode
          ? DEMO_PROFILE_VERSIONS
          : [],
    [effectiveDemoMode, initialProfileVersions]
  );

  const approvedJds = useMemo(
    () =>
      initialApprovedJds !== null
        ? initialApprovedJds
        : effectiveDemoMode
          ? DEMO_APPROVED_JDS
          : [],
    [effectiveDemoMode, initialApprovedJds]
  );

  const [isSettingsOpen, setIsSettingsOpen] = useState(false);
  const [templates, setTemplates] = useState(() =>
    initialTemplates
      ? initialTemplates
      : effectiveDemoMode
        ? DEMO_TEMPLATES.filter((item) => item.status === 'PUBLISHED')
        : []
  );
  const [showLegacyTemplates, setShowLegacyTemplates] = useState(false);

  const [cvList, setCvList] = useState([]);
  const [isLoadingList, setIsLoadingList] = useState(!effectiveDemoMode);
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedCvId, setSelectedCvId] = useState(null);

  // Form state (giữ nguyên khi đổi VI/JA hoặc gõ IME tiếng Nhật theo I18N-04)
  const [cvName, setCvName] = useState('');
  const [selectedProfileId, setSelectedProfileId] = useState(
    () => profileVersions[0]?.id || ''
  );
  const [selectedTemplateId, setSelectedTemplateId] = useState(TEMPLATE_BILINGUAL_ID);
  const [taskLang, setTaskLang] = useState('vi');
  const [selectedJdId, setSelectedJdId] = useState('');
  const [copySourceCv, setCopySourceCv] = useState(null);

  const [isSubmitting, setIsSubmitting] = useState(false);
  // Lưu trạng thái thông báo có cấu trúc để dịch động theo uiLang hiện hành (T010-L06, SRS Ch. 12)
  const [errorState, setErrorState] = useState(null);
  const [successNotice, setSuccessNotice] = useState(null);
  const [isComposingName, setIsComposingName] = useState(false);

  const inFlightRef = useRef(false);
  const idempotencyRef = useRef({ signature: null, key: null });

  const visibleTemplates = useMemo(() => {
    if (effectiveDemoMode) {
      return showLegacyTemplates
        ? DEMO_TEMPLATES
        : DEMO_TEMPLATES.filter((item) => item.status === 'PUBLISHED');
    }
    if (showLegacyTemplates) {
      const hasLegacy = templates.some((item) => item.status === 'DEPRECATED');
      if (!hasLegacy) {
        const legacySeed = DEMO_TEMPLATES.find((item) => item.status === 'DEPRECATED');
        return legacySeed ? [...templates, legacySeed] : templates;
      }
    }
    return templates;
  }, [effectiveDemoMode, showLegacyTemplates, templates]);

  // Nạp catalog & danh sách CV thật khi ở chế độ Live API / Contract Harness
  useEffect(() => {
    if (effectiveDemoMode) {
      setIsLoadingList(false);
      return undefined;
    }

    let cancelled = false;
    async function loadLiveWorkspace() {
      setIsLoadingList(true);
      try {
        const [catalogRes, listRes] = await Promise.all([
          fetchCatalogTemplates({
            kind: 'CV_TEMPLATE',
            locale: activeUiLang,
            apiBaseUrl,
            fetchImpl,
          }),
          listCvs({ apiBaseUrl, fetchImpl }),
        ]);
        if (cancelled) {
          return;
        }
        const loadedTemplates = Array.isArray(catalogRes?.items) ? catalogRes.items : [];
        if (loadedTemplates.length > 0) {
          setTemplates(loadedTemplates);
          setSelectedTemplateId((prev) =>
            loadedTemplates.some((item) => item.id === prev) ? prev : loadedTemplates[0].id
          );
        }
        const items = Array.isArray(listRes?.items) ? listRes.items : [];
        setCvList(items);
        setErrorState(null);
      } catch (err) {
        if (!cancelled) {
          setErrorState(toStructuredApiError(err));
        }
      } finally {
        if (!cancelled) {
          setIsLoadingList(false);
        }
      }
    }

    loadLiveWorkspace();
    return () => {
      cancelled = true;
    };
  }, [activeUiLang, apiBaseUrl, effectiveDemoMode, fetchImpl]);

  const selectedProfile = useMemo(
    () => profileVersions.find((p) => p.id === selectedProfileId) || profileVersions[0] || null,
    [profileVersions, selectedProfileId]
  );

  const selectedJd = useMemo(
    () => approvedJds.find((jd) => jd.id === selectedJdId) || null,
    [approvedJds, selectedJdId]
  );

  const selectedTemplate = useMemo(
    () => visibleTemplates.find((tpl) => tpl.id === selectedTemplateId) || visibleTemplates[0] || null,
    [selectedTemplateId, visibleTemplates]
  );

  const selectedCv = useMemo(
    () => cvList.find((item) => item.cvId === selectedCvId) || null,
    [cvList, selectedCvId]
  );

  const filteredCvList = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) {
      return cvList;
    }
    return cvList.filter((item) => String(item.name || '').toLowerCase().includes(q));
  }, [cvList, searchQuery]);

  // Ảnh chụp lắp ráp trực tiếp từ hồ sơ nguồn hiện chọn (để xem trước hoặc kiểm đếm bằng chứng)
  const liveDraftPreview = useMemo(() => {
    if (!selectedProfile) {
      return null;
    }
    return assembleCvContentFromProfile(selectedProfile, selectedJd, selectedTemplate, taskLang);
  }, [selectedJd, selectedProfile, selectedTemplate, taskLang]);

  const displayedPreview = useMemo(() => {
    if (selectedCv?.content) {
      return {
        isSaved: true,
        title: selectedCv.name,
        taskLang: selectedCv.taskLang,
        templateCode: selectedCv.templateCode,
        profileRev: selectedCv.profileRev || selectedCv.content.profileRev || 1,
        confirmedFactCount: selectedCv.confirmedFactCount ?? 0,
        excludedUnconfirmedCount: selectedCv.excludedUnconfirmedCount ?? 0,
        excludedPendingCertificationCount: selectedCv.excludedPendingCertificationCount ?? 0,
        content: selectedCv.content,
      };
    }
    if (liveDraftPreview) {
      return {
        isSaved: false,
        title: cvName.trim() || (activeUiLang === 'ja' ? selectedProfile?.candidateAliasJa : selectedProfile?.candidateAliasVi) || cvT.previewTitle,
        taskLang,
        templateCode: selectedTemplate?.code || 'it-standard-bilingual-v1',
        profileRev: liveDraftPreview.profileRev,
        confirmedFactCount: liveDraftPreview.confirmedFactCount,
        excludedUnconfirmedCount: liveDraftPreview.excludedUnconfirmedCount,
        excludedPendingCertificationCount: liveDraftPreview.excludedPendingCertificationCount,
        content: liveDraftPreview,
      };
    }
    return null;
  }, [
    activeUiLang,
    cvName,
    cvT.previewTitle,
    liveDraftPreview,
    selectedCv,
    selectedProfile,
    selectedTemplate,
    taskLang,
  ]);

  const nameCodePointCount = countCodePoints(cvName.trim());

  const startCopyFromCv = useCallback(
    (sourceCv) => {
      setCopySourceCv(sourceCv);
      const copySuffix = activeUiLang === 'ja' ? ' (コピー)' : ' (Bản sao)';
      const rawBase = String(sourceCv.name || '').trim();
      const candidate = `${rawBase}${copySuffix}`;
      const truncated =
        countCodePoints(candidate) <= MAX_CV_NAME_CODE_POINTS
          ? candidate
          : Array.from(rawBase).slice(0, MAX_CV_NAME_CODE_POINTS - countCodePoints(copySuffix)).join('') +
            copySuffix;
      setCvName(truncated);
      if (sourceCv.profileVersionId && profileVersions.some((p) => p.id === sourceCv.profileVersionId)) {
        setSelectedProfileId(sourceCv.profileVersionId);
      }
      if (sourceCv.templateId) {
        setSelectedTemplateId(sourceCv.templateId);
      }
      if (sourceCv.taskLang === 'vi' || sourceCv.taskLang === 'ja') {
        setTaskLang(sourceCv.taskLang);
      }
      setSelectedJdId(sourceCv.jdVersionId || '');
      setSelectedCvId(null);
      setErrorState(null);
      setSuccessNotice(null);
    },
    [activeUiLang, profileVersions]
  );

  const cancelCopyMode = useCallback(() => {
    setCopySourceCv(null);
    setErrorState(null);
  }, []);

  const handleApplyReplacementTemplate = useCallback((replacementId) => {
    if (!replacementId) {
      return;
    }
    setSelectedTemplateId(replacementId);
    setErrorState(null);
  }, []);

  const submitCvForm = useCallback(
    async (e) => {
      if (e) {
        e.preventDefault();
      }
      if (inFlightRef.current || isComposingName) {
        return;
      }

      const trimmedName = cvName.trim();
      const len = countCodePoints(trimmedName);
      if (len < 1 || len > MAX_CV_NAME_CODE_POINTS) {
        setErrorState({
          code: 'VALIDATION_FAILED',
          isNameInvalid: true,
          retryable: false,
        });
        return;
      }

      setErrorState(null);
      setSuccessNotice(null);

      // Chế độ DEV ?demo=1: tính và lưu 100% trong bộ nhớ, 0 network request
      if (effectiveDemoMode) {
        const result = createDemoCvRecord({
          name: trimmedName,
          profile: selectedProfile,
          jd: selectedJd,
          template: selectedTemplate,
          taskLang,
          parentVersion: copySourceCv,
        });

        if (!result.ok) {
          setErrorState(toStructuredDemoError(result.error));
          return;
        }

        const created = result.record;
        setCvList((prev) => [created, ...prev]);
        setSelectedCvId(created.cvId);
        setSuccessNotice({
          kind: copySourceCv ? 'copied' : 'created',
          name: created.name,
        });
        setCopySourceCv(null);
        setCvName('');
        return;
      }

      // Chế độ Live API / Contract Harness
      inFlightRef.current = true;
      setIsSubmitting(true);

      const payload = {
        name: trimmedName,
        profileVersionId: selectedProfile?.id || selectedProfileId,
        templateId: selectedTemplateId,
        taskLang,
        jdVersionId: selectedJdId || null,
        parentId: copySourceCv ? copySourceCv.versionId || copySourceCv.currentVersionId : null,
      };

      const signature = buildCreateCvSignature(payload);
      let key = idempotencyRef.current.key;
      if (idempotencyRef.current.signature !== signature || !key) {
        key = generateCvIdempotencyKey();
        idempotencyRef.current = { signature, key };
      }

      try {
        const created = await createCv(payload, {
          idempotencyKey: key,
          apiBaseUrl,
          fetchImpl,
        });

        idempotencyRef.current = { signature: null, key: null };

        const listItem = {
          cvId: created.cvId,
          versionId: created.versionId,
          currentVersionId: created.versionId,
          rev: created.rev ?? 1,
          name: created.name ?? trimmedName,
          templateId: created.templateId ?? selectedTemplateId,
          templateCode: created.templateCode ?? selectedTemplate?.code ?? 'unknown',
          taskLang: created.taskLang ?? taskLang,
          profileVersionId: created.profileVersionId ?? payload.profileVersionId,
          profileRev: created.profileRev ?? 1,
          jdVersionId: created.jdVersionId ?? payload.jdVersionId,
          parentId: created.parentId ?? payload.parentId,
          copiedFromCvId: created.copiedFromCvId ?? (copySourceCv ? copySourceCv.cvId : null),
          confirmedFactCount: created.confirmedFactCount ?? 0,
          excludedUnconfirmedCount: created.excludedUnconfirmedCount ?? 0,
          excludedPendingCertificationCount: created.excludedPendingCertificationCount ?? 0,
          content: created.content || null,
          createdAt: created.createdAt || new Date().toISOString(),
          updatedAt: created.createdAt || new Date().toISOString(),
        };

        setCvList((prev) => {
          const withoutDup = prev.filter((item) => item.cvId !== listItem.cvId);
          return [listItem, ...withoutDup];
        });
        setSelectedCvId(listItem.cvId);
        setSuccessNotice({
          kind: copySourceCv ? 'copied' : 'created',
          name: listItem.name,
        });
        setCopySourceCv(null);
        setCvName('');
      } catch (err) {
        setErrorState(toStructuredApiError(err));
      } finally {
        inFlightRef.current = false;
        setIsSubmitting(false);
      }
    },
    [
      apiBaseUrl,
      copySourceCv,
      cvName,
      effectiveDemoMode,
      fetchImpl,
      isComposingName,
      selectedJd,
      selectedJdId,
      selectedProfile,
      selectedProfileId,
      selectedTemplate,
      selectedTemplateId,
      taskLang,
    ]
  );

  const successMessage = successNotice
    ? successNotice.kind === 'copied'
      ? cvT.successCopied(successNotice.name)
      : cvT.successCreated(successNotice.name)
    : null;

  const errorBanner = errorState ? resolveErrorBanner(errorState, cvT.errors) : null;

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

        {/* Page Title */}
        <section className="space-y-2">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="min-w-0">
              <h1 className="text-2xl font-semibold tracking-tight text-[#203432] sm:text-[28px]">
                {cvT.pageTitle}
              </h1>
              <p className="mt-1 text-sm text-[#526763] sm:text-[15px]">{cvT.pageSubtitle}</p>
            </div>
            {effectiveDemoMode && (
              <span
                data-testid="cv-demo-badge"
                className="inline-flex items-center gap-1.5 rounded-full border border-[#DCE3DF] bg-[#E8EFEB] px-3 py-1 text-xs font-medium text-[#285C57]"
              >
                <CheckCircleIcon className="h-3.5 w-3.5 shrink-0" />
                <span>{cvT.demoBadge}</span>
              </span>
            )}
          </div>
        </section>

        {/* Success Feedback Banner */}
        {successMessage && (
          <div
            role="status"
            aria-live="polite"
            data-testid="cv-success-banner"
            className="flex items-start justify-between gap-3 rounded-xl border border-[#DCE3DF] bg-[#E8EFEB] px-4 py-3 text-sm text-[#203432]"
          >
            <div className="flex min-w-0 items-start gap-2.5">
              <CheckCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#287052]" />
              <p className="min-w-0 break-words [overflow-wrap:anywhere] font-medium">
                {successMessage}
              </p>
            </div>
            <button
              type="button"
              onClick={() => setSuccessNotice(null)}
              aria-label={t.preferences.dismissButton}
              className="inline-flex h-7 w-7 shrink-0 cursor-pointer items-center justify-center rounded-md text-[#526763] hover:bg-[#FAFBF8]"
            >
              <CloseIcon className="h-3.5 w-3.5" />
            </button>
          </div>
        )}

        {/* Error / Conflict / Validation Banner */}
        {errorBanner && (
          <div
            role="alert"
            data-testid="cv-error-banner"
            data-error-code={errorBanner.code}
            className="space-y-2.5 rounded-xl border border-[#E8CACA] bg-[#FBF3F3] px-4 py-3.5 text-sm text-[#203432]"
          >
            <div className="flex items-start gap-2.5">
              <XCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#B34F4F]" />
              <div className="min-w-0 flex-1">
                <p className="font-semibold text-[#B34F4F]">{errorBanner.title}</p>
                <p className="mt-0.5 break-words [overflow-wrap:anywhere] text-[13px] text-[#526763]">
                  {errorBanner.detail}
                </p>
              </div>
            </div>
            <div className="flex flex-wrap items-center gap-2 pl-6">
              {errorBanner.replacementTemplateId && (
                <button
                  type="button"
                  data-testid="apply-replacement-template-btn"
                  onClick={() => handleApplyReplacementTemplate(errorBanner.replacementTemplateId)}
                  className="inline-flex min-h-[40px] cursor-pointer items-center rounded-lg bg-[#285C57] px-3.5 py-1.5 text-xs font-medium text-white hover:bg-[#204A46] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57]"
                >
                  {cvT.applyReplacementButton(errorBanner.replacementTemplateCode || 'it-standard-bilingual-v1')}
                </button>
              )}
              {errorBanner.retryable && (
                <button
                  type="button"
                  data-testid="retry-create-cv-btn"
                  onClick={() => submitCvForm()}
                  disabled={isSubmitting}
                  className="inline-flex min-h-[40px] cursor-pointer items-center rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3.5 py-1.5 text-xs font-medium text-[#285C57] hover:bg-[#E8EFEB]"
                >
                  {cvT.retryButton}
                </button>
              )}
            </div>
          </div>
        )}

        {/* Main Two-Column Desktop / Single-Column Mobile Workspace */}
        <div className="grid grid-cols-1 items-start gap-5 lg:grid-cols-[minmax(0,11fr)_minmax(0,13fr)]">
          {/* Left Column: CV List + Create/Copy Form */}
          <div className="min-w-0 space-y-5">
            {/* 1. Danh sách CV */}
            <section
              aria-labelledby="cv-list-heading"
              className="rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4 sm:p-5"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h2
                  id="cv-list-heading"
                  className="text-base font-semibold text-[#203432] sm:text-[18px]"
                >
                  {cvT.listTitle(cvList.length)}
                </h2>
              </div>

              <div className="mt-3">
                <input
                  type="search"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder={cvT.searchPlaceholder}
                  aria-label={cvT.searchAriaLabel}
                  data-testid="cv-search-input"
                  className="min-h-[42px] w-full rounded-[10px] border border-[#DCE3DF] bg-white px-3.5 py-2 text-sm text-[#203432] placeholder:text-[#6B7E7A] focus:border-[#285C57] focus:outline-none focus:ring-2 focus:ring-[#285C57]/20"
                />
              </div>

              <div className="mt-3 space-y-2.5" data-testid="cv-list-container">
                {isLoadingList ? (
                  <div className="flex items-center gap-2 rounded-lg border border-[#DCE3DF] bg-[#F2F3EF]/60 px-3.5 py-4 text-sm text-[#526763]">
                    <SpinnerIcon className="h-4 w-4 animate-spin text-[#6B9188]" />
                    <span>{t.status.loading}</span>
                  </div>
                ) : filteredCvList.length === 0 ? (
                  <div
                    data-testid="cv-list-empty"
                    className="rounded-lg border border-dashed border-[#DCE3DF] bg-[#F2F3EF]/50 px-4 py-4 text-sm text-[#526763]"
                  >
                    <p className="font-medium text-[#203432]">
                      {cvList.length === 0 ? cvT.emptyListTitle : cvT.emptySearchDetail}
                    </p>
                    {cvList.length === 0 && (
                      <p className="mt-1 text-[13px] leading-relaxed">{cvT.emptyListDetail}</p>
                    )}
                  </div>
                ) : (
                  filteredCvList.map((item) => {
                    const isSelected = selectedCvId === item.cvId;
                    return (
                      <article
                        key={item.cvId}
                        data-testid={`cv-item-${item.cvId}`}
                        data-cv-id={item.cvId}
                        className={`rounded-xl border p-3.5 transition-colors ${
                          isSelected
                            ? 'border-[#285C57] bg-[#E8EFEB]/55'
                            : 'border-[#DCE3DF] bg-[#F2F3EF]/45 hover:border-[#6B9188]'
                        }`}
                      >
                        <div className="flex flex-col gap-2.5 sm:flex-row sm:items-start sm:justify-between">
                          <div className="min-w-0 flex-1 space-y-1.5">
                            <button
                              type="button"
                              onClick={() => setSelectedCvId(item.cvId)}
                              className="block w-full cursor-pointer text-left text-[15px] font-semibold break-words [overflow-wrap:anywhere] text-[#203432] hover:text-[#285C57] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57]"
                            >
                              {item.name}
                            </button>
                            <div className="flex flex-wrap items-center gap-1.5 text-xs">
                              <span
                                className={`inline-flex items-center rounded-md px-2 py-0.5 font-semibold uppercase ${
                                  item.taskLang === 'ja'
                                    ? 'bg-[#F5E8C7] text-[#7A4E11]'
                                    : 'bg-[#DCEEE6] text-[#1E5641]'
                                }`}
                              >
                                {item.taskLang}
                              </span>
                              <span className="inline-flex items-center rounded-md border border-[#DCE3DF] bg-[#FAFBF8] px-2 py-0.5 font-mono text-[11px] text-[#526763]">
                                {item.templateCode}
                              </span>
                              <span className="inline-flex items-center rounded-md border border-[#DCE3DF] bg-[#FAFBF8] px-2 py-0.5 text-[#526763]">
                                {cvT.versionBadge(item.rev || 1)}
                              </span>
                              {item.jdVersionId ? (
                                <span className="inline-flex items-center rounded-md border border-[#DCE3DF] bg-[#FAFBF8] px-2 py-0.5 text-[#285C57]">
                                  {cvT.jdLinkedBadge}
                                </span>
                              ) : (
                                <span className="inline-flex items-center rounded-md border border-[#DCE3DF] bg-[#FAFBF8] px-2 py-0.5 text-[#526763]">
                                  {cvT.generalCvBadge}
                                </span>
                              )}
                              {item.parentId && (
                                <span
                                  data-testid="cv-copied-badge"
                                  className="inline-flex items-center rounded-md border border-[#C6A66B]/50 bg-[#FBF6EE] px-2 py-0.5 text-[#7A4E11]"
                                >
                                  {cvT.copiedBadge}
                                </span>
                              )}
                            </div>
                          </div>

                          <div className="flex shrink-0 flex-wrap items-center gap-2">
                            <button
                              type="button"
                              data-testid={`copy-cv-btn-${item.cvId}`}
                              onClick={() => startCopyFromCv(item)}
                              className="inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center rounded-[10px] border border-[#DCE3DF] bg-[#FAFBF8] px-3 py-1.5 text-xs font-medium text-[#203432] transition-colors hover:border-[#285C57] hover:bg-[#E8EFEB] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] sm:min-h-[36px] sm:w-auto"
                            >
                              {cvT.copyButton}
                            </button>
                          </div>
                        </div>
                      </article>
                    );
                  })
                )}
              </div>
            </section>

            {/* 2. Form Tạo hoặc Sao chép CV */}
            <section
              aria-labelledby="cv-form-heading"
              className="rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4 sm:p-5"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h2
                  id="cv-form-heading"
                  className="text-base font-semibold text-[#203432] sm:text-[18px]"
                >
                  {copySourceCv ? cvT.formTitleCopy : cvT.formTitleCreate}
                </h2>
                {copySourceCv && (
                  <button
                    type="button"
                    onClick={cancelCopyMode}
                    className="inline-flex min-h-[36px] cursor-pointer items-center rounded-lg border border-[#DCE3DF] bg-white px-2.5 text-xs font-medium text-[#526763] hover:bg-[#F2F3EF]"
                  >
                    {cvT.cancelCopyButton}
                  </button>
                )}
              </div>

              {copySourceCv && (
                <div
                  data-testid="cv-copying-notice"
                  className="mt-3 flex items-start gap-2 rounded-lg border border-[#C6A66B]/50 bg-[#FBF6EE] px-3 py-2.5 text-xs text-[#203432]"
                >
                  <AlertTriangleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#92601D]" />
                  <p className="min-w-0 break-words [overflow-wrap:anywhere]">
                    {cvT.copyingNotice(copySourceCv.name)}
                  </p>
                </div>
              )}

              <form onSubmit={submitCvForm} className="mt-4 space-y-4" noValidate>
                {/* Tên CV */}
                <div>
                  <div className="flex flex-wrap items-baseline justify-between gap-2">
                    <label
                      htmlFor="cv-name-input"
                      className="text-sm font-medium text-[#203432]"
                    >
                      {cvT.nameLabel}
                    </label>
                    <span
                      data-testid="cv-name-counter"
                      className={`font-mono text-xs ${
                        nameCodePointCount > MAX_CV_NAME_CODE_POINTS
                          ? 'font-semibold text-[#B34F4F]'
                          : 'text-[#526763]'
                      }`}
                    >
                      {cvT.nameCounter(nameCodePointCount, MAX_CV_NAME_CODE_POINTS)}
                    </span>
                  </div>
                  <input
                    id="cv-name-input"
                    data-testid="cv-name-input"
                    type="text"
                    value={cvName}
                    onChange={(e) => {
                      setCvName(e.target.value);
                      if (selectedCvId) {
                        setSelectedCvId(null);
                      }
                    }}
                    onCompositionStart={() => setIsComposingName(true)}
                    onCompositionEnd={(e) => {
                      setIsComposingName(false);
                      setCvName(e.currentTarget.value);
                    }}
                    placeholder={cvT.namePlaceholder}
                    className="mt-1.5 min-h-[44px] w-full rounded-[10px] border border-[#DCE3DF] bg-white px-3.5 py-2 text-sm text-[#203432] placeholder:text-[#6B7E7A] focus:border-[#285C57] focus:outline-none focus:ring-2 focus:ring-[#285C57]/20"
                  />
                </div>

                {/* Chọn phiên bản hồ sơ nguồn (nếu có nhiều bản) */}
                {profileVersions.length > 0 && (
                  <div>
                    <label
                      htmlFor="cv-profile-select"
                      className="block text-sm font-medium text-[#203432]"
                    >
                      {cvT.profileLabel}
                    </label>
                    <select
                      id="cv-profile-select"
                      data-testid="cv-profile-select"
                      value={selectedProfileId}
                      onChange={(e) => {
                        setSelectedProfileId(e.target.value);
                        setSelectedCvId(null);
                        setErrorState(null);
                      }}
                      className="mt-1.5 min-h-[44px] w-full rounded-[10px] border border-[#DCE3DF] bg-white px-3 py-2 text-sm text-[#203432] focus:border-[#285C57] focus:outline-none focus:ring-2 focus:ring-[#285C57]/20"
                    >
                      {profileVersions.map((prof) => (
                        <option key={prof.id} value={prof.id}>
                          {activeUiLang === 'ja' ? prof.labelJa || prof.labelVi : prof.labelVi || prof.labelJa}
                        </option>
                      ))}
                    </select>
                  </div>
                )}

                {/* Mẫu CV */}
                <fieldset className="space-y-2">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <legend className="text-sm font-medium text-[#203432]">
                      {cvT.templateLabel}
                    </legend>
                    {enableLegacyTemplateToggle && (
                      <label className="inline-flex cursor-pointer items-center gap-1.5 text-xs text-[#526763]">
                        <input
                          type="checkbox"
                          data-testid="toggle-legacy-template"
                          checked={showLegacyTemplates}
                          onChange={(e) => setShowLegacyTemplates(e.target.checked)}
                          className="h-4 w-4 rounded border-[#DCE3DF] accent-[#285C57]"
                        />
                        <span>{cvT.showLegacyToggle}</span>
                      </label>
                    )}
                  </div>

                  <div
                    className="grid grid-cols-1 gap-2.5 sm:grid-cols-2"
                    role="radiogroup"
                    aria-label={cvT.templateLabel}
                  >
                    {visibleTemplates.map((tpl) => {
                      const isChecked = selectedTemplateId === tpl.id;
                      const langLabel =
                        tpl.supportsVi && tpl.supportsJa
                          ? cvT.templateLangBoth
                          : tpl.supportsJa
                            ? cvT.templateLangJaOnly
                            : cvT.templateLangViOnly;
                      const isDeprecated = tpl.status === 'DEPRECATED';
                      return (
                        <label
                          key={tpl.id}
                          data-testid={`template-card-${tpl.code}`}
                          className={`flex min-h-[56px] cursor-pointer flex-col justify-between rounded-[10px] border p-3 transition-colors ${
                            isChecked
                              ? 'border-[#285C57] bg-[#E8EFEB]/75 ring-1 ring-[#285C57]'
                              : 'border-[#DCE3DF] bg-white hover:border-[#6B9188]'
                          }`}
                        >
                          <div className="flex items-start gap-2">
                            <input
                              type="radio"
                              name="cv-template"
                              value={tpl.id}
                              checked={isChecked}
                              onChange={() => {
                                setSelectedTemplateId(tpl.id);
                                setErrorState(null);
                              }}
                              className="mt-1 h-4 w-4 shrink-0 accent-[#285C57]"
                            />
                            <div className="min-w-0 flex-1">
                              <span className="block text-sm font-semibold break-words [overflow-wrap:anywhere] text-[#203432]">
                                {getTemplateLocalizedName(tpl, activeUiLang)}
                              </span>
                              <span className="mt-0.5 block text-xs leading-snug text-[#526763]">
                                {getTemplateLocalizedDescription(tpl, activeUiLang)}
                              </span>
                            </div>
                          </div>
                          <div className="mt-2 flex flex-wrap items-center gap-1.5 pl-6">
                            <span className="inline-flex rounded bg-[#F2F3EF] px-2 py-0.5 font-mono text-[11px] font-medium text-[#203432]">
                              {langLabel}
                            </span>
                            {isDeprecated && (
                              <span className="inline-flex rounded bg-[#FBF6EE] px-2 py-0.5 text-[11px] font-medium text-[#92601D]">
                                {cvT.templateDeprecatedTag}
                              </span>
                            )}
                          </div>
                        </label>
                      );
                    })}
                  </div>
                </fieldset>

                {/* Ngôn ngữ nội dung CV + Gắn JD mục tiêu */}
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                  <div>
                    <span className="block text-sm font-medium text-[#203432]">
                      {cvT.taskLangLabel}
                    </span>
                    <div
                      role="group"
                      aria-label={cvT.taskLangLabel}
                      className="mt-1.5 grid grid-cols-2 gap-1 rounded-[10px] border border-[#DCE3DF] bg-[#F2F3EF] p-1"
                    >
                      <button
                        type="button"
                        data-testid="task-lang-vi"
                        aria-pressed={taskLang === 'vi'}
                        onClick={() => {
                          setTaskLang('vi');
                          setErrorState(null);
                        }}
                        className={`min-h-[40px] cursor-pointer rounded-lg px-2.5 text-sm font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] ${
                          taskLang === 'vi'
                            ? 'bg-[#FAFBF8] text-[#285C57] shadow-xs'
                            : 'text-[#526763] hover:text-[#203432]'
                        }`}
                      >
                        {cvT.taskLangVi}
                      </button>
                      <button
                        type="button"
                        data-testid="task-lang-ja"
                        aria-pressed={taskLang === 'ja'}
                        onClick={() => {
                          setTaskLang('ja');
                          setErrorState(null);
                        }}
                        className={`min-h-[40px] cursor-pointer rounded-lg px-2.5 text-sm font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] ${
                          taskLang === 'ja'
                            ? 'bg-[#FAFBF8] text-[#285C57] shadow-xs'
                            : 'text-[#526763] hover:text-[#203432]'
                        }`}
                      >
                        {cvT.taskLangJa}
                      </button>
                    </div>
                  </div>

                  <div>
                    <label
                      htmlFor="cv-jd-select"
                      className="block text-sm font-medium text-[#203432]"
                    >
                      {cvT.jdLabel}
                    </label>
                    <select
                      id="cv-jd-select"
                      data-testid="cv-jd-select"
                      value={selectedJdId}
                      onChange={(e) => setSelectedJdId(e.target.value)}
                      className="mt-1.5 min-h-[44px] w-full rounded-[10px] border border-[#DCE3DF] bg-white px-3 py-2 text-sm text-[#203432] focus:border-[#285C57] focus:outline-none focus:ring-2 focus:ring-[#285C57]/20"
                    >
                      <option value="">{cvT.jdNoneOption}</option>
                      {approvedJds.map((jd) => (
                        <option key={jd.id} value={jd.id}>
                          {activeUiLang === 'ja' ? jd.labelJa || jd.labelVi : jd.labelVi || jd.labelJa}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>

                {/* Cảnh báo tương thích ngôn ngữ trước khi bấm (vẫn cho bấm để kiểm thử TC-038 422 rõ ràng) */}
                {selectedTemplate && !templateSupportsLang(selectedTemplate, taskLang) && (
                  <div
                    role="note"
                    data-testid="template-lang-mismatch-hint"
                    className="flex items-start gap-2 rounded-lg border border-[#E6D5B8] bg-[#FBF6EE] px-3 py-2.5 text-xs text-[#203432]"
                  >
                    <AlertTriangleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#92601D]" />
                    <span className="min-w-0 break-words [overflow-wrap:anywhere]">
                      {cvT.errors.languageUnsupportedDetail}
                    </span>
                  </div>
                )}

                {/* Tóm tắt bằng chứng đã xác nhận */}
                {liveDraftPreview && (
                  <div
                    data-testid="cv-evidence-summary"
                    className={`flex items-start gap-2 rounded-lg border px-3.5 py-2.5 text-xs ${
                      liveDraftPreview.confirmedFactCount === 0
                        ? 'border-[#E8CACA] bg-[#FBF3F3] text-[#B34F4F]'
                        : 'border-[#DCE3DF] bg-[#E8EFEB]/70 text-[#203432]'
                    }`}
                  >
                    {liveDraftPreview.confirmedFactCount === 0 ? (
                      <XCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#B34F4F]" />
                    ) : (
                      <CheckCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#287052]" />
                    )}
                    <span className="min-w-0 break-words [overflow-wrap:anywhere]">
                      {liveDraftPreview.confirmedFactCount === 0
                        ? cvT.evidenceZeroWarning
                        : cvT.evidenceSummary(
                            liveDraftPreview.confirmedFactCount,
                            liveDraftPreview.excludedUnconfirmedCount,
                            liveDraftPreview.excludedPendingCertificationCount
                          )}
                    </span>
                  </div>
                )}

                <button
                  type="submit"
                  data-testid="submit-create-cv-btn"
                  disabled={isSubmitting}
                  className="inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center gap-2 rounded-[10px] bg-[#285C57] px-4 text-sm font-medium text-white transition-colors hover:bg-[#204A46] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] disabled:cursor-not-allowed disabled:opacity-65"
                >
                  {isSubmitting && <SpinnerIcon className="h-4 w-4 animate-spin" />}
                  <span>
                    {isSubmitting
                      ? cvT.submittingButton
                      : copySourceCv
                        ? cvT.submitCopyButton
                        : cvT.submitCreateButton}
                  </span>
                </button>
              </form>
            </section>
          </div>

          {/* Right Column: Live / Saved Assembled CV Preview */}
          <section
            aria-labelledby="cv-preview-heading"
            data-testid="cv-preview-panel"
            className="min-w-0 rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4 sm:p-5 lg:sticky lg:top-6"
          >
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[#DCE3DF] pb-3">
              <h2
                id="cv-preview-heading"
                className="text-base font-semibold text-[#203432] sm:text-[18px]"
              >
                {cvT.previewTitle}
              </h2>
              {displayedPreview && (
                <span className="inline-flex items-center rounded-full border border-[#DCE3DF] bg-[#E8EFEB] px-2.5 py-0.5 text-xs font-medium text-[#285C57]">
                  {displayedPreview.isSaved ? cvT.previewSavedBadge : cvT.previewLiveBadge}
                </span>
              )}
            </div>

            {displayedPreview ? (
              <div className="mt-4 space-y-5">
                <div className="space-y-1">
                  <h3
                    data-testid="cv-preview-title"
                    className="text-lg font-semibold break-words [overflow-wrap:anywhere] text-[#203432]"
                  >
                    {displayedPreview.title}
                  </h3>
                  <p className="text-xs text-[#526763]">
                    {cvT.previewSourceMeta(
                      displayedPreview.profileRev,
                      displayedPreview.confirmedFactCount
                    )}{' '}
                    · <span className="font-mono">{displayedPreview.templateCode}</span> ·{' '}
                    <span className="font-mono uppercase">{displayedPreview.taskLang}</span>
                  </p>
                </div>

                {/* Kỹ năng đã xác nhận */}
                <div className="space-y-1.5">
                  <h4 className="text-xs font-semibold tracking-wider text-[#526763] uppercase">
                    {cvT.previewSkillsHeading}
                  </h4>
                  {displayedPreview.content.confirmedFacts?.length > 0 ? (
                    <ul className="space-y-1.5" data-testid="cv-preview-facts">
                      {displayedPreview.content.confirmedFacts.map((fact) => (
                        <li
                          key={fact.sourceId || fact.factKey}
                          className="rounded-lg border border-[#DCE3DF] bg-white px-3 py-2 text-sm break-words [overflow-wrap:anywhere] text-[#203432]"
                        >
                          {fact.value}
                        </li>
                      ))}
                    </ul>
                  ) : (
                    <p className="text-sm text-[#526763]">{cvT.previewNoSkills}</p>
                  )}
                </div>

                {/* Dự án học tập & cá nhân (tách riêng tuyệt đối khỏi kinh nghiệm làm việc - TC-023) */}
                <div className="space-y-2">
                  <div className="flex flex-wrap items-center gap-2">
                    <h4 className="text-xs font-semibold tracking-wider text-[#526763] uppercase">
                      {cvT.previewProjectsHeading}
                    </h4>
                    <span className="inline-flex rounded-md border border-[#DCE3DF] bg-[#F2F3EF] px-2 py-0.5 text-[11px] font-medium text-[#203432]">
                      {cvT.previewProjectsSeparationTag}
                    </span>
                  </div>
                  {displayedPreview.content.projects?.length > 0 ? (
                    <ul className="space-y-2" data-testid="cv-preview-projects">
                      {displayedPreview.content.projects.map((proj) => (
                        <li
                          key={proj.sourceId || proj.projectKey}
                          className="rounded-lg border border-[#DCE3DF] bg-white p-3 text-sm"
                        >
                          <p className="font-semibold break-words [overflow-wrap:anywhere] text-[#203432]">
                            {proj.name}
                          </p>
                          <p className="mt-0.5 text-xs text-[#526763]">
                            {cvT.previewProjectRoleMeta(proj.roleName || 'Developer', proj.teamSize || 1)}
                          </p>
                          <p className="mt-1.5 text-[13px] leading-relaxed break-words [overflow-wrap:anywhere] text-[#203432]">
                            {proj.contribution}
                          </p>
                          {proj.result && (
                            <p className="mt-1 text-xs text-[#287052]">{proj.result}</p>
                          )}
                        </li>
                      ))}
                    </ul>
                  ) : (
                    <p className="text-sm text-[#526763]">{cvT.previewNoProjects}</p>
                  )}
                </div>

                {/* Kinh nghiệm làm việc chính thức */}
                <div className="space-y-1.5" data-testid="cv-preview-work-section">
                  <h4 className="text-xs font-semibold tracking-wider text-[#526763] uppercase">
                    {cvT.previewWorkHeading}
                  </h4>
                  {displayedPreview.content.workExperiences?.length > 0 ? (
                    <ul className="space-y-2">
                      {displayedPreview.content.workExperiences.map((w) => (
                        <li
                          key={w.sourceId || w.company}
                          className="rounded-lg border border-[#DCE3DF] bg-white p-3 text-sm"
                        >
                          <p className="font-semibold text-[#203432]">
                            {w.company} · {w.role}
                          </p>
                          <p className="mt-1 text-[13px] text-[#526763]">{w.description}</p>
                        </li>
                      ))}
                    </ul>
                  ) : (
                    <div className="rounded-lg border border-[#DCE3DF] bg-[#F2F3EF]/60 px-3 py-2.5 text-xs leading-relaxed text-[#526763]">
                      {cvT.previewWorkEmpty}
                    </div>
                  )}
                </div>

                {/* Chứng chỉ đã đạt (chỉ ACHIEVED - TC-024) */}
                <div className="space-y-1.5" data-testid="cv-preview-certs-section">
                  <h4 className="text-xs font-semibold tracking-wider text-[#526763] uppercase">
                    {cvT.previewCertsHeading}
                  </h4>
                  {displayedPreview.content.achievedCertifications?.length > 0 ? (
                    <ul className="space-y-1.5">
                      {displayedPreview.content.achievedCertifications.map((cert) => (
                        <li
                          key={cert.sourceId || cert.name}
                          className="flex flex-wrap items-center gap-2 rounded-lg border border-[#DCE3DF] bg-white px-3 py-2 text-sm text-[#203432]"
                        >
                          <CheckCircleIcon className="h-4 w-4 shrink-0 text-[#287052]" />
                          <span className="font-medium">
                            {cert.name} {cert.level}
                          </span>
                          <span className="rounded bg-[#E8EFEB] px-2 py-0.5 text-xs text-[#287052]">
                            {cvT.previewCertAchievedTag}
                          </span>
                        </li>
                      ))}
                    </ul>
                  ) : (
                    <p className="text-sm text-[#526763]">{cvT.previewCertEmpty}</p>
                  )}
                  <p className="text-xs leading-relaxed text-[#526763]">
                    {cvT.previewExcludedNote(
                      displayedPreview.excludedUnconfirmedCount,
                      displayedPreview.excludedPendingCertificationCount
                    )}
                  </p>
                </div>

                {/* Ngữ cảnh JD gắn kèm (nếu có) */}
                {displayedPreview.content.jdRequirementSummaries?.length > 0 && (
                  <div className="space-y-1.5 border-t border-[#DCE3DF] pt-3">
                    <h4 className="text-xs font-semibold tracking-wider text-[#526763] uppercase">
                      {cvT.previewJdHeading}
                    </h4>
                    <ul className="space-y-1 text-xs text-[#526763]">
                      {displayedPreview.content.jdRequirementSummaries.map((req, idx) => (
                        <li key={idx} className="break-words [overflow-wrap:anywhere]">
                          • {req}
                        </li>
                      ))}
                    </ul>
                  </div>
                )}
              </div>
            ) : (
              <div className="mt-4 rounded-lg border border-dashed border-[#DCE3DF] bg-[#F2F3EF]/50 px-4 py-6 text-sm text-[#526763]">
                {cvT.emptyListDetail}
              </div>
            )}
          </section>
        </div>
      </main>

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

function toStructuredDemoError(err) {
  return {
    code: err?.code || 'VALIDATION_FAILED',
    isNameInvalid: err?.code === 'VALIDATION_FAILED',
    replacementTemplateId: err?.replacementTemplateId || null,
    replacementTemplateCode: err?.replacementTemplateCode || null,
    retryable: false,
  };
}

function toStructuredApiError(err) {
  if (err?.isLanguageUnsupported) {
    return { code: 'TEMPLATE_LANGUAGE_UNSUPPORTED', retryable: false };
  }
  if (err?.isTemplateDeprecated) {
    return {
      code: 'TEMPLATE_DEPRECATED',
      replacementTemplateId: err.replacementTemplateId || null,
      replacementTemplateCode: err.replacementTemplateCode || null,
      retryable: false,
    };
  }
  if (err?.isNoConfirmedFacts) {
    return { code: 'PROFILE_NO_CONFIRMED_FACTS', retryable: false };
  }
  if (err?.isIdempotencyConflict) {
    return { code: 'IDEMPOTENCY_CONFLICT', retryable: false };
  }
  if (err?.isUnauthorized) {
    return { code: 'UNAUTHORIZED', retryable: false };
  }
  if (err?.isForbidden) {
    return { code: 'FORBIDDEN', retryable: false };
  }
  if (err?.isNotFound) {
    return { code: 'NOT_FOUND', retryable: false };
  }
  if (err?.isNetworkError) {
    return { code: 'NETWORK_ERROR', retryable: true };
  }
  if (err?.isValidationError) {
    return { code: err?.code || 'VALIDATION_FAILED', isNameInvalid: true, retryable: false };
  }
  return {
    code: err?.code || 'UNKNOWN_ERROR',
    retryable: Boolean(err?.retryable),
  };
}

function resolveErrorBanner(state, errorsT) {
  switch (state.code) {
    case 'TEMPLATE_LANGUAGE_UNSUPPORTED':
      return {
        code: state.code,
        title: errorsT.languageUnsupportedTitle,
        detail: errorsT.languageUnsupportedDetail,
        retryable: false,
      };
    case 'TEMPLATE_DEPRECATED':
      return {
        code: state.code,
        title: errorsT.templateDeprecatedTitle,
        detail: errorsT.templateDeprecatedDetail,
        replacementTemplateId: state.replacementTemplateId || null,
        replacementTemplateCode: state.replacementTemplateCode || null,
        retryable: false,
      };
    case 'PROFILE_NO_CONFIRMED_FACTS':
      return {
        code: state.code,
        title: errorsT.noConfirmedFactsTitle,
        detail: errorsT.noConfirmedFactsDetail,
        retryable: false,
      };
    case 'IDEMPOTENCY_CONFLICT':
      return {
        code: state.code,
        title: errorsT.idempotencyConflictTitle,
        detail: errorsT.idempotencyConflictDetail,
        retryable: false,
      };
    case 'UNAUTHORIZED':
      return {
        code: state.code,
        title: errorsT.unauthorizedTitle,
        detail: errorsT.unauthorizedDetail,
        retryable: false,
      };
    case 'FORBIDDEN':
      return {
        code: state.code,
        title: errorsT.forbiddenTitle,
        detail: errorsT.forbiddenDetail,
        retryable: false,
      };
    case 'NOT_FOUND':
      return {
        code: state.code,
        title: errorsT.notFoundTitle,
        detail: errorsT.notFoundDetail,
        retryable: false,
      };
    case 'NETWORK_ERROR':
      return {
        code: state.code,
        title: errorsT.networkTitle,
        detail: errorsT.networkDetail,
        retryable: true,
      };
    default:
      return {
        code: state.code || 'UNKNOWN_ERROR',
        title: errorsT.genericTitle,
        detail: state.isNameInvalid ? errorsT.nameInvalid : errorsT.genericDetail,
        retryable: Boolean(state.retryable),
      };
  }
}
