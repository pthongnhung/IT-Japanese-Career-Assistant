import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  CERTIFICATION_STATUSES,
  DEV_DEMO_PROFILE_SESSION_KEY,
  PROJECT_CATEGORIES,
  buildProfilePutPayload,
  computeAchievedSummary,
  createDevDemoProfileState,
  detectDraftContradictions,
  generateClientUuid,
  isValidHttpsUrl,
  validateCertificationDraft,
  validateProjectDraft,
  validateWorkExperienceDraft,
} from '../constants/profile.js';
import { usePreferences } from '../hooks/usePreferences.js';
import {
  ProfileApiError,
  buildProfileRequestSignature,
  fetchCurrentProfile,
  generateProfileIdempotencyKey,
  saveProfile,
} from '../services/profileApi.js';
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

const EMPTY_PROJECT_FORM = Object.freeze({
  id: null,
  projectKey: '',
  name: '',
  projectCategory: 'TEAM',
  teamSize: '2',
  roleName: '',
  startDate: '',
  endDate: '',
  contribution: '',
  result: '',
  evidenceUrl: '',
  technologiesText: '',
  confirmed: false,
});

const EMPTY_CERT_FORM = Object.freeze({
  id: null,
  factKey: '',
  name: '',
  level: '',
  status: 'ACHIEVED',
  issuer: '',
  date: '',
  evidenceUrl: '',
  confirmed: false,
});

const EMPTY_WORK_FORM = Object.freeze({
  id: null,
  company: '',
  role: '',
  startDate: '',
  endDate: '',
  description: '',
  evidenceUrl: '',
  confirmed: true,
});

function readDevDemoSession() {
  if (!import.meta.env.DEV || typeof window === 'undefined') {
    return null;
  }
  try {
    const raw = window.sessionStorage.getItem(DEV_DEMO_PROFILE_SESSION_KEY);
    if (!raw) {
      return createDevDemoProfileState();
    }
    const parsed = JSON.parse(raw);
    if (parsed && typeof parsed === 'object' && Array.isArray(parsed.projects)) {
      return parsed;
    }
  } catch {
    // fallback to default demo state
  }
  return createDevDemoProfileState();
}

function writeDevDemoSession(state) {
  if (!import.meta.env.DEV || typeof window === 'undefined') {
    return;
  }
  try {
    window.sessionStorage.setItem(DEV_DEMO_PROFILE_SESSION_KEY, JSON.stringify(state));
  } catch {
    // ignore storage quota errors in DEV sandbox
  }
}

function extractUrlFromSections(sections, fieldName) {
  if (!Array.isArray(sections)) {
    return '';
  }
  const found = sections.find((s) => s?.field === fieldName);
  if (!found?.value) {
    return '';
  }
  try {
    const parsed = JSON.parse(found.value);
    return typeof parsed?.url === 'string' ? parsed.url : '';
  } catch {
    return typeof found.value === 'string' && found.value.startsWith('https://') ? found.value : '';
  }
}

function mapErrorText(code, validationLabels) {
  switch (code) {
    case 'REQUIRED':
      return validationLabels.required;
    case 'TOO_LONG':
      return validationLabels.tooLong;
    case 'INVALID':
      return validationLabels.invalidTeamSize;
    case 'INVALID_HTTPS':
      return validationLabels.invalidHttps;
    case 'INVALID_DATE':
      return validationLabels.invalidDate;
    case 'BEFORE_START':
      return validationLabels.endBeforeStart;
    default:
      return null;
  }
}

/**
 * Trang “Hồ sơ & Dự án” (T006 — FR-PRO-002, UC-005, AUX-006, API-012, BR-004/007/030/031, TC-023, TC-024).
 *
 * - Tuân theo 2 mẫu Google Stitch đã thiết kế (Desktop VI 260cb6d8e09444f9be55d8777cf5a6e3
 *   & Mobile JA 863b7569ea954f0c819351c60dbd7c9c) và Design System Pine Teal & Warm Stone.
 * - Tách biệt tuyệt đối dự án học tập/cá nhân/nhóm khỏi kinh nghiệm làm việc (TC-023).
 * - Phân tách chứng chỉ Đã đạt / Đang chờ kết quả / Dự kiến; lọc chặt Dữ kiện đã đạt (TC-024).
 * - Tách bạch chế độ xem thử DEV (?demo=1 chỉ trong Vite DEV) với luồng API thật (chờ JWT T029).
 */
export default function ProfilePage({
  isDemoPreview = false,
  authSession = null,
  onNavigateToTarget = null,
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

  const p = t.profile;
  const effectiveDemo = Boolean(import.meta.env.DEV && isDemoPreview);

  const [activeTab, setActiveTab] = useState('projects');
  const [isLoadingInitial, setIsLoadingInitial] = useState(Boolean(authSession?.accessToken));
  const [isSettingsOpen, setIsSettingsOpen] = useState(false);

  // Dữ liệu hồ sơ hiện hành
  const [revision, setRevision] = useState(0);
  const [etag, setEtag] = useState(null);
  const [versions, setVersions] = useState([]);
  const [projects, setProjects] = useState([]);
  const [certifications, setCertifications] = useState([]);
  const [workExperiences, setWorkExperiences] = useState([]);
  const [githubUrl, setGithubUrl] = useState('');
  const [portfolioUrl, setPortfolioUrl] = useState('');
  const [hasUnsavedChanges, setHasUnsavedChanges] = useState(false);

  // Biểu mẫu con (giữ nguyên bản nháp khi đổi VI <-> JA theo I18N-04)
  const [projectForm, setProjectForm] = useState(() => ({ ...EMPTY_PROJECT_FORM }));
  const [projectErrors, setProjectErrors] = useState({});
  const [certForm, setCertForm] = useState(() => ({ ...EMPTY_CERT_FORM }));
  const [certErrors, setCertErrors] = useState({});
  const [workForm, setWorkForm] = useState(() => ({ ...EMPTY_WORK_FORM }));
  const [workErrors, setWorkErrors] = useState({});
  const [linkErrors, setLinkErrors] = useState({});

  // Trạng thái lưu & xung đột 412
  const [isSaving, setIsSaving] = useState(false);
  const [saveFeedback, setSaveFeedback] = useState(null);
  const [conflictServerState, setConflictServerState] = useState(null);

  const settingsButtonRef = useRef(null);
  const isSubmittingRef = useRef(false);
  const pendingIdempotencyRef = useRef({ signature: null, key: null });

  const applyProfileData = useCallback((data, nextEtag) => {
    setRevision(Number.isInteger(data?.revision) ? data.revision : 0);
    setEtag(nextEtag || (data?.revision >= 1 ? `"v${data.revision}"` : null));
    setVersions(Array.isArray(data?.versions) ? data.versions : []);
    setProjects(Array.isArray(data?.projects) ? data.projects : []);
    setCertifications(Array.isArray(data?.certifications) ? data.certifications : []);
    setWorkExperiences(Array.isArray(data?.workExperiences) ? data.workExperiences : []);
    setGithubUrl(
      typeof data?.githubUrl === 'string'
        ? data.githubUrl
        : extractUrlFromSections(data?.sections, 'GITHUB')
    );
    setPortfolioUrl(
      typeof data?.portfolioUrl === 'string'
        ? data.portfolioUrl
        : extractUrlFromSections(data?.sections, 'PORTFOLIO')
    );
    setHasUnsavedChanges(false);
  }, []);

  // Khởi tạo dữ liệu: DEV demo (từ sessionStorage) HOẶC gọi GET /api/v1/me/profile khi có authSession
  useEffect(() => {
    let cancelled = false;

    if (effectiveDemo) {
      const demo = readDevDemoSession();
      if (demo && !cancelled) {
        applyProfileData(demo, demo.etag);
      }
      setIsLoadingInitial(false);
      return () => {
        cancelled = true;
      };
    }

    if (!authSession?.accessToken) {
      setIsLoadingInitial(false);
      return () => {
        cancelled = true;
      };
    }

    setIsLoadingInitial(true);
    fetchCurrentProfile({
      accessToken: authSession.accessToken,
      baseUrl: authSession.baseUrl,
      fetchImpl,
    })
      .then(({ data, etag: serverEtag }) => {
        if (!cancelled) {
          applyProfileData(data, serverEtag);
        }
      })
      .catch((err) => {
        if (!cancelled) {
          if (err instanceof ProfileApiError && err.isNetworkError) {
            setSaveFeedback({ type: 'NETWORK' });
          } else if (err instanceof ProfileApiError && err.isUnauthorized) {
            setSaveFeedback({ type: 'UNAUTHORIZED' });
          } else if (err instanceof ProfileApiError && err.isForbidden) {
            setSaveFeedback({ type: 'FORBIDDEN' });
          } else if (err instanceof ProfileApiError && err.isNotFound) {
            setSaveFeedback({ type: 'NOT_FOUND' });
          } else {
            setSaveFeedback({ type: 'SERVER' });
          }
        }
      })
      .finally(() => {
        if (!cancelled) {
          setIsLoadingInitial(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [effectiveDemo, authSession?.accessToken, authSession?.baseUrl, fetchImpl, applyProfileData]);

  const achievedSummary = useMemo(
    () => computeAchievedSummary({ projects, certifications, workExperiences }),
    [projects, certifications, workExperiences]
  );

  const draftContradictions = useMemo(
    () => detectDraftContradictions({ projects, certifications }),
    [projects, certifications]
  );

  const handleSaveProjectForm = (event) => {
    event.preventDefault();
    const parsedSize = Number(projectForm.teamSize);
    const check = validateProjectDraft({ ...projectForm, teamSize: parsedSize });
    if (!check.isValid) {
      setProjectErrors(check.errors);
      return;
    }

    const technologies = (projectForm.technologiesText || '')
      .split(',')
      .map((item) => item.trim())
      .filter(Boolean);

    const nextItem = {
      id: projectForm.id || generateClientUuid(),
      projectKey: projectForm.projectKey || '',
      name: projectForm.name.trim(),
      projectCategory: projectForm.projectCategory,
      teamSize: parsedSize,
      roleName: projectForm.roleName.trim(),
      startDate: projectForm.startDate.trim(),
      endDate: projectForm.endDate.trim(),
      contribution: projectForm.contribution.trim(),
      result: projectForm.result.trim(),
      evidenceUrl: projectForm.evidenceUrl.trim(),
      technologies,
      confirmed: Boolean(projectForm.confirmed),
      locator: 'manual',
    };

    setProjects((prev) =>
      projectForm.id ? prev.map((item) => (item.id === projectForm.id ? nextItem : item)) : [...prev, nextItem]
    );
    setProjectForm({ ...EMPTY_PROJECT_FORM });
    setProjectErrors({});
    setHasUnsavedChanges(true);
    setSaveFeedback(null);
  };

  const handleEditProject = (item) => {
    setProjectForm({
      id: item.id,
      projectKey: item.projectKey || '',
      name: item.name || '',
      projectCategory: item.projectCategory || 'TEAM',
      teamSize: String(item.teamSize || 1),
      roleName: item.roleName || '',
      startDate: item.startDate || '',
      endDate: item.endDate || '',
      contribution: item.contribution || '',
      result: item.result || '',
      evidenceUrl: item.evidenceUrl || '',
      technologiesText: Array.isArray(item.technologies) ? item.technologies.join(', ') : '',
      confirmed: Boolean(item.confirmed),
    });
    setProjectErrors({});
    setActiveTab('projects');
  };

  const handleDeleteProject = (id) => {
    setProjects((prev) => prev.filter((item) => item.id !== id));
    if (projectForm.id === id) {
      setProjectForm({ ...EMPTY_PROJECT_FORM });
    }
    setHasUnsavedChanges(true);
    setSaveFeedback(null);
  };

  const handleSaveCertForm = (event) => {
    event.preventDefault();
    const check = validateCertificationDraft(certForm);
    if (!check.isValid) {
      setCertErrors(check.errors);
      return;
    }

    const nextCert = {
      id: certForm.id || generateClientUuid(),
      factKey: certForm.factKey || '',
      name: certForm.name.trim(),
      level: certForm.level.trim(),
      status: certForm.status,
      issuer: certForm.issuer.trim(),
      date: certForm.date.trim(),
      evidenceUrl: certForm.evidenceUrl.trim(),
      confirmed: Boolean(certForm.confirmed),
      locator: 'manual',
    };

    setCertifications((prev) =>
      certForm.id ? prev.map((item) => (item.id === certForm.id ? nextCert : item)) : [...prev, nextCert]
    );
    setCertForm({ ...EMPTY_CERT_FORM });
    setCertErrors({});
    setHasUnsavedChanges(true);
    setSaveFeedback(null);
  };

  const handleEditCert = (item) => {
    setCertForm({
      id: item.id,
      factKey: item.factKey || '',
      name: item.name || '',
      level: item.level || '',
      status: item.status || 'ACHIEVED',
      issuer: item.issuer || '',
      date: item.date || '',
      evidenceUrl: item.evidenceUrl || '',
      confirmed: Boolean(item.confirmed),
    });
    setCertErrors({});
    setActiveTab('certifications');
  };

  const handleDeleteCert = (id) => {
    setCertifications((prev) => prev.filter((item) => item.id !== id));
    if (certForm.id === id) {
      setCertForm({ ...EMPTY_CERT_FORM });
    }
    setHasUnsavedChanges(true);
    setSaveFeedback(null);
  };

  const handleAddWorkExperience = (event) => {
    event.preventDefault();
    const check = validateWorkExperienceDraft(workForm);
    if (!check.isValid) {
      setWorkErrors(check.errors);
      return;
    }
    const nextWork = {
      id: generateClientUuid(),
      company: workForm.company.trim(),
      role: workForm.role.trim(),
      startDate: workForm.startDate.trim(),
      endDate: workForm.endDate.trim(),
      description: workForm.description.trim(),
      evidenceUrl: workForm.evidenceUrl.trim(),
      confirmed: Boolean(workForm.confirmed),
      locator: 'manual',
    };
    setWorkExperiences((prev) => [...prev, nextWork]);
    setWorkForm({ ...EMPTY_WORK_FORM });
    setWorkErrors({});
    setHasUnsavedChanges(true);
    setSaveFeedback(null);
  };

  const handleDeleteWork = (id) => {
    setWorkExperiences((prev) => prev.filter((item) => item.id !== id));
    setHasUnsavedChanges(true);
    setSaveFeedback(null);
  };

  const handleSaveProfileVersion = async (overrideEtag = null) => {
    if (isSubmittingRef.current) {
      return;
    }

    const nextLinkErrors = {};
    if (githubUrl.trim() && !isValidHttpsUrl(githubUrl)) {
      nextLinkErrors.githubUrl = 'INVALID_HTTPS';
    }
    if (portfolioUrl.trim() && !isValidHttpsUrl(portfolioUrl)) {
      nextLinkErrors.portfolioUrl = 'INVALID_HTTPS';
    }
    if (Object.keys(nextLinkErrors).length > 0) {
      setLinkErrors(nextLinkErrors);
      setActiveTab('experience');
      return;
    }
    setLinkErrors({});

    // Chế độ xem thử DEV (?demo=1): tạo phiên bản giả lập bất biến trong sessionStorage (KHÔNG gửi PUT thật)
    if (effectiveDemo) {
      const nextRev = revision + 1;
      const nextId = generateClientUuid();
      const nowIso = new Date().toISOString();
      const nextVersions = [
        {
          profileVersionId: nextId,
          revision: nextRev,
          parentId: versions[0]?.profileVersionId || null,
          current: true,
          createdAt: nowIso,
        },
        ...versions.map((v) => ({ ...v, current: false })),
      ];
      const nextState = {
        profileVersionId: nextId,
        revision: nextRev,
        etag: `"v${nextRev}"`,
        parentId: versions[0]?.profileVersionId || null,
        updatedAt: nowIso,
        projects,
        workExperiences,
        certifications,
        githubUrl: githubUrl.trim(),
        portfolioUrl: portfolioUrl.trim(),
        versions: nextVersions,
      };
      writeDevDemoSession(nextState);
      setRevision(nextRev);
      setEtag(`"v${nextRev}"`);
      setVersions(nextVersions);
      setHasUnsavedChanges(false);
      setConflictServerState(null);
      setSaveFeedback({ type: 'SAVED_DEMO', revision: nextRev });
      return;
    }

    // Chưa có phiên tài khoản đã xác minh (chờ T029): không gọi PUT trái phép
    if (!authSession?.accessToken) {
      setSaveFeedback({ type: 'UNAUTHORIZED' });
      return;
    }

    isSubmittingRef.current = true;
    setIsSaving(true);
    setSaveFeedback(null);

    const payload = buildProfilePutPayload({
      projects,
      certifications,
      workExperiences,
      githubUrl,
      portfolioUrl,
    });
    const effectiveEtag = overrideEtag || etag;
    const isCreate = !effectiveEtag;

    const signature = buildProfileRequestSignature({
      payload,
      isCreate,
      etag: effectiveEtag,
    });

    let idempotencyKey;
    if (
      pendingIdempotencyRef.current.signature === signature &&
      pendingIdempotencyRef.current.key
    ) {
      idempotencyKey = pendingIdempotencyRef.current.key;
    } else {
      idempotencyKey = generateProfileIdempotencyKey();
      pendingIdempotencyRef.current = { signature, key: idempotencyKey };
    }

    try {
      const saved = await saveProfile({
        payload,
        isCreate,
        etag: effectiveEtag,
        idempotencyKey,
        accessToken: authSession.accessToken,
        baseUrl: authSession.baseUrl,
        fetchImpl,
      });

      pendingIdempotencyRef.current = { signature: null, key: null };
      setConflictServerState(null);
      setRevision(saved.revision);
      setEtag(saved.etag);
      setVersions((prev) => [
        {
          profileVersionId: saved.profileVersionId,
          revision: saved.revision,
          parentId: saved.parentId || null,
          current: true,
          createdAt: new Date().toISOString(),
        },
        ...prev.map((v) => ({ ...v, current: false })),
      ]);
      setHasUnsavedChanges(false);
      setSaveFeedback({ type: 'SAVED_REAL', revision: saved.revision });
    } catch (err) {
      if (err instanceof ProfileApiError) {
        if (err.isVersionConflict) {
          pendingIdempotencyRef.current = { signature: null, key: null };
          setSaveFeedback({ type: 'CONFLICT_412' });
          // Tải bản mới nhất để hiển thị so sánh 2 giá trị theo FR-PRO-002 / BR-030
          try {
            const latest = await fetchCurrentProfile({
              accessToken: authSession.accessToken,
              baseUrl: authSession.baseUrl,
              fetchImpl,
            });
            setConflictServerState({ data: latest.data, etag: latest.etag });
          } catch {
            setConflictServerState(null);
          }
        } else if (err.isIdempotencyConflict) {
          pendingIdempotencyRef.current = { signature: null, key: null };
          setSaveFeedback({ type: 'CONFLICT_409' });
        } else if (err.isValidationError) {
          pendingIdempotencyRef.current = { signature: null, key: null };
          setSaveFeedback({ type: 'VALIDATION' });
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
          setSaveFeedback({ type: 'NETWORK' });
        } else {
          setSaveFeedback({ type: 'SERVER' });
        }
      } else {
        setSaveFeedback({ type: 'SERVER' });
      }
    } finally {
      isSubmittingRef.current = false;
      setIsSaving(false);
    }
  };

  const handleUseServerVersion = () => {
    if (!conflictServerState?.data) {
      return;
    }
    applyProfileData(conflictServerState.data, conflictServerState.etag);
    setConflictServerState(null);
    setSaveFeedback(null);
  };

  const handleRetryWithLatestEtag = () => {
    if (!conflictServerState?.etag) {
      return;
    }
    handleSaveProfileVersion(conflictServerState.etag);
  };

  const handleNavigateTarget = () => {
    if (typeof onNavigateToTarget === 'function') {
      onNavigateToTarget();
      return;
    }
    if (typeof window !== 'undefined') {
      const targetUrl = effectiveDemo ? '/onboarding/target?demo=1' : '/onboarding/target';
      window.location.assign(targetUrl);
    }
  };

  const tabs = [
    { id: 'projects', label: `${p.tabs.projects} (${projects.length})` },
    { id: 'certifications', label: `${p.tabs.certifications} (${certifications.length})` },
    { id: 'experience', label: p.tabs.experience },
    { id: 'achieved', label: `${p.tabs.achieved} (${achievedSummary.totalAchievedCount})` },
  ];

  const inputBaseClass =
    'w-full rounded-[10px] border border-[#DCE3DF] bg-[#FFFFFF] px-3 py-2 text-sm text-[#203432] placeholder:text-[#7D918D] focus:border-[#285C57] focus:outline-none focus:ring-2 focus:ring-[#285C57]/20';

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

      <main className="mx-auto max-w-[1120px] space-y-4 px-4 py-4 sm:space-y-5 sm:px-6 sm:py-6">
        {/* Cảnh báo lỗi tải gói ngôn ngữ từ Header (TC-020) */}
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

        {/* Banner chế độ xem thử DEV (?demo=1 — tắt hoàn toàn ở production build) */}
        {effectiveDemo && (
          <div
            role="status"
            data-testid="profile-demo-banner"
            className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-[#E6D5B8] bg-[#FBF6EE] px-4 py-2.5 text-xs text-[#203432]"
          >
            <span className="flex items-center gap-2 font-medium text-[#92601D]">
              <InfoCircleIcon className="h-4 w-4 shrink-0 text-[#92601D]" />
              <span>{p.demoBanner}</span>
            </span>
            <span className="text-[#526763]">{p.demoBannerHint}</span>
          </div>
        )}

        {/* Hàng tiêu đề trang & Hành động chính */}
        <section className="flex flex-col gap-3 lg:flex-row lg:items-start lg:justify-between">
          <div className="min-w-0">
            <div className="flex flex-wrap items-center gap-2.5">
              <h1
                data-testid="profile-page-heading"
                className="text-[21px] font-semibold tracking-tight text-[#203432] sm:text-[26px]"
              >
                {p.pageTitle}
              </h1>
              <span
                data-testid="profile-version-badge"
                className="inline-flex items-center rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-2.5 py-1 font-mono text-xs font-medium text-[#526763]"
              >
                {p.versionBadge(revision)}
              </span>
              {hasUnsavedChanges && (
                <span
                  data-testid="profile-unsaved-badge"
                  className="inline-flex items-center rounded-lg border border-[#E6D5B8] bg-[#FBF6EE] px-2.5 py-1 text-xs font-medium text-[#92601D]"
                >
                  {p.unsavedBadge}
                </span>
              )}
            </div>
            <p className="mt-1 text-sm text-[#526763]">{p.pageSubtitle}</p>
          </div>

          <div className="flex flex-col gap-2 sm:flex-row sm:items-center">
            <button
              type="button"
              data-testid="profile-go-target-btn"
              onClick={handleNavigateTarget}
              className="inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center rounded-[10px] border border-[#DCE3DF] bg-[#FAFBF8] px-4 text-sm font-medium text-[#203432] transition-colors hover:bg-[#E8EFEB] sm:h-[42px] sm:min-h-0 sm:w-auto"
            >
              {p.goToTargetButton}
            </button>
            <button
              type="button"
              data-testid="profile-save-version-btn"
              disabled={isSaving || isLoadingInitial}
              onClick={() => handleSaveProfileVersion()}
              className="inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center gap-2 rounded-[10px] bg-[#285C57] px-4 text-sm font-medium text-white transition-colors hover:bg-[#204A46] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] disabled:cursor-not-allowed disabled:opacity-65 sm:h-[42px] sm:min-h-0 sm:w-auto"
            >
              {isSaving ? <SpinnerIcon className="h-4 w-4 animate-spin" /> : <CheckIcon className="h-4 w-4" />}
              <span>{isSaving ? p.savingProfileButton : p.saveProfileButton}</span>
            </button>
          </div>
        </section>

        {/* Phản hồi lưu / Lỗi / Xung đột 412 (giữ nguyên bản nháp) */}
        {saveFeedback && (
          <section
            role={saveFeedback.type.startsWith('SAVED') ? 'status' : 'alert'}
            data-testid="profile-save-feedback"
            data-feedback-type={saveFeedback.type}
            className={`rounded-xl border px-4 py-3 text-sm ${
              saveFeedback.type.startsWith('SAVED')
                ? 'border-[#C8DFD4] bg-[#E8EFEB] text-[#203432]'
                : saveFeedback.type === 'CONFLICT_412' || saveFeedback.type === 'UNAUTHORIZED'
                  ? 'border-[#E6D5B8] bg-[#FBF6EE] text-[#203432]'
                  : 'border-[#E8CACA] bg-[#FBF3F3] text-[#203432]'
            }`}
          >
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div className="flex min-w-0 items-start gap-2.5">
                {saveFeedback.type.startsWith('SAVED') ? (
                  <CheckCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#287052]" />
                ) : saveFeedback.type === 'CONFLICT_412' || saveFeedback.type === 'UNAUTHORIZED' ? (
                  <AlertTriangleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#92601D]" />
                ) : (
                  <XCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#B34F4F]" />
                )}
                <div className="min-w-0">
                  <p className="font-medium">
                    {saveFeedback.type === 'SAVED_DEMO' || saveFeedback.type === 'SAVED_REAL'
                      ? p.feedback.savedTitle(saveFeedback.revision)
                      : saveFeedback.type === 'UNAUTHORIZED'
                        ? p.feedback.authRequiredTitle
                        : saveFeedback.type === 'CONFLICT_412'
                          ? p.feedback.conflict412Title
                          : saveFeedback.type === 'CONFLICT_409'
                            ? p.feedback.idempotencyConflictTitle
                            : saveFeedback.type === 'FORBIDDEN'
                              ? p.feedback.forbiddenTitle
                              : saveFeedback.type === 'NOT_FOUND'
                                ? p.feedback.notFoundTitle
                                : saveFeedback.type === 'VALIDATION'
                                ? p.feedback.validationTitle
                                : saveFeedback.type === 'NETWORK'
                                  ? p.feedback.networkTitle
                                  : p.feedback.serverTitle}
                  </p>
                  <p className="mt-0.5 text-[13px] text-[#526763]">
                    {saveFeedback.type === 'SAVED_DEMO'
                      ? p.feedback.savedDemoDetail
                      : saveFeedback.type === 'SAVED_REAL'
                        ? p.feedback.savedRealDetail
                        : saveFeedback.type === 'UNAUTHORIZED'
                          ? p.feedback.authRequiredDetail
                          : saveFeedback.type === 'CONFLICT_412'
                            ? p.feedback.conflict412Detail
                            : saveFeedback.type === 'CONFLICT_409'
                              ? p.feedback.idempotencyConflictDetail
                              : saveFeedback.type === 'FORBIDDEN'
                                ? p.feedback.forbiddenDetail
                                : saveFeedback.type === 'NOT_FOUND'
                                  ? p.feedback.notFoundDetail
                                  : saveFeedback.type === 'VALIDATION'
                                  ? p.feedback.validationDetail
                                  : saveFeedback.type === 'NETWORK'
                                    ? p.feedback.networkDetail
                                    : p.feedback.serverDetail}
                  </p>
                </div>
              </div>

              {(saveFeedback.type === 'NETWORK' ||
                saveFeedback.type === 'SERVER' ||
                saveFeedback.type === 'CONFLICT_409') && (
                <button
                  type="button"
                  data-testid="profile-retry-save-btn"
                  onClick={() => handleSaveProfileVersion()}
                  className="inline-flex min-h-[36px] shrink-0 cursor-pointer items-center rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3 text-xs font-medium text-[#285C57] hover:bg-[#E8EFEB]"
                >
                  {p.feedback.retryButton}
                </button>
              )}
            </div>

            {/* Khung đối chiếu 2 giá trị khi gặp xung đột phiên bản HTTP 412 (FR-PRO-002 & BR-030) */}
            {saveFeedback.type === 'CONFLICT_412' && conflictServerState?.data && (
              <div
                data-testid="profile-conflict-compare"
                className="mt-3 grid gap-3 border-t border-[#E6D5B8] pt-3 sm:grid-cols-2"
              >
                <div className="rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] p-3 text-xs">
                  <p className="font-semibold text-[#203432]">{p.feedback.draftCompareLabel}</p>
                  <p className="mt-1 text-[#526763]">
                    {p.tabs.projects}: {projects.length} · {p.tabs.certifications}:{' '}
                    {certifications.length}
                  </p>
                </div>
                <div className="rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] p-3 text-xs">
                  <p className="font-semibold text-[#203432]">
                    {p.feedback.serverCompareLabel} (v{conflictServerState.data.revision})
                  </p>
                  <p className="mt-1 text-[#526763]">
                    {p.tabs.projects}: {conflictServerState.data.projects?.length ?? 0} ·{' '}
                    {p.tabs.certifications}: {conflictServerState.data.certifications?.length ?? 0}
                  </p>
                </div>
                <div className="flex flex-wrap gap-2 sm:col-span-2">
                  <button
                    type="button"
                    data-testid="profile-conflict-use-server-btn"
                    onClick={handleUseServerVersion}
                    className="inline-flex min-h-[40px] cursor-pointer items-center rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3 text-xs font-medium text-[#203432] hover:bg-[#E8EFEB]"
                  >
                    {p.feedback.useServerButton}
                  </button>
                  <button
                    type="button"
                    data-testid="profile-conflict-retry-latest-btn"
                    onClick={handleRetryWithLatestEtag}
                    className="inline-flex min-h-[40px] cursor-pointer items-center rounded-lg bg-[#285C57] px-3 text-xs font-medium text-white hover:bg-[#204A46]"
                  >
                    {p.feedback.retryWithLatestEtagButton}
                  </button>
                </div>
              </div>
            )}
          </section>
        )}

        {/* Cảnh báo mâu thuẫn dữ kiện (FR-PRO-002) */}
        {draftContradictions.length > 0 && (
          <section
            role="status"
            data-testid="profile-contradictions-banner"
            className="rounded-xl border border-[#E6D5B8] bg-[#FBF6EE] px-4 py-3 text-xs text-[#203432]"
          >
            <div className="flex items-center gap-2 font-semibold text-[#92601D]">
              <AlertTriangleIcon className="h-4 w-4 shrink-0" />
              <span>{p.contradictions.title}</span>
            </div>
            <ul className="mt-1.5 list-disc space-y-1 pl-5 text-[#526763]">
              {draftContradictions.map((item, idx) => (
                <li key={`${item.code}-${idx}`}>{p.contradictions[item.code] || item.code}</li>
              ))}
            </ul>
          </section>
        )}

        {/* Thanh 4 tab gọn gàng (tự xuống dòng trên Mobile hẹp — không tràn ngang) */}
        <nav
          role="tablist"
          aria-label={p.pageTitle}
          className="flex flex-wrap gap-2 border-b border-[#DCE3DF] pb-3"
        >
          {tabs.map((tab) => {
            const selected = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                type="button"
                role="tab"
                data-testid={`profile-tab-${tab.id}`}
                aria-selected={selected}
                onClick={() => setActiveTab(tab.id)}
                className={`inline-flex min-h-[44px] cursor-pointer items-center gap-1.5 rounded-full border px-3.5 text-sm font-medium transition-colors sm:min-h-[38px] ${
                  selected
                    ? 'border-[#285C57] bg-[#E8EFEB] text-[#285C57]'
                    : 'border-[#DCE3DF] bg-[#FAFBF8] text-[#526763] hover:bg-[#E8EFEB]/60 hover:text-[#203432]'
                }`}
              >
                {selected && <CheckIcon className="h-3.5 w-3.5 shrink-0" />}
                <span>{tab.label}</span>
              </button>
            );
          })}
        </nav>

        {/* Trạng thái đang tải lần đầu */}
        {isLoadingInitial ? (
          <div
            role="status"
            data-testid="profile-loading-state"
            className="flex items-center justify-center gap-2.5 rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] px-4 py-12 text-sm text-[#526763]"
          >
            <SpinnerIcon className="h-4 w-4 text-[#285C57]" />
            <span>{p.loadingText}</span>
          </div>
        ) : activeTab === 'projects' ? (
          /* ================= TAB 1: DỰ ÁN (Tách biệt kinh nghiệm làm việc — TC-023) ================= */
          <div className="grid gap-5 lg:grid-cols-[minmax(0,1.15fr)_minmax(0,0.85fr)] lg:items-start">
            {/* Cột trái: Thông báo tách biệt + Danh sách dự án */}
            <div className="min-w-0 space-y-3.5">
              <div
                data-testid="projects-separation-notice"
                className="flex items-start gap-2.5 rounded-xl border border-[#DCE3DF] bg-[#E8EFEB] px-4 py-3 text-[13px] text-[#203432]"
              >
                <InfoCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#285C57]" />
                <span>{p.projects.separationNotice}</span>
              </div>

              {projects.length === 0 ? (
                <div
                  data-testid="projects-empty-state"
                  className="rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] px-5 py-8 text-center"
                >
                  <p className="text-sm font-semibold text-[#203432]">{p.projects.emptyTitle}</p>
                  <p className="mt-1 text-[13px] text-[#526763]">{p.projects.emptyDetail}</p>
                </div>
              ) : (
                <div className="space-y-3" data-testid="projects-list">
                  {projects.map((item) => (
                    <article
                      key={item.id}
                      data-testid={`project-card-${item.id}`}
                      className="rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4 sm:p-5"
                    >
                      <div className="flex flex-wrap items-start justify-between gap-2">
                        <div className="min-w-0">
                          <div className="flex flex-wrap items-center gap-2">
                            <h2 className="text-base font-semibold text-[#203432] break-words">
                              {item.name}
                            </h2>
                            {item.projectCategory && (
                              <span className="inline-flex items-center rounded-full border border-[#DCE3DF] bg-[#F2F3EF] px-2.5 py-0.5 text-xs font-medium text-[#526763]">
                                {p.projects.categoryBadges[item.projectCategory] ||
                                  item.projectCategory}
                              </span>
                            )}
                          </div>
                          <p className="mt-1 text-[13px] text-[#526763]">
                            {p.projects.teamSizeSuffix(item.teamSize || 1)}
                            {item.roleName ? ` · ${item.roleName}` : ''}
                            {item.startDate || item.endDate
                              ? ` · ${item.startDate || '...'} – ${item.endDate || '...'}`
                              : ''}
                          </p>
                        </div>

                        <span
                          className={`inline-flex shrink-0 items-center gap-1 rounded-full px-2.5 py-1 text-xs font-medium ${
                            item.confirmed
                              ? 'bg-[#E8EFEB] text-[#287052]'
                              : 'bg-[#FBF6EE] text-[#92601D]'
                          }`}
                        >
                          {item.confirmed ? (
                            <CheckCircleIcon className="h-3.5 w-3.5" />
                          ) : (
                            <AlertTriangleIcon className="h-3.5 w-3.5" />
                          )}
                          <span>
                            {item.confirmed ? p.projects.confirmedBadge : p.projects.unconfirmedBadge}
                          </span>
                        </span>
                      </div>

                      <p className="mt-3 text-sm leading-relaxed text-[#203432] break-words">
                        {item.contribution}
                      </p>

                      {item.result && (
                        <p className="mt-2 rounded-lg bg-[#F2F3EF] px-3 py-2 text-[13px] text-[#526763] break-words">
                          <span className="font-medium text-[#203432]">{p.projects.resultLabel}: </span>
                          {item.result}
                        </p>
                      )}

                      {Array.isArray(item.technologies) && item.technologies.length > 0 && (
                        <div className="mt-2.5 flex flex-wrap gap-1.5">
                          {item.technologies.map((tech) => (
                            <span
                              key={tech}
                              className="rounded-md border border-[#DCE3DF] bg-[#F2F3EF] px-2 py-0.5 font-mono text-xs text-[#526763]"
                            >
                              {tech}
                            </span>
                          ))}
                        </div>
                      )}

                      <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-[#DCE3DF] pt-3">
                        {item.evidenceUrl ? (
                          <a
                            href={item.evidenceUrl}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="inline-flex min-w-0 max-w-full items-center gap-1.5 rounded-lg border border-[#DCE3DF] bg-[#F2F3EF] px-2.5 py-1 font-mono text-xs text-[#285C57] underline-offset-2 hover:underline break-words [overflow-wrap:anywhere]"
                          >
                            {item.evidenceUrl}
                          </a>
                        ) : (
                          <span className="text-xs text-[#92601D]">
                            {p.projects.missingEvidenceNote}
                          </span>
                        )}

                        <div className="flex items-center gap-2">
                          <button
                            type="button"
                            onClick={() => handleEditProject(item)}
                            className="inline-flex min-h-[40px] cursor-pointer items-center rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3 text-xs font-medium text-[#203432] hover:bg-[#E8EFEB]"
                          >
                            {p.projects.editButton}
                          </button>
                          <button
                            type="button"
                            onClick={() => handleDeleteProject(item.id)}
                            className="inline-flex min-h-[40px] cursor-pointer items-center rounded-lg border border-[#E8CACA] bg-[#FAFBF8] px-3 text-xs font-medium text-[#B34F4F] hover:bg-[#FBF3F3]"
                          >
                            {p.projects.deleteButton}
                          </button>
                        </div>
                      </div>
                    </article>
                  ))}
                </div>
              )}
            </div>

            {/* Cột phải: Biểu mẫu thêm / chỉnh sửa dự án */}
            <form
              onSubmit={handleSaveProjectForm}
              noValidate
              data-testid="project-editor-form"
              className="min-w-0 space-y-3.5 rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4 sm:p-5"
            >
              <div className="flex items-center justify-between gap-2">
                <h2 className="text-base font-semibold text-[#203432]">
                  {projectForm.id ? p.projects.formTitleEdit : p.projects.formTitleAdd}
                </h2>
                {projectForm.id && (
                  <button
                    type="button"
                    onClick={() => {
                      setProjectForm({ ...EMPTY_PROJECT_FORM });
                      setProjectErrors({});
                    }}
                    className="cursor-pointer text-xs font-medium text-[#526763] hover:text-[#203432]"
                  >
                    {p.projects.cancelEditButton}
                  </button>
                )}
              </div>

              <div className="space-y-1">
                <label htmlFor="project-name-input" className="block text-[13px] font-medium text-[#203432]">
                  {p.projects.nameLabel} <span className="text-[#B34F4F]">*</span>
                </label>
                <input
                  id="project-name-input"
                  data-testid="project-name-input"
                  type="text"
                  value={projectForm.name}
                  onChange={(e) => {
                    setProjectForm((prev) => ({ ...prev, name: e.target.value }));
                    setProjectErrors((prev) => ({ ...prev, name: undefined }));
                  }}
                  placeholder={p.projects.namePlaceholder}
                  className={inputBaseClass}
                />
                {projectErrors.name && (
                  <p role="alert" data-testid="project-name-error" className="text-xs text-[#B34F4F]">
                    {mapErrorText(projectErrors.name, p.validation)}
                  </p>
                )}
              </div>

              <div className="space-y-1">
                <span className="block text-[13px] font-medium text-[#203432]">
                  {p.projects.categoryLabel} <span className="text-[#B34F4F]">*</span>
                </span>
                <div role="radiogroup" aria-label={p.projects.categoryLabel} className="grid grid-cols-3 gap-2">
                  {PROJECT_CATEGORIES.map((cat) => {
                    const checked = projectForm.projectCategory === cat;
                    return (
                      <button
                        key={cat}
                        type="button"
                        role="radio"
                        aria-checked={checked}
                        data-testid={`project-category-${cat}`}
                        onClick={() =>
                          setProjectForm((prev) => ({
                            ...prev,
                            projectCategory: cat,
                            teamSize:
                              cat === 'PERSONAL'
                                ? '1'
                                : cat === 'TEAM' && Number(prev.teamSize) <= 1
                                  ? '2'
                                  : prev.teamSize,
                          }))
                        }
                        className={`inline-flex min-h-[44px] cursor-pointer items-center justify-center gap-1 rounded-[10px] border px-2 text-xs font-medium transition-colors sm:min-h-[40px] sm:text-[13px] ${
                          checked
                            ? 'border-[#285C57] bg-[#E8EFEB] text-[#285C57]'
                            : 'border-[#DCE3DF] bg-[#FFFFFF] text-[#526763] hover:bg-[#E8EFEB]/50'
                        }`}
                      >
                        {checked && <CheckIcon className="h-3.5 w-3.5 shrink-0" />}
                        <span>{p.projects.categories[cat]}</span>
                      </button>
                    );
                  })}
                </div>
              </div>

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="space-y-1">
                  <label htmlFor="project-team-size-input" className="block text-[13px] font-medium text-[#203432]">
                    {p.projects.teamSizeLabel}
                  </label>
                  <input
                    id="project-team-size-input"
                    data-testid="project-team-size-input"
                    type="number"
                    min="1"
                    max="500"
                    value={projectForm.teamSize}
                    onChange={(e) => {
                      setProjectForm((prev) => ({ ...prev, teamSize: e.target.value }));
                      setProjectErrors((prev) => ({ ...prev, teamSize: undefined }));
                    }}
                    className={inputBaseClass}
                  />
                  {projectErrors.teamSize && (
                    <p role="alert" className="text-xs text-[#B34F4F]">
                      {mapErrorText(projectErrors.teamSize, p.validation)}
                    </p>
                  )}
                </div>

                <div className="space-y-1">
                  <label htmlFor="project-role-input" className="block text-[13px] font-medium text-[#203432]">
                    {p.projects.roleLabel}
                  </label>
                  <input
                    id="project-role-input"
                    data-testid="project-role-input"
                    type="text"
                    value={projectForm.roleName}
                    onChange={(e) => setProjectForm((prev) => ({ ...prev, roleName: e.target.value }))}
                    placeholder={p.projects.rolePlaceholder}
                    className={inputBaseClass}
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="space-y-1">
                  <label htmlFor="project-start-date-input" className="block text-[13px] font-medium text-[#203432]">
                    {p.projects.startDateLabel}
                  </label>
                  <input
                    id="project-start-date-input"
                    data-testid="project-start-date-input"
                    type="text"
                    value={projectForm.startDate}
                    onChange={(e) => {
                      setProjectForm((prev) => ({ ...prev, startDate: e.target.value }));
                      setProjectErrors((prev) => ({ ...prev, startDate: undefined, endDate: undefined }));
                    }}
                    placeholder={p.projects.datePlaceholder}
                    className={inputBaseClass}
                  />
                  {projectErrors.startDate && (
                    <p role="alert" className="text-xs text-[#B34F4F]">
                      {mapErrorText(projectErrors.startDate, p.validation)}
                    </p>
                  )}
                </div>

                <div className="space-y-1">
                  <label htmlFor="project-end-date-input" className="block text-[13px] font-medium text-[#203432]">
                    {p.projects.endDateLabel}
                  </label>
                  <input
                    id="project-end-date-input"
                    data-testid="project-end-date-input"
                    type="text"
                    value={projectForm.endDate}
                    onChange={(e) => {
                      setProjectForm((prev) => ({ ...prev, endDate: e.target.value }));
                      setProjectErrors((prev) => ({ ...prev, endDate: undefined }));
                    }}
                    placeholder="2025-12"
                    className={inputBaseClass}
                  />
                  {projectErrors.endDate && (
                    <p role="alert" data-testid="project-end-date-error" className="text-xs text-[#B34F4F]">
                      {mapErrorText(projectErrors.endDate, p.validation)}
                    </p>
                  )}
                </div>
              </div>

              <div className="space-y-1">
                <label htmlFor="project-contribution-input" className="block text-[13px] font-medium text-[#203432]">
                  {p.projects.contributionLabel} <span className="text-[#B34F4F]">*</span>
                </label>
                <textarea
                  id="project-contribution-input"
                  data-testid="project-contribution-input"
                  rows={3}
                  value={projectForm.contribution}
                  onChange={(e) => {
                    setProjectForm((prev) => ({ ...prev, contribution: e.target.value }));
                    setProjectErrors((prev) => ({ ...prev, contribution: undefined }));
                  }}
                  placeholder={p.projects.contributionPlaceholder}
                  className={inputBaseClass}
                />
                {projectErrors.contribution && (
                  <p role="alert" data-testid="project-contribution-error" className="text-xs text-[#B34F4F]">
                    {mapErrorText(projectErrors.contribution, p.validation)}
                  </p>
                )}
              </div>

              <div className="space-y-1">
                <label htmlFor="project-result-input" className="block text-[13px] font-medium text-[#203432]">
                  {p.projects.resultLabel}
                </label>
                <input
                  id="project-result-input"
                  data-testid="project-result-input"
                  type="text"
                  value={projectForm.result}
                  onChange={(e) => setProjectForm((prev) => ({ ...prev, result: e.target.value }))}
                  placeholder={p.projects.resultPlaceholder}
                  className={inputBaseClass}
                />
                <p className="text-xs text-[#526763]">{p.projects.resultHint}</p>
              </div>

              <div className="space-y-1">
                <label htmlFor="project-evidence-input" className="block text-[13px] font-medium text-[#203432]">
                  {p.projects.evidenceLabel}
                </label>
                <input
                  id="project-evidence-input"
                  data-testid="project-evidence-input"
                  type="url"
                  value={projectForm.evidenceUrl}
                  onChange={(e) => {
                    setProjectForm((prev) => ({ ...prev, evidenceUrl: e.target.value }));
                    setProjectErrors((prev) => ({ ...prev, evidenceUrl: undefined }));
                  }}
                  placeholder={p.projects.evidencePlaceholder}
                  className={`${inputBaseClass} font-mono text-[13px]`}
                />
                {projectErrors.evidenceUrl && (
                  <p role="alert" data-testid="project-evidence-error" className="text-xs text-[#B34F4F]">
                    {mapErrorText(projectErrors.evidenceUrl, p.validation)}
                  </p>
                )}
              </div>

              <div className="space-y-1">
                <label htmlFor="project-tech-input" className="block text-[13px] font-medium text-[#203432]">
                  {p.projects.technologiesLabel}
                </label>
                <input
                  id="project-tech-input"
                  data-testid="project-tech-input"
                  type="text"
                  value={projectForm.technologiesText}
                  onChange={(e) => setProjectForm((prev) => ({ ...prev, technologiesText: e.target.value }))}
                  placeholder={p.projects.technologiesPlaceholder}
                  className={inputBaseClass}
                />
                <p className="text-xs text-[#526763]">{p.projects.technologiesHint}</p>
              </div>

              <label className="flex min-h-[44px] cursor-pointer items-start gap-2.5 rounded-lg border border-[#DCE3DF] bg-[#F2F3EF]/60 px-3 py-2.5 text-[13px] text-[#203432]">
                <input
                  type="checkbox"
                  data-testid="project-confirm-checkbox"
                  checked={projectForm.confirmed}
                  onChange={(e) => setProjectForm((prev) => ({ ...prev, confirmed: e.target.checked }))}
                  className="mt-0.5 h-4 w-4 rounded border-[#DCE3DF] accent-[#285C57]"
                />
                <span>{p.projects.confirmCheckbox}</span>
              </label>

              <button
                type="submit"
                data-testid="project-submit-btn"
                className="inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center gap-2 rounded-[10px] bg-[#285C57] px-4 text-sm font-medium text-white transition-colors hover:bg-[#204A46]"
              >
                <CheckIcon className="h-4 w-4" />
                <span>{projectForm.id ? p.projects.updateButton : p.projects.addButton}</span>
              </button>
            </form>
          </div>
        ) : activeTab === 'certifications' ? (
          /* ================= TAB 2: CHỨNG CHỈ (Phân biệt 3 trạng thái — TC-024) ================= */
          <div className="grid gap-5 lg:grid-cols-[minmax(0,1.15fr)_minmax(0,0.85fr)] lg:items-start">
            <div className="min-w-0 space-y-3.5">
              <div className="flex items-start gap-2.5 rounded-xl border border-[#DCE3DF] bg-[#E8EFEB] px-4 py-3 text-[13px] text-[#203432]">
                <InfoCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#285C57]" />
                <span>{p.certifications.notice}</span>
              </div>

              {certifications.length === 0 ? (
                <div className="rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] px-5 py-8 text-center">
                  <p className="text-sm font-semibold text-[#203432]">{p.certifications.emptyTitle}</p>
                  <p className="mt-1 text-[13px] text-[#526763]">{p.certifications.emptyDetail}</p>
                </div>
              ) : (
                <div className="space-y-3" data-testid="certifications-list">
                  {certifications.map((cert) => {
                    const isAchieved = cert.status === 'ACHIEVED';
                    const isAwaiting = cert.status === 'AWAITING_RESULT';
                    return (
                      <article
                        key={cert.id}
                        data-testid={`cert-card-${cert.id}`}
                        className="rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4"
                      >
                        <div className="flex flex-wrap items-start justify-between gap-2">
                          <div className="min-w-0">
                            <h2 className="text-base font-semibold text-[#203432]">
                              {cert.name}
                              {cert.level ? ` ${cert.level}` : ''}
                            </h2>
                            <p className="mt-0.5 text-[13px] text-[#526763]">
                              {[cert.issuer, cert.date].filter(Boolean).join(' · ') || '—'}
                            </p>
                          </div>

                          <div className="flex flex-wrap items-center gap-1.5">
                            <span
                              className={`inline-flex items-center gap-1 rounded-full px-2.5 py-1 text-xs font-medium ${
                                isAchieved
                                  ? 'bg-[#E8EFEB] text-[#287052]'
                                  : isAwaiting
                                    ? 'bg-[#FBF6EE] text-[#92601D]'
                                    : 'bg-[#F2F3EF] text-[#526763]'
                              }`}
                            >
                              {isAchieved ? (
                                <CheckCircleIcon className="h-3.5 w-3.5" />
                              ) : (
                                <AlertTriangleIcon className="h-3.5 w-3.5" />
                              )}
                              <span>{p.certifications.statuses[cert.status] || cert.status}</span>
                            </span>
                            {cert.confirmed && (
                              <span className="rounded-full border border-[#DCE3DF] bg-[#FAFBF8] px-2 py-0.5 text-[11px] font-medium text-[#526763]">
                                {p.projects.confirmedBadge}
                              </span>
                            )}
                          </div>
                        </div>

                        {!isAchieved && (
                          <p className="mt-2 text-xs text-[#92601D]">
                            {p.certifications.notInAchievedNote}
                          </p>
                        )}

                        <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-[#DCE3DF] pt-2.5">
                          {cert.evidenceUrl ? (
                            <a
                              href={cert.evidenceUrl}
                              target="_blank"
                              rel="noopener noreferrer"
                              className="font-mono text-xs text-[#285C57] hover:underline break-words [overflow-wrap:anywhere]"
                            >
                              {cert.evidenceUrl}
                            </a>
                          ) : (
                            <span className="text-xs text-[#526763]">—</span>
                          )}
                          <div className="flex items-center gap-2">
                            <button
                              type="button"
                              onClick={() => handleEditCert(cert)}
                              className="inline-flex min-h-[38px] cursor-pointer items-center rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3 text-xs font-medium text-[#203432] hover:bg-[#E8EFEB]"
                            >
                              {p.projects.editButton}
                            </button>
                            <button
                              type="button"
                              onClick={() => handleDeleteCert(cert.id)}
                              className="inline-flex min-h-[38px] cursor-pointer items-center rounded-lg border border-[#E8CACA] bg-[#FAFBF8] px-3 text-xs font-medium text-[#B34F4F] hover:bg-[#FBF3F3]"
                            >
                              {p.projects.deleteButton}
                            </button>
                          </div>
                        </div>
                      </article>
                    );
                  })}
                </div>
              )}
            </div>

            <form
              onSubmit={handleSaveCertForm}
              noValidate
              data-testid="cert-editor-form"
              className="min-w-0 space-y-3.5 rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4 sm:p-5"
            >
              <h2 className="text-base font-semibold text-[#203432]">
                {certForm.id ? p.certifications.formTitleEdit : p.certifications.formTitleAdd}
              </h2>

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="space-y-1">
                  <label htmlFor="cert-name-input" className="block text-[13px] font-medium text-[#203432]">
                    {p.certifications.nameLabel} <span className="text-[#B34F4F]">*</span>
                  </label>
                  <input
                    id="cert-name-input"
                    data-testid="cert-name-input"
                    type="text"
                    value={certForm.name}
                    onChange={(e) => {
                      setCertForm((prev) => ({ ...prev, name: e.target.value }));
                      setCertErrors((prev) => ({ ...prev, name: undefined }));
                    }}
                    placeholder={p.certifications.namePlaceholder}
                    className={inputBaseClass}
                  />
                  {certErrors.name && (
                    <p role="alert" className="text-xs text-[#B34F4F]">
                      {mapErrorText(certErrors.name, p.validation)}
                    </p>
                  )}
                </div>

                <div className="space-y-1">
                  <label htmlFor="cert-level-input" className="block text-[13px] font-medium text-[#203432]">
                    {p.certifications.levelLabel}
                  </label>
                  <input
                    id="cert-level-input"
                    data-testid="cert-level-input"
                    type="text"
                    value={certForm.level}
                    onChange={(e) => setCertForm((prev) => ({ ...prev, level: e.target.value }))}
                    placeholder={p.certifications.levelPlaceholder}
                    className={inputBaseClass}
                  />
                </div>
              </div>

              <div className="space-y-1">
                <span className="block text-[13px] font-medium text-[#203432]">
                  {p.certifications.statusLabel} <span className="text-[#B34F4F]">*</span>
                </span>
                <div role="radiogroup" aria-label={p.certifications.statusLabel} className="grid grid-cols-1 gap-2 sm:grid-cols-3">
                  {CERTIFICATION_STATUSES.map((st) => {
                    const checked = certForm.status === st;
                    return (
                      <button
                        key={st}
                        type="button"
                        role="radio"
                        aria-checked={checked}
                        data-testid={`cert-status-${st}`}
                        onClick={() => setCertForm((prev) => ({ ...prev, status: st }))}
                        className={`inline-flex min-h-[44px] cursor-pointer items-center justify-center gap-1 rounded-[10px] border px-2 text-xs font-medium transition-colors sm:min-h-[40px] ${
                          checked
                            ? 'border-[#285C57] bg-[#E8EFEB] text-[#285C57]'
                            : 'border-[#DCE3DF] bg-[#FFFFFF] text-[#526763] hover:bg-[#E8EFEB]/50'
                        }`}
                      >
                        {checked && <CheckIcon className="h-3.5 w-3.5 shrink-0" />}
                        <span>{p.certifications.statuses[st]}</span>
                      </button>
                    );
                  })}
                </div>
              </div>

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="space-y-1">
                  <label htmlFor="cert-issuer-input" className="block text-[13px] font-medium text-[#203432]">
                    {p.certifications.issuerLabel}
                  </label>
                  <input
                    id="cert-issuer-input"
                    type="text"
                    value={certForm.issuer}
                    onChange={(e) => setCertForm((prev) => ({ ...prev, issuer: e.target.value }))}
                    placeholder={p.certifications.issuerPlaceholder}
                    className={inputBaseClass}
                  />
                </div>
                <div className="space-y-1">
                  <label htmlFor="cert-date-input" className="block text-[13px] font-medium text-[#203432]">
                    {p.certifications.dateLabel}
                  </label>
                  <input
                    id="cert-date-input"
                    data-testid="cert-date-input"
                    type="text"
                    value={certForm.date}
                    onChange={(e) => {
                      setCertForm((prev) => ({ ...prev, date: e.target.value }));
                      setCertErrors((prev) => ({ ...prev, date: undefined }));
                    }}
                    placeholder="2026-07"
                    className={inputBaseClass}
                  />
                  {certErrors.date && (
                    <p role="alert" className="text-xs text-[#B34F4F]">
                      {mapErrorText(certErrors.date, p.validation)}
                    </p>
                  )}
                </div>
              </div>

              <div className="space-y-1">
                <label htmlFor="cert-evidence-input" className="block text-[13px] font-medium text-[#203432]">
                  {p.certifications.evidenceLabel}
                </label>
                <input
                  id="cert-evidence-input"
                  data-testid="cert-evidence-input"
                  type="url"
                  value={certForm.evidenceUrl}
                  onChange={(e) => {
                    setCertForm((prev) => ({ ...prev, evidenceUrl: e.target.value }));
                    setCertErrors((prev) => ({ ...prev, evidenceUrl: undefined }));
                  }}
                  placeholder="https://certs.example.com/..."
                  className={`${inputBaseClass} font-mono text-[13px]`}
                />
                {certErrors.evidenceUrl && (
                  <p role="alert" className="text-xs text-[#B34F4F]">
                    {mapErrorText(certErrors.evidenceUrl, p.validation)}
                  </p>
                )}
              </div>

              <label className="flex min-h-[44px] cursor-pointer items-start gap-2.5 rounded-lg border border-[#DCE3DF] bg-[#F2F3EF]/60 px-3 py-2.5 text-[13px] text-[#203432]">
                <input
                  type="checkbox"
                  data-testid="cert-confirm-checkbox"
                  checked={certForm.confirmed}
                  onChange={(e) => setCertForm((prev) => ({ ...prev, confirmed: e.target.checked }))}
                  className="mt-0.5 h-4 w-4 rounded border-[#DCE3DF] accent-[#285C57]"
                />
                <span>{p.certifications.confirmCheckbox}</span>
              </label>

              <button
                type="submit"
                data-testid="cert-submit-btn"
                className="inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center gap-2 rounded-[10px] bg-[#285C57] px-4 text-sm font-medium text-white hover:bg-[#204A46]"
              >
                <CheckIcon className="h-4 w-4" />
                <span>{certForm.id ? p.certifications.updateButton : p.certifications.addButton}</span>
              </button>
            </form>
          </div>
        ) : activeTab === 'experience' ? (
          /* ================= TAB 3: KINH NGHIỆM ĐI LÀM (Tách biệt dự án) & LIÊN KẾT ================= */
          <div className="grid gap-5 lg:grid-cols-2 lg:items-start">
            <section className="min-w-0 space-y-3.5 rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4 sm:p-5">
              <h2 className="text-base font-semibold text-[#203432]">{p.experience.workTitle}</h2>

              {workExperiences.length === 0 ? (
                <div
                  data-testid="work-experience-empty"
                  className="rounded-xl border border-dashed border-[#DCE3DF] bg-[#F2F3EF]/60 px-4 py-5 text-sm"
                >
                  <p className="font-medium text-[#203432]">{p.experience.workEmptyTitle}</p>
                  <p className="mt-1 text-[13px] text-[#526763]">{p.experience.workEmptyDetail}</p>
                </div>
              ) : (
                <div className="space-y-2.5" data-testid="work-experience-list">
                  {workExperiences.map((w) => (
                    <div
                      key={w.id}
                      className="flex flex-wrap items-start justify-between gap-2 rounded-lg border border-[#DCE3DF] bg-[#FFFFFF] p-3"
                    >
                      <div className="min-w-0">
                        <p className="text-sm font-semibold text-[#203432]">
                          {w.company} · {w.role}
                        </p>
                        {(w.startDate || w.endDate) && (
                          <p className="text-xs text-[#526763]">
                            {w.startDate || '...'} – {w.endDate || '...'}
                          </p>
                        )}
                      </div>
                      <button
                        type="button"
                        onClick={() => handleDeleteWork(w.id)}
                        className="inline-flex min-h-[36px] cursor-pointer items-center rounded-lg border border-[#E8CACA] px-2.5 text-xs font-medium text-[#B34F4F]"
                      >
                        {p.projects.deleteButton}
                      </button>
                    </div>
                  ))}
                </div>
              )}

              <form onSubmit={handleAddWorkExperience} noValidate className="space-y-3 border-t border-[#DCE3DF] pt-3">
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                  <div className="space-y-1">
                    <label htmlFor="work-company-input" className="block text-[13px] font-medium text-[#203432]">
                      {p.experience.companyLabel}
                    </label>
                    <input
                      id="work-company-input"
                      type="text"
                      value={workForm.company}
                      onChange={(e) => setWorkForm((prev) => ({ ...prev, company: e.target.value }))}
                      placeholder={p.experience.companyPlaceholder}
                      className={inputBaseClass}
                    />
                    {workErrors.company && (
                      <p role="alert" className="text-xs text-[#B34F4F]">
                        {mapErrorText(workErrors.company, p.validation)}
                      </p>
                    )}
                  </div>
                  <div className="space-y-1">
                    <label htmlFor="work-role-input" className="block text-[13px] font-medium text-[#203432]">
                      {p.experience.roleLabel}
                    </label>
                    <input
                      id="work-role-input"
                      type="text"
                      value={workForm.role}
                      onChange={(e) => setWorkForm((prev) => ({ ...prev, role: e.target.value }))}
                      placeholder={p.experience.rolePlaceholder}
                      className={inputBaseClass}
                    />
                    {workErrors.role && (
                      <p role="alert" className="text-xs text-[#B34F4F]">
                        {mapErrorText(workErrors.role, p.validation)}
                      </p>
                    )}
                  </div>
                </div>
                <button
                  type="submit"
                  className="inline-flex min-h-[42px] cursor-pointer items-center rounded-[10px] border border-[#DCE3DF] bg-[#FAFBF8] px-4 text-sm font-medium text-[#285C57] hover:bg-[#E8EFEB]"
                >
                  {p.experience.addWorkButton}
                </button>
              </form>
            </section>

            <section className="min-w-0 space-y-3.5 rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4 sm:p-5">
              <h2 className="text-base font-semibold text-[#203432]">{p.experience.linksTitle}</h2>

              <div className="space-y-1">
                <label htmlFor="profile-github-input" className="block text-[13px] font-medium text-[#203432]">
                  {p.experience.githubLabel}
                </label>
                <input
                  id="profile-github-input"
                  data-testid="profile-github-input"
                  type="url"
                  value={githubUrl}
                  onChange={(e) => {
                    setGithubUrl(e.target.value);
                    setLinkErrors((prev) => ({ ...prev, githubUrl: undefined }));
                    setHasUnsavedChanges(true);
                  }}
                  placeholder={p.experience.githubPlaceholder}
                  className={`${inputBaseClass} font-mono text-[13px]`}
                />
                {linkErrors.githubUrl && (
                  <p role="alert" data-testid="profile-github-error" className="text-xs text-[#B34F4F]">
                    {mapErrorText(linkErrors.githubUrl, p.validation)}
                  </p>
                )}
              </div>

              <div className="space-y-1">
                <label htmlFor="profile-portfolio-input" className="block text-[13px] font-medium text-[#203432]">
                  {p.experience.portfolioLabel}
                </label>
                <input
                  id="profile-portfolio-input"
                  data-testid="profile-portfolio-input"
                  type="url"
                  value={portfolioUrl}
                  onChange={(e) => {
                    setPortfolioUrl(e.target.value);
                    setLinkErrors((prev) => ({ ...prev, portfolioUrl: undefined }));
                    setHasUnsavedChanges(true);
                  }}
                  placeholder={p.experience.portfolioPlaceholder}
                  className={`${inputBaseClass} font-mono text-[13px]`}
                />
                {linkErrors.portfolioUrl && (
                  <p role="alert" data-testid="profile-portfolio-error" className="text-xs text-[#B34F4F]">
                    {mapErrorText(linkErrors.portfolioUrl, p.validation)}
                  </p>
                )}
              </div>
            </section>
          </div>
        ) : (
          /* ================= TAB 4: DỮ KIỆN ĐÃ ĐẠT (TC-024 & BR-007) ================= */
          <div className="space-y-4" data-testid="achieved-facts-panel">
            <div className="rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4 sm:p-5">
              <h2 className="text-base font-semibold text-[#203432]">{p.achieved.title}</h2>
              <p className="mt-0.5 text-[13px] text-[#526763]">{p.achieved.subtitle}</p>

              {achievedSummary.nonAchievedCertifications.length > 0 && (
                <div
                  data-testid="achieved-excluded-certs-notice"
                  className="mt-3 flex items-start gap-2 rounded-lg border border-[#E6D5B8] bg-[#FBF6EE] px-3.5 py-2.5 text-xs text-[#92601D]"
                >
                  <AlertTriangleIcon className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{p.achieved.excludedNotice(achievedSummary.nonAchievedCertifications.length)}</span>
                </div>
              )}

              <div className="mt-4 grid gap-4 md:grid-cols-3">
                <div className="rounded-xl border border-[#DCE3DF] bg-[#FFFFFF] p-3.5" data-testid="achieved-certs-box">
                  <h3 className="text-sm font-semibold text-[#203432]">{p.achieved.certsHeading}</h3>
                  {achievedSummary.achievedCertifications.length === 0 ? (
                    <p className="mt-2 text-xs text-[#526763]">{p.achieved.certsEmpty}</p>
                  ) : (
                    <ul className="mt-2 space-y-1.5 text-sm text-[#203432]">
                      {achievedSummary.achievedCertifications.map((c) => (
                        <li key={c.id} className="flex items-center gap-1.5">
                          <CheckCircleIcon className="h-4 w-4 shrink-0 text-[#287052]" />
                          <span>
                            {c.name}
                            {c.level ? ` ${c.level}` : ''}
                          </span>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>

                <div className="rounded-xl border border-[#DCE3DF] bg-[#FFFFFF] p-3.5" data-testid="achieved-projects-box">
                  <h3 className="text-sm font-semibold text-[#203432]">{p.achieved.projectsHeading}</h3>
                  {achievedSummary.confirmedProjects.length === 0 ? (
                    <p className="mt-2 text-xs text-[#526763]">{p.achieved.projectsEmpty}</p>
                  ) : (
                    <ul className="mt-2 space-y-1.5 text-sm text-[#203432]">
                      {achievedSummary.confirmedProjects.map((pr) => (
                        <li key={pr.id} className="flex items-center gap-1.5">
                          <CheckCircleIcon className="h-4 w-4 shrink-0 text-[#287052]" />
                          <span className="break-words">{pr.name}</span>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>

                <div className="rounded-xl border border-[#DCE3DF] bg-[#FFFFFF] p-3.5" data-testid="achieved-work-box">
                  <h3 className="text-sm font-semibold text-[#203432]">{p.achieved.workHeading}</h3>
                  {achievedSummary.confirmedWorkExperiences.length === 0 ? (
                    <p className="mt-2 text-xs text-[#526763]">{p.achieved.workEmpty}</p>
                  ) : (
                    <ul className="mt-2 space-y-1.5 text-sm text-[#203432]">
                      {achievedSummary.confirmedWorkExperiences.map((w) => (
                        <li key={w.id} className="flex items-center gap-1.5">
                          <CheckCircleIcon className="h-4 w-4 shrink-0 text-[#287052]" />
                          <span>
                            {w.company} · {w.role}
                          </span>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              </div>
            </div>

            {versions.length > 0 && (
              <section
                data-testid="profile-version-history"
                className="rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4 sm:p-5"
              >
                <h3 className="text-sm font-semibold text-[#203432]">{p.achieved.versionsHeading}</h3>
                <ul className="mt-2.5 divide-y divide-[#DCE3DF] text-xs">
                  {versions.map((v) => (
                    <li key={v.profileVersionId} className="flex flex-wrap items-center justify-between gap-2 py-2">
                      <span className="font-medium text-[#203432]">
                        {p.achieved.versionItemLabel(v.revision, v.current)}
                      </span>
                      <span className="font-mono text-[#526763]">{v.profileVersionId}</span>
                    </li>
                  ))}
                </ul>
              </section>
            )}
          </div>
        )}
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
