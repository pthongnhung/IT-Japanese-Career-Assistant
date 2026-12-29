import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import Header from './Header.jsx';
import {
  AlertTriangleIcon,
  CheckCircleIcon,
  CheckIcon,
  CloseIcon,
  InfoCircleIcon,
  MinusCircleIcon,
  RefreshIcon,
  SpinnerIcon,
  XCircleIcon,
} from './Icons.jsx';
import PreferencesDialog from './PreferencesDialog.jsx';
import JdMatchPanel from './JdMatchPanel.jsx';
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
  approveJobDescriptionRequirements,
  buildApproveRequirementsSignature,
  buildJdMatchSignature,
  buildJdRequestSignature,
  createJdMatch,
  generateJdIdempotencyKey,
  pollJobUntilDone,
  submitJobDescription,
} from '../services/jobDescriptionApi.js';
import { API_BASE_URL } from '../services/systemApi.js';
import {
  createDemoProfilePreset,
  evaluateLocalDemoMatch,
} from '../utils/jdMatching.js';

const MAX_CRITERION_LENGTH = 500;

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

function ReviewStatusBadge({ status, labels }) {
  const config = {
    confirmed: {
      classes: 'border-[#B9DCCB] bg-[#E8F4EE] text-[#287052]',
      Icon: CheckCircleIcon,
    },
    removed: {
      classes: 'border-[#DCE3DF] bg-[#F2F3EF] text-[#526763]',
      Icon: MinusCircleIcon,
    },
    pending: {
      classes: 'border-[#E6D5B8] bg-[#FBF6EE] text-[#92601D]',
      Icon: InfoCircleIcon,
    },
  };
  const { classes, Icon } = config[status] || config.pending;
  return (
    <span
      data-testid="jd-review-status-badge"
      className={`inline-flex items-center gap-1 rounded-full border px-2 py-0.5 text-[11px] font-semibold ${classes}`}
    >
      <Icon className="h-3 w-3 shrink-0" />
      <span>{labels[status] || status}</span>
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

function toReviewItems(requirements, initialStatus = 'pending') {
  return (Array.isArray(requirements) ? requirements : []).map((req, index) => {
    const textValue = req.text ?? req.criterion ?? '';
    const quoteValue = typeof req.quote === 'string' ? req.quote : '';
    return {
      uid: req.id || `row-${index + 1}`,
      id: req.id || null,
      sourceRequirementId: req.sourceRequirementId || null,
      seq: req.seq ?? index + 1,
      category: req.category,
      text: textValue,
      quote: quoteValue,
      startOffset: typeof req.startOffset === 'number' ? req.startOffset : null,
      endOffset: typeof req.endOffset === 'number' ? req.endOffset : null,
      skillCode: req.skillCode || null,
      originalCategory: req.category,
      originalText: textValue,
      originalQuote: quoteValue,
      reviewStatus: initialStatus,
      isEditing: false,
      editCategory: req.category,
      editText: textValue,
      editError: null,
    };
  });
}

export default function JobDescriptionPage({
  isDemoPreview = false,
  accessToken = null,
  profileVersionId = null,
  targetId = null,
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
  const rvt = jdt.review;

  const [jdText, setJdText] = useState('');
  const [sourceUrl, setSourceUrl] = useState('');
  const [contentConfirmed, setContentConfirmed] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});

  const [submitState, setSubmitState] = useState('idle'); // idle | submitting | polling | succeeded | error
  const [activeJobInfo, setActiveJobInfo] = useState(null);
  const [extractionResult, setExtractionResult] = useState(null);
  const [versionHistory, setVersionHistory] = useState([]); // [{ jdVersionId, rev, draft, approvedAt, originalText, requirements, decisions, summary }]
  const [viewingVersionId, setViewingVersionId] = useState(null);

  const [reviewItems, setReviewItems] = useState([]);
  const [selectedReqId, setSelectedReqId] = useState(null);
  const [activeFilter, setActiveFilter] = useState('ALL');
  const [reviewStatusFilter, setReviewStatusFilter] = useState('ALL');

  const [apiFeedback, setApiFeedback] = useState(null);
  const [approveState, setApproveState] = useState('idle'); // idle | approving | succeeded | error
  const [approveFeedback, setApproveFeedback] = useState(null);

  // T009: Trạng thái đối chiếu năng lực theo bằng chứng (chỉ chạy trên JD đã chốt)
  const [matchResult, setMatchResult] = useState(null);
  const [matchState, setMatchState] = useState('idle'); // idle | matching | succeeded | error
  const [matchFeedback, setMatchFeedback] = useState(null);
  const [demoPreset, setDemoPreset] = useState('tc051');
  const [demoProfile, setDemoProfile] = useState(() => createDemoProfilePreset('tc051'));

  const [isSettingsOpen, setIsSettingsOpen] = useState(false);
  const settingsButtonRef = useRef(null);
  const inFlightRef = useRef(false);
  const approveInFlightRef = useRef(false);
  const matchInFlightRef = useRef(false);
  const abortControllerRef = useRef(null);
  const lastIdempotencyRef = useRef({ signature: null, key: null });
  const lastApproveIdempotencyRef = useRef({ signature: null, key: null });
  const lastMatchIdempotencyRef = useRef({ signature: null, key: null });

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

  const latestVersion = useMemo(
    () => (versionHistory.length > 0 ? versionHistory[versionHistory.length - 1] : null),
    [versionHistory]
  );

  const viewingVersion = useMemo(() => {
    if (!viewingVersionId || !latestVersion) return latestVersion;
    return versionHistory.find((v) => v.jdVersionId === viewingVersionId) || latestVersion;
  }, [latestVersion, versionHistory, viewingVersionId]);

  const isViewingHistoryReadOnly = Boolean(
    latestVersion && viewingVersion && viewingVersion.jdVersionId !== latestVersion.jdVersionId
  );

  // Danh sách hiển thị: bản mới nhất dùng reviewItems đang chỉnh trong bộ nhớ; bản cũ hiển thị chỉ đọc
  const displayedItems = useMemo(() => {
    if (isViewingHistoryReadOnly && viewingVersion) {
      return toReviewItems(viewingVersion.requirements, viewingVersion.draft ? 'pending' : 'confirmed');
    }
    return reviewItems;
  }, [isViewingHistoryReadOnly, reviewItems, viewingVersion]);

  const categoryCounts = useMemo(() => {
    const counts = { ALL: displayedItems.length, MUST: 0, PREFERRED: 0, UNCLEAR: 0 };
    for (const req of displayedItems) {
      if (req.category === 'MUST') counts.MUST += 1;
      else if (req.category === 'PREFERRED') counts.PREFERRED += 1;
      else counts.UNCLEAR += 1;
    }
    return counts;
  }, [displayedItems]);

  const reviewCounts = useMemo(() => {
    const counts = { ALL: reviewItems.length, pending: 0, confirmed: 0, removed: 0 };
    for (const item of reviewItems) {
      if (item.reviewStatus === 'confirmed') counts.confirmed += 1;
      else if (item.reviewStatus === 'removed') counts.removed += 1;
      else counts.pending += 1;
    }
    return counts;
  }, [reviewItems]);

  const filteredRequirements = useMemo(() => {
    return displayedItems.filter((req) => {
      const matchCat = activeFilter === 'ALL' || req.category === activeFilter;
      const matchStatus =
        isViewingHistoryReadOnly ||
        reviewStatusFilter === 'ALL' ||
        req.reviewStatus === reviewStatusFilter;
      return matchCat && matchStatus;
    });
  }, [displayedItems, activeFilter, isViewingHistoryReadOnly, reviewStatusFilter]);

  const selectedRequirement = useMemo(
    () => displayedItems.find((req) => req.uid === selectedReqId) || null,
    [displayedItems, selectedReqId]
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
        if (err.isVersionConflict) {
          return {
            type: 'conflict',
            title: rvt.conflictVersionTitle,
            detail: rvt.conflictVersionDetail,
            retryable: false,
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
    [jdt.feedback, rvt.conflictVersionDetail, rvt.conflictVersionTitle]
  );

  const applyInitialExtractionResult = useCallback((result) => {
    const normalizedItems = toReviewItems(result.requirements, 'pending');
    const initialSnapshot = {
      jdVersionId: result.jdVersionId,
      rootId: result.rootId || result.jdVersionId,
      parentId: result.parentId || null,
      rev: result.rev || 1,
      originalText: result.originalText,
      sourceUrl: result.sourceUrl || null,
      taskLang: result.taskLang || 'ja',
      feedbackLang: result.feedbackLang || 'vi',
      approvedAt: result.approvedAt || null,
      draft: result.draft !== false,
      requirements: result.requirements,
      decisions: [],
    };
    setExtractionResult(initialSnapshot);
    setVersionHistory([initialSnapshot]);
    setViewingVersionId(initialSnapshot.jdVersionId);
    setReviewItems(normalizedItems);
    setActiveFilter('ALL');
    setReviewStatusFilter('ALL');
    setApproveState('idle');
    setApproveFeedback(null);
    setMatchResult(null);
    setMatchState('idle');
    setMatchFeedback(null);
    lastApproveIdempotencyRef.current = { signature: null, key: null };
    lastMatchIdempotencyRef.current = { signature: null, key: null };
    const firstHighlightable = normalizedItems.find((r) => typeof r.startOffset === 'number');
    setSelectedReqId(firstHighlightable ? firstHighlightable.uid : normalizedItems[0]?.uid || null);
  }, []);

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
      setApproveFeedback(null);

      // Chế độ xem thử DEV (?demo=1): chạy mô phỏng cục bộ động, KHÔNG gọi mạng và KHÔNG ghi storage
      if (isDemoPreview) {
        inFlightRef.current = true;
        setSubmitState('polling');
        setActiveJobInfo({
          jdVersionId: 'demo-jd-v1',
          jobId: 'demo-job',
          state: 'QUEUED',
        });

        await new Promise((resolve) => setTimeout(resolve, 60));

        const extracted = simulateLocalJdExtraction(jdText, preferences.feedbackLang || activeUiLang);
        const result = {
          jdVersionId: 'demo-jd-v1',
          rootId: 'demo-jd-v1',
          rev: 1,
          originalText: jdText,
          sourceUrl: sourceUrl.trim() || null,
          taskLang: preferences.taskLang || 'ja',
          feedbackLang: preferences.feedbackLang || activeUiLang,
          approvedAt: null,
          draft: true,
          requirements: extracted,
        };
        applyInitialExtractionResult(result);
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

        applyInitialExtractionResult(result);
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
      applyInitialExtractionResult,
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

  // --- T008: Thao tác duyệt từng dòng (trong bộ nhớ đến khi chốt) ---

  const handleConfirmLine = (uid) => {
    setApproveFeedback(null);
    setReviewItems((prev) =>
      prev.map((item) => {
        if (item.uid !== uid) return item;
        if (item.category !== 'UNCLEAR' && (!item.quote || item.quote.length === 0)) {
          return { ...item, editError: rvt.editQuoteRequiredForPromote };
        }
        return {
          ...item,
          reviewStatus: 'confirmed',
          isEditing: false,
          editError: null,
        };
      })
    );
  };

  const handleRemoveLine = (uid) => {
    setApproveFeedback(null);
    setReviewItems((prev) =>
      prev.map((item) =>
        item.uid === uid
          ? { ...item, reviewStatus: 'removed', isEditing: false, editError: null }
          : item
      )
    );
  };

  const handleUndoLine = (uid) => {
    setApproveFeedback(null);
    setReviewItems((prev) =>
      prev.map((item) =>
        item.uid === uid
          ? { ...item, reviewStatus: 'pending', isEditing: false, editError: null }
          : item
      )
    );
  };

  const handleStartEditLine = (uid) => {
    setSelectedReqId(uid);
    setApproveFeedback(null);
    setReviewItems((prev) =>
      prev.map((item) =>
        item.uid === uid
          ? {
              ...item,
              isEditing: true,
              editCategory: item.category,
              editText: item.text,
              editError: null,
            }
          : item
      )
    );
  };

  const handleCancelEditLine = (uid) => {
    setReviewItems((prev) =>
      prev.map((item) =>
        item.uid === uid
          ? {
              ...item,
              isEditing: false,
              editCategory: item.category,
              editText: item.text,
              editError: null,
            }
          : item
      )
    );
  };

  const handleEditFieldChange = (uid, field, value) => {
    setReviewItems((prev) =>
      prev.map((item) =>
        item.uid === uid
          ? { ...item, [field]: value, editError: null }
          : item
      )
    );
  };

  const handleSaveEditLine = (uid) => {
    setApproveFeedback(null);
    setReviewItems((prev) =>
      prev.map((item) => {
        if (item.uid !== uid) return item;
        const trimmedText = typeof item.editText === 'string' ? item.editText.trim() : '';
        if (trimmedText.length === 0 || countCodePoints(trimmedText) > MAX_CRITERION_LENGTH) {
          return { ...item, editError: rvt.editTextRequired };
        }
        const nextCategory = item.editCategory;
        if (nextCategory !== 'UNCLEAR' && (!item.quote || item.quote.length === 0)) {
          return { ...item, editError: rvt.editQuoteRequiredForPromote };
        }
        const changed = nextCategory !== item.category || trimmedText !== item.text;
        // Quy tắc T008: Sửa lại dòng đã xác nhận thì yêu cầu xác nhận lại (về pending)
        const nextStatus =
          changed && item.reviewStatus === 'confirmed' ? 'pending' : item.reviewStatus;
        return {
          ...item,
          category: nextCategory,
          text: trimmedText,
          reviewStatus: nextStatus,
          isEditing: false,
          editError: null,
        };
      })
    );
  };

  // --- T008: Chốt phiên bản mới (AUX-013 PUT /api/v1/job-descriptions/{id}/requirements) ---

  const runApproveVersion = useCallback(
    async ({ forceNewIdempotencyKey = false } = {}) => {
      if (approveInFlightRef.current || !latestVersion || isViewingHistoryReadOnly) {
        return;
      }
      if (reviewCounts.pending > 0) {
        return;
      }

      const confirmedLines = reviewItems.filter((item) => item.reviewStatus === 'confirmed');
      const removedCountLocal = reviewItems.filter((item) => item.reviewStatus === 'removed').length;

      // Chế độ xem thử DEV (?demo=1): chỉ tạo phiên bản mới trong bộ nhớ (không gọi mạng, không ghi storage)
      if (isDemoPreview) {
        approveInFlightRef.current = true;
        setApproveState('approving');
        setApproveFeedback(null);

        await new Promise((resolve) => setTimeout(resolve, 40));

        const nextRev = latestVersion.rev + 1;
        const nextVersionId = `demo-jd-v${nextRev}`;
        const nowIso = new Date().toISOString();

        let confirmedCount = 0;
        let editedCount = 0;
        const nextRequirements = confirmedLines.map((item, idx) => {
          const isEdited =
            item.category !== item.originalCategory ||
            item.text !== item.originalText ||
            item.quote !== item.originalQuote;
          if (isEdited) editedCount += 1;
          else confirmedCount += 1;
          return {
            id: `${nextVersionId}-req-${idx + 1}`,
            sourceRequirementId: item.id,
            seq: idx + 1,
            category: item.category,
            text: item.text,
            quote: item.quote,
            startOffset: item.startOffset,
            endOffset: item.endOffset,
            skillCode: item.skillCode,
            draft: false,
          };
        });

        const nextSnapshot = {
          jdVersionId: nextVersionId,
          rootId: latestVersion.rootId,
          parentId: latestVersion.jdVersionId,
          rev: nextRev,
          originalText: latestVersion.originalText,
          sourceUrl: latestVersion.sourceUrl,
          taskLang: latestVersion.taskLang,
          feedbackLang: latestVersion.feedbackLang,
          approvedAt: nowIso,
          draft: false,
          requirements: nextRequirements,
        };

        setVersionHistory((prev) => [...prev, nextSnapshot]);
        setExtractionResult(nextSnapshot);
        setViewingVersionId(nextSnapshot.jdVersionId);
        const nextReviewRows = toReviewItems(nextRequirements, 'confirmed');
        setReviewItems(nextReviewRows);
        setActiveFilter('ALL');
        setReviewStatusFilter('ALL');
        const firstHighlightable = nextReviewRows.find((r) => typeof r.startOffset === 'number');
        setSelectedReqId(firstHighlightable ? firstHighlightable.uid : nextReviewRows[0]?.uid || null);
        setApproveState('succeeded');
        setApproveFeedback({
          type: 'success',
          title: rvt.approvedSuccessTitle(nextRev),
          detail: `${rvt.approvedSuccessDetail(confirmedCount, editedCount, removedCountLocal)} ${rvt.approvedDemoNote}`,
          retryable: false,
        });
        setMatchResult((prev) =>
          prev
            ? {
                ...prev,
                stale: true,
                rerunRequired: true,
                staleReasons: prev.staleReasons?.includes('JD_VERSION_SUPERSEDED')
                  ? prev.staleReasons
                  : [...(prev.staleReasons || []), 'JD_VERSION_SUPERSEDED'],
              }
            : null
        );
        approveInFlightRef.current = false;
        return;
      }

      if (!accessToken) {
        setApproveState('error');
        setApproveFeedback({
          type: 'auth',
          title: jdt.feedback.authRequiredTitle,
          detail: jdt.feedback.authRequiredDetail,
          retryable: false,
        });
        return;
      }

      const payloadItems = confirmedLines.map((item) => {
        const clean = {
          category: item.category,
          text: item.text,
          quote: item.quote,
        };
        if (item.id) {
          clean.id = item.id;
        }
        return clean;
      });

      const signature = buildApproveRequirementsSignature({
        jdVersionId: latestVersion.jdVersionId,
        requirements: payloadItems,
      });

      let idempotencyKey;
      if (
        !forceNewIdempotencyKey &&
        lastApproveIdempotencyRef.current.signature === signature &&
        lastApproveIdempotencyRef.current.key
      ) {
        idempotencyKey = lastApproveIdempotencyRef.current.key;
      } else {
        idempotencyKey = generateJdIdempotencyKey();
        lastApproveIdempotencyRef.current = { signature, key: idempotencyKey };
      }

      approveInFlightRef.current = true;
      setApproveState('approving');
      setApproveFeedback(null);

      try {
        const saved = await approveJobDescriptionRequirements({
          jdVersionId: latestVersion.jdVersionId,
          requirements: payloadItems,
          idempotencyKey,
          accessToken,
          baseUrl: apiBaseUrl,
          fetchImpl,
        });

        const nextSnapshot = {
          jdVersionId: saved.jdVersionId,
          rootId: saved.rootId,
          parentId: saved.parentId,
          rev: saved.rev,
          originalText: saved.originalText,
          sourceUrl: saved.sourceUrl || null,
          taskLang: saved.taskLang,
          feedbackLang: saved.feedbackLang,
          approvedAt: saved.approvedAt,
          draft: false,
          requirements: saved.requirements || [],
          decisions: saved.decisions || [],
        };

        setVersionHistory((prev) => [...prev, nextSnapshot]);
        setExtractionResult(nextSnapshot);
        setViewingVersionId(nextSnapshot.jdVersionId);
        const nextReviewRows = toReviewItems(saved.requirements || [], 'confirmed');
        setReviewItems(nextReviewRows);
        setActiveFilter('ALL');
        setReviewStatusFilter('ALL');
        const firstHighlightable = nextReviewRows.find((r) => typeof r.startOffset === 'number');
        setSelectedReqId(firstHighlightable ? firstHighlightable.uid : nextReviewRows[0]?.uid || null);
        setApproveState('succeeded');
        setApproveFeedback({
          type: 'success',
          title: rvt.approvedSuccessTitle(saved.rev),
          detail: rvt.approvedSuccessDetail(
            saved.confirmedCount ?? 0,
            saved.editedCount ?? 0,
            saved.removedCount ?? removedCountLocal
          ),
          retryable: false,
        });
        setMatchResult((prev) =>
          prev
            ? {
                ...prev,
                stale: true,
                rerunRequired: true,
                staleReasons: prev.staleReasons?.includes('JD_VERSION_SUPERSEDED')
                  ? prev.staleReasons
                  : [...(prev.staleReasons || []), 'JD_VERSION_SUPERSEDED'],
              }
            : null
        );
        lastApproveIdempotencyRef.current = { signature: null, key: null };
      } catch (err) {
        const mapped = mapApiErrorToFeedback(err);
        if (mapped.resetKey) {
          lastApproveIdempotencyRef.current = { signature: null, key: null };
        }
        if (mapped.type === 'network') {
          mapped.detail = rvt.approveNetworkDetail;
        }
        setApproveFeedback(mapped);
        setApproveState('error');
      } finally {
        approveInFlightRef.current = false;
      }
    },
    [
      accessToken,
      apiBaseUrl,
      fetchImpl,
      isDemoPreview,
      isViewingHistoryReadOnly,
      jdt.feedback.authRequiredDetail,
      jdt.feedback.authRequiredTitle,
      latestVersion,
      mapApiErrorToFeedback,
      reviewCounts.pending,
      reviewItems,
      rvt,
    ]
  );

  // --- T009: Đối chiếu năng lực với yêu cầu JD đã duyệt (API-026 POST /api/v1/job-descriptions/{id}/matches) ---

  const handleDemoPresetChange = useCallback((nextPreset) => {
    setDemoPreset(nextPreset);
    setDemoProfile(createDemoProfilePreset(nextPreset));
    setMatchFeedback(null);
    setMatchResult((prev) =>
      prev
        ? {
            ...prev,
            stale: true,
            rerunRequired: true,
            staleReasons: prev.staleReasons?.includes('PROFILE_VERSION_SUPERSEDED')
              ? prev.staleReasons
              : [...(prev.staleReasons || []), 'PROFILE_VERSION_SUPERSEDED'],
          }
        : null
    );
  }, []);

  const handleSimulateStaleSource = useCallback(() => {
    setDemoProfile((prev) => ({
      ...prev,
      profileVersionId: `demo-profile-v${prev.profileRev + 1}`,
      profileRev: prev.profileRev + 1,
    }));
    setMatchResult((prev) =>
      prev
        ? {
            ...prev,
            stale: true,
            rerunRequired: true,
            staleReasons: prev.staleReasons?.includes('PROFILE_VERSION_SUPERSEDED')
              ? prev.staleReasons
              : [...(prev.staleReasons || []), 'PROFILE_VERSION_SUPERSEDED'],
          }
        : null
    );
  }, []);

  const handleSimulateDeleteSource = useCallback(() => {
    const deletedIds = new Set(
      (demoProfile.facts || [])
        .filter((f) => f.confirmed)
        .slice(0, 1)
        .map((f) => f.id)
    );
    if (deletedIds.size === 0) return;

    setDemoProfile((prev) => ({
      ...prev,
      facts: (prev.facts || []).filter((f) => !deletedIds.has(f.id)),
    }));
    setMatchResult((prev) => {
      if (!prev) return null;
      const nextItems = (prev.items || []).map((item) => {
        const hadDeleted = (item.evidences || []).some((ev) => deletedIds.has(ev.sourceId));
        if (!hadDeleted) return item;
        return {
          ...item,
          evidences: (item.evidences || []).filter((ev) => !deletedIds.has(ev.sourceId)),
          matchedPart: null,
          hiddenDueToDeletedSource: true,
        };
      });
      return {
        ...prev,
        stale: true,
        sourceDeleted: true,
        rerunRequired: true,
        staleReasons: prev.staleReasons?.includes('EVIDENCE_SOURCE_DELETED')
          ? prev.staleReasons
          : [...(prev.staleReasons || []), 'EVIDENCE_SOURCE_DELETED'],
        items: nextItems,
      };
    });
  }, [demoProfile.facts]);

  const runJdMatch = useCallback(
    async ({ forceNewIdempotencyKey = false } = {}) => {
      if (matchInFlightRef.current || !latestVersion || latestVersion.draft) {
        return;
      }

      // Chế độ xem thử DEV (?demo=1): tính động trong bộ nhớ, không gửi mạng, không ghi storage
      if (isDemoPreview) {
        matchInFlightRef.current = true;
        setMatchState('matching');
        setMatchFeedback(null);

        await new Promise((resolve) => setTimeout(resolve, 40));

        const computed = evaluateLocalDemoMatch({
          jdVersion: latestVersion,
          profileSnapshot: demoProfile,
          feedbackLang: preferences.feedbackLang || activeUiLang,
        });
        setMatchResult(computed);
        setMatchState('succeeded');
        matchInFlightRef.current = false;
        return;
      }

      if (!accessToken) {
        setMatchState('error');
        setMatchFeedback({
          type: 'auth',
          title: jdt.feedback.authRequiredTitle,
          detail: jdt.feedback.authRequiredDetail,
          retryable: false,
        });
        return;
      }

      // Chỉ gửi đúng schema API-026: profileVersionId, targetId, requirements (id bản mới đã duyệt, category, text, quote)
      const strictRequirements = (latestVersion.requirements || []).map((req) => {
        const clean = {
          category: req.category,
          text: typeof req.text === 'string' ? req.text.trim() : '',
          quote: typeof req.quote === 'string' ? req.quote : '',
        };
        if (req.id) {
          clean.id = req.id;
        }
        return clean;
      });

      const signature = buildJdMatchSignature({
        jdVersionId: latestVersion.jdVersionId,
        profileVersionId,
        targetId,
        requirements: strictRequirements,
      });

      let idempotencyKey;
      if (
        !forceNewIdempotencyKey &&
        lastMatchIdempotencyRef.current.signature === signature &&
        lastMatchIdempotencyRef.current.key
      ) {
        idempotencyKey = lastMatchIdempotencyRef.current.key;
      } else {
        idempotencyKey = generateJdIdempotencyKey();
        lastMatchIdempotencyRef.current = { signature, key: idempotencyKey };
      }

      matchInFlightRef.current = true;
      setMatchState('matching');
      setMatchFeedback(null);

      try {
        const saved = await createJdMatch({
          jdVersionId: latestVersion.jdVersionId,
          profileVersionId,
          targetId,
          requirements: strictRequirements,
          idempotencyKey,
          accessToken,
          baseUrl: apiBaseUrl,
          fetchImpl,
        });
        setMatchResult(saved);
        setMatchState('succeeded');
        lastMatchIdempotencyRef.current = { signature: null, key: null };
      } catch (err) {
        const mapped = mapApiErrorToFeedback(err);
        if (mapped.resetKey) {
          lastMatchIdempotencyRef.current = { signature: null, key: null };
        }
        if (mapped.type === 'network') {
          mapped.detail = jdt.matching.matchNetworkDetail;
        }
        setMatchFeedback(mapped);
        setMatchState('error');
      } finally {
        matchInFlightRef.current = false;
      }
    },
    [
      accessToken,
      activeUiLang,
      apiBaseUrl,
      demoProfile,
      fetchImpl,
      isDemoPreview,
      jdt.feedback.authRequiredDetail,
      jdt.feedback.authRequiredTitle,
      jdt.matching.matchNetworkDetail,
      latestVersion,
      mapApiErrorToFeedback,
      preferences.feedbackLang,
      profileVersionId,
      targetId,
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
    setVersionHistory([]);
    setViewingVersionId(null);
    setReviewItems([]);
    setSelectedReqId(null);
    setActiveJobInfo(null);
    setSubmitState('idle');
    setApproveState('idle');
    setApiFeedback(null);
    setApproveFeedback(null);
  };

  const isBusy = submitState === 'submitting' || submitState === 'polling';
  const isApproving = approveState === 'approving';

  const statusPill = useMemo(() => {
    if (isBusy || isApproving) {
      return {
        text: isApproving ? rvt.approvingButton : jdt.statusBadgeProcessing,
        classes: 'border-[#DCE3DF] bg-[#E8EFEB] text-[#285C57]',
        dot: 'bg-[#285C57]',
      };
    }
    if (viewingVersion) {
      if (!viewingVersion.draft) {
        return {
          text: rvt.versionBadgeApproved(viewingVersion.rev),
          classes: 'border-[#B9DCCB] bg-[#E8F4EE] text-[#287052]',
          dot: 'bg-[#287052]',
        };
      }
      return {
        text: rvt.versionBadgeDraft(viewingVersion.rev),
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
  }, [isApproving, isBusy, jdt, rvt, submitState, viewingVersion]);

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

        {/* Tiêu đề trang & trạng thái phiên bản */}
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

        {/* Thông báo phản hồi lỗi API trích xuất (T007) */}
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

        {/* Bố cục chính: Split-pane 2 cột trên Desktop (>= lg), 1 cột trên Mobile (UX-04) */}
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2 lg:items-start lg:gap-5">
          {/* Cột trái: Biểu mẫu dán JD + Trình xem nguyên văn có tô sáng + Lịch sử phiên bản */}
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

            {/* Trình xem JD nguyên văn có tô sáng chính xác đoạn trích [startOffset, endOffset) + Lịch sử phiên bản */}
            {viewingVersion && (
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
                  {renderVerbatimWithHighlight(viewingVersion.originalText, selectedRequirement)}
                </div>

                {/* Lịch sử phiên bản (UX-04: xem bản cũ & bản mới) */}
                {versionHistory.length > 0 && (
                  <div
                    data-testid="jd-version-history"
                    className="mt-3.5 flex flex-wrap items-center justify-between gap-2 border-t border-[#DCE3DF] pt-3"
                  >
                    <span className="text-xs font-medium text-[#526763]">
                      {rvt.versionHistoryTitle}
                    </span>
                    <div className="flex flex-wrap gap-1.5">
                      {versionHistory.map((ver) => {
                        const isActive = viewingVersion.jdVersionId === ver.jdVersionId;
                        return (
                          <button
                            key={ver.jdVersionId}
                            type="button"
                            data-testid={`jd-version-chip-v${ver.rev}`}
                            aria-pressed={isActive}
                            onClick={() => {
                              setViewingVersionId(ver.jdVersionId);
                              setActiveFilter('ALL');
                              setReviewStatusFilter('ALL');
                            }}
                            className={`inline-flex min-h-[32px] cursor-pointer items-center rounded-lg border px-2.5 py-1 text-xs font-medium transition-colors ${
                              isActive
                                ? 'border-[#285C57] bg-[#E8EFEB] text-[#285C57]'
                                : 'border-[#DCE3DF] bg-[#F2F3EF] text-[#526763] hover:text-[#203432]'
                            }`}
                          >
                            {ver.draft
                              ? rvt.versionChipDraft(ver.rev)
                              : rvt.versionChipApproved(ver.rev)}
                          </button>
                        );
                      })}
                    </div>
                  </div>
                )}
              </section>
            )}
          </div>

          {/* Cột phải: Danh sách yêu cầu trích xuất & Duyệt từng dòng (T007 + T008) */}
          <section
            aria-label={rvt.panelTitle}
            data-testid="jd-results-panel"
            className="min-w-0 rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4 sm:p-5"
          >
            <div className="flex flex-wrap items-baseline justify-between gap-2">
              <h2 className="text-base font-semibold text-[#203432] sm:text-[18px]">
                {extractionResult ? rvt.panelTitle : jdt.resultsCardTitle}
              </h2>
              {extractionResult && !isViewingHistoryReadOnly && (
                <span
                  data-testid="jd-review-summary"
                  className="text-xs font-medium text-[#526763]"
                >
                  {rvt.summaryText(
                    reviewCounts.confirmed,
                    reviewCounts.removed,
                    reviewCounts.pending
                  )}
                </span>
              )}
            </div>

            {/* Biểu ngữ khi đang xem phiên bản cũ (chỉ đọc) */}
            {isViewingHistoryReadOnly && viewingVersion && (
              <div
                role="note"
                data-testid="jd-history-readonly-banner"
                className="mt-3 flex flex-wrap items-center justify-between gap-2 rounded-xl border border-[#C6A66B]/60 bg-[#FBF6EE] px-3.5 py-2.5 text-xs text-[#203432]"
              >
                <span className="text-[#92601D]">{rvt.viewingHistoryBanner(viewingVersion.rev)}</span>
                <button
                  type="button"
                  data-testid="jd-back-to-latest-btn"
                  onClick={() => setViewingVersionId(latestVersion.jdVersionId)}
                  className="inline-flex min-h-[32px] cursor-pointer items-center rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-2.5 py-1 text-xs font-medium text-[#285C57] hover:bg-[#E8EFEB]"
                >
                  {rvt.backToLatestVersionButton}
                </button>
              </div>
            )}

            {/* Phản hồi lưu / xung đột / lỗi khi chốt phiên bản mới (T008 AUX-013) */}
            {approveFeedback && (
              <div
                role={approveFeedback.type === 'success' ? 'status' : 'alert'}
                aria-live="polite"
                data-testid="jd-approve-feedback"
                data-feedback-type={approveFeedback.type}
                className={`mt-3 flex flex-col gap-2.5 rounded-xl border px-3.5 py-3 text-sm sm:flex-row sm:items-center sm:justify-between ${
                  approveFeedback.type === 'success'
                    ? 'border-[#B9DCCB] bg-[#E8F4EE] text-[#203432]'
                    : 'border-[#E8CACA] bg-[#FBF3F3] text-[#203432]'
                }`}
              >
                <div className="flex min-w-0 items-start gap-2">
                  {approveFeedback.type === 'success' ? (
                    <CheckCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#287052]" />
                  ) : (
                    <XCircleIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#B34F4F]" />
                  )}
                  <div className="min-w-0">
                    <p
                      className={`font-semibold ${
                        approveFeedback.type === 'success' ? 'text-[#287052]' : 'text-[#B34F4F]'
                      }`}
                    >
                      {approveFeedback.title}
                    </p>
                    <p className="mt-0.5 text-[13px] text-[#526763]">{approveFeedback.detail}</p>
                  </div>
                </div>
                {approveFeedback.retryable && (
                  <button
                    type="button"
                    data-testid="jd-approve-retry-btn"
                    disabled={isApproving}
                    onClick={() =>
                      runApproveVersion({
                        forceNewIdempotencyKey: Boolean(approveFeedback.resetKey),
                      })
                    }
                    className="inline-flex min-h-[38px] shrink-0 cursor-pointer items-center gap-1.5 rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3 py-1.5 text-xs font-medium text-[#285C57] hover:bg-[#E8EFEB] disabled:opacity-60"
                  >
                    <RefreshIcon className="h-3.5 w-3.5" />
                    <span>{rvt.retryApproveButton}</span>
                  </button>
                )}
              </div>
            )}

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

            {/* Bộ lọc nhóm yêu cầu (T007) */}
            {extractionResult && (
              <div
                role="group"
                aria-label={jdt.resultsCardTitle}
                className="mt-3 flex flex-wrap gap-1.5"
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

            {/* Bộ lọc trạng thái duyệt từng dòng (T008) */}
            {extractionResult && !isViewingHistoryReadOnly && (
              <div
                role="group"
                aria-label={rvt.panelTitle}
                className="mt-2 flex flex-wrap gap-1.5"
              >
                {[
                  { id: 'ALL', label: rvt.filterAllStatus(reviewCounts.ALL) },
                  { id: 'pending', label: rvt.filterPending(reviewCounts.pending) },
                  { id: 'confirmed', label: rvt.filterConfirmed(reviewCounts.confirmed) },
                  { id: 'removed', label: rvt.filterRemoved(reviewCounts.removed) },
                ].map((chip) => {
                  const active = reviewStatusFilter === chip.id;
                  return (
                    <button
                      key={chip.id}
                      type="button"
                      data-testid={`jd-review-filter-${chip.id.toLowerCase()}`}
                      aria-pressed={active}
                      onClick={() => setReviewStatusFilter(chip.id)}
                      className={`inline-flex min-h-[36px] cursor-pointer items-center rounded-full border px-3 py-1 text-xs font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] ${
                        active
                          ? 'border-[#285C57] bg-[#285C57] text-white'
                          : 'border-[#DCE3DF] bg-white text-[#526763] hover:text-[#203432]'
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

            {/* Danh sách thẻ yêu cầu có thao tác sửa / bỏ / hoàn tác / xác nhận từng dòng */}
            {extractionResult && (
              <div className="mt-3.5 space-y-2.5" data-testid="jd-requirements-list">
                {filteredRequirements.length === 0 ? (
                  <p className="rounded-lg border border-[#DCE3DF] bg-[#F2F3EF]/40 px-4 py-4 text-center text-sm text-[#526763]">
                    {jdt.filterEmptyNote}
                  </p>
                ) : (
                  filteredRequirements.map((req) => {
                    const isSelected = req.uid === selectedReqId;
                    const hasQuote = typeof req.quote === 'string' && req.quote.length > 0;
                    const isRemoved = req.reviewStatus === 'removed';
                    const isConfirmed = req.reviewStatus === 'confirmed';
                    const isEdited =
                      req.category !== req.originalCategory || req.text !== req.originalText;

                    return (
                      <div
                        key={req.uid}
                        data-testid="jd-requirement-card"
                        data-req-id={req.id || ''}
                        data-category={req.category}
                        data-skill-code={req.skillCode || ''}
                        data-start={req.startOffset ?? ''}
                        data-end={req.endOffset ?? ''}
                        data-review-status={req.reviewStatus}
                        onClick={() => setSelectedReqId(req.uid)}
                        className={`rounded-xl border p-3.5 text-left transition-colors ${
                          isRemoved
                            ? 'border-[#DCE3DF] bg-[#F2F3EF]/70 opacity-85'
                            : isSelected
                              ? 'border-[#285C57] bg-[#E8EFEB]/75'
                              : isConfirmed
                                ? 'border-[#B9DCCB] bg-[#F4FAF6]'
                                : 'border-[#DCE3DF] bg-white hover:border-[#6B9188]'
                        }`}
                      >
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <div className="flex flex-wrap items-center gap-1.5">
                            <CategoryBadge category={req.category} labels={jdt.categoryLabel} />
                            <ReviewStatusBadge status={req.reviewStatus} labels={rvt.statusLabel} />
                            {isEdited && !isRemoved && (
                              <span className="rounded-full border border-[#C6A66B]/60 bg-[#FBF6EE] px-2 py-0.5 text-[11px] font-medium text-[#92601D]">
                                {rvt.editedTag}
                              </span>
                            )}
                          </div>

                          {isSelected && hasQuote && !isRemoved && (
                            <span
                              data-testid="jd-highlighting-indicator"
                              className="inline-flex items-center gap-1.5 text-xs font-medium text-[#285C57]"
                            >
                              <span className="h-1.5 w-1.5 rounded-full bg-[#285C57]" aria-hidden="true" />
                              <span>{jdt.highlightingTag}</span>
                            </span>
                          )}
                        </div>

                        {/* Chế độ chỉnh sửa trực tiếp tiêu chí / nhóm (T008) */}
                        {req.isEditing && !isViewingHistoryReadOnly ? (
                          <div
                            className="mt-3 space-y-2.5"
                            onClick={(e) => e.stopPropagation()}
                          >
                            <div>
                              <label
                                htmlFor={`edit-cat-${req.uid}`}
                                className="block text-xs font-medium text-[#526763]"
                              >
                                {rvt.editCategoryLabel}
                              </label>
                              <select
                                id={`edit-cat-${req.uid}`}
                                data-testid="jd-req-edit-category"
                                value={req.editCategory}
                                onChange={(e) =>
                                  handleEditFieldChange(req.uid, 'editCategory', e.target.value)
                                }
                                className="mt-1 min-h-[44px] w-full rounded-lg border border-[#DCE3DF] bg-white px-3 py-2 text-sm text-[#203432] focus:border-[#285C57] focus:outline-none focus:ring-2 focus:ring-[#285C57]/25"
                              >
                                <option value="MUST">{jdt.categoryLabel.MUST}</option>
                                <option value="PREFERRED">{jdt.categoryLabel.PREFERRED}</option>
                                <option value="UNCLEAR">{jdt.categoryLabel.UNCLEAR}</option>
                              </select>
                            </div>

                            <div>
                              <label
                                htmlFor={`edit-text-${req.uid}`}
                                className="block text-xs font-medium text-[#526763]"
                              >
                                {rvt.editTextLabel}
                              </label>
                              <input
                                id={`edit-text-${req.uid}`}
                                data-testid="jd-req-edit-text"
                                type="text"
                                value={req.editText}
                                onChange={(e) =>
                                  handleEditFieldChange(req.uid, 'editText', e.target.value)
                                }
                                className="mt-1 min-h-[44px] w-full rounded-lg border border-[#DCE3DF] bg-white px-3 py-2 text-sm text-[#203432] focus:border-[#285C57] focus:outline-none focus:ring-2 focus:ring-[#285C57]/25"
                              />
                            </div>

                            {req.reviewStatus === 'confirmed' && (
                              <p className="text-xs text-[#92601D]">{rvt.reconfirmHint}</p>
                            )}

                            {req.editError && (
                              <p
                                role="alert"
                                data-testid="jd-req-edit-error"
                                className="flex items-center gap-1.5 text-xs font-medium text-[#B34F4F]"
                              >
                                <XCircleIcon className="h-3.5 w-3.5 shrink-0" />
                                <span>{req.editError}</span>
                              </p>
                            )}

                            <div className="flex flex-wrap gap-2 pt-1">
                              <button
                                type="button"
                                data-testid="jd-req-edit-save-btn"
                                onClick={() => handleSaveEditLine(req.uid)}
                                className="inline-flex min-h-[44px] cursor-pointer items-center justify-center rounded-lg bg-[#285C57] px-3.5 py-2 text-xs font-medium text-white hover:bg-[#204A46] sm:min-h-[36px]"
                              >
                                {rvt.saveEditButton}
                              </button>
                              <button
                                type="button"
                                data-testid="jd-req-edit-cancel-btn"
                                onClick={() => handleCancelEditLine(req.uid)}
                                className="inline-flex min-h-[44px] cursor-pointer items-center justify-center rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3.5 py-2 text-xs font-medium text-[#526763] hover:text-[#203432] sm:min-h-[36px]"
                              >
                                {rvt.cancelEditButton}
                              </button>
                            </div>
                          </div>
                        ) : (
                          <>
                            <p
                              data-testid="jd-requirement-text"
                              className={`mt-2 text-sm font-semibold leading-snug sm:text-[15px] ${
                                isRemoved ? 'text-[#526763] line-through' : 'text-[#203432]'
                              }`}
                            >
                              {req.text}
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

                            {/* Thanh nút hành động duyệt từng dòng (chỉ hiển thị trên phiên bản mới nhất) */}
                            {!isViewingHistoryReadOnly && (
                              <div
                                className="mt-3 flex flex-wrap items-center gap-2 border-t border-[#DCE3DF]/70 pt-2.5"
                                onClick={(e) => e.stopPropagation()}
                              >
                                {isRemoved ? (
                                  <button
                                    type="button"
                                    data-testid="jd-req-undo-btn"
                                    onClick={() => handleUndoLine(req.uid)}
                                    className="inline-flex min-h-[44px] cursor-pointer items-center justify-center rounded-lg border border-[#DCE3DF] bg-white px-3.5 py-1.5 text-xs font-medium text-[#285C57] hover:bg-[#E8EFEB] sm:min-h-[34px]"
                                  >
                                    {rvt.undoButton}
                                  </button>
                                ) : (
                                  <>
                                    {!isConfirmed && (
                                      <button
                                        type="button"
                                        data-testid="jd-req-confirm-btn"
                                        onClick={() => handleConfirmLine(req.uid)}
                                        className="inline-flex min-h-[44px] cursor-pointer items-center justify-center gap-1 rounded-lg bg-[#285C57] px-3.5 py-1.5 text-xs font-medium text-white hover:bg-[#204A46] sm:min-h-[34px]"
                                      >
                                        <CheckIcon className="h-3.5 w-3.5" />
                                        <span>{rvt.confirmButton}</span>
                                      </button>
                                    )}
                                    <button
                                      type="button"
                                      data-testid="jd-req-edit-btn"
                                      onClick={() => handleStartEditLine(req.uid)}
                                      className="inline-flex min-h-[44px] cursor-pointer items-center justify-center rounded-lg border border-[#DCE3DF] bg-white px-3.5 py-1.5 text-xs font-medium text-[#203432] hover:bg-[#F2F3EF] sm:min-h-[34px]"
                                    >
                                      {rvt.editButton}
                                    </button>
                                    <button
                                      type="button"
                                      data-testid="jd-req-remove-btn"
                                      onClick={() => handleRemoveLine(req.uid)}
                                      className="inline-flex min-h-[44px] cursor-pointer items-center justify-center rounded-lg border border-[#E8CACA] bg-[#FBF3F3] px-3.5 py-1.5 text-xs font-medium text-[#B34F4F] hover:bg-[#F5E3E3] sm:min-h-[34px]"
                                    >
                                      {rvt.removeButton}
                                    </button>
                                  </>
                                )}
                              </div>
                            )}
                          </>
                        )}
                      </div>
                    );
                  })
                )}
              </div>
            )}

            {/* Thanh chốt phiên bản đã duyệt (chỉ kích hoạt khi đã xử lý hết các dòng còn chờ) */}
            {extractionResult && !isViewingHistoryReadOnly && (
              <div className="mt-4 space-y-2.5 border-t border-[#DCE3DF] pt-4">
                <p
                  data-testid="jd-approve-readiness-note"
                  className="text-xs leading-relaxed text-[#526763]"
                >
                  {reviewCounts.pending > 0
                    ? rvt.pendingBlockerNote(reviewCounts.pending)
                    : rvt.readyToApproveNote(reviewCounts.confirmed, reviewCounts.removed)}
                </p>

                <button
                  type="button"
                  data-testid="jd-approve-btn"
                  disabled={reviewCounts.pending > 0 || isApproving}
                  onClick={() => runApproveVersion()}
                  className="inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center gap-2 rounded-[10px] bg-[#285C57] px-4 py-2.5 text-sm font-medium text-white transition-colors hover:bg-[#204A46] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] disabled:cursor-not-allowed disabled:opacity-55 sm:text-[15px]"
                >
                  {isApproving ? (
                    <SpinnerIcon className="h-4 w-4 animate-spin" />
                  ) : (
                    <CheckCircleIcon className="h-4 w-4" />
                  )}
                  <span>
                    {isApproving
                      ? rvt.approvingButton
                      : rvt.approveButton(reviewCounts.confirmed)}
                  </span>
                </button>
              </div>
            )}

            {/* Ghi chú phạm vi T008–T009 */}
            <p className="mt-4 border-t border-[#DCE3DF] pt-3 text-xs leading-relaxed text-[#526763]">
              {extractionResult ? rvt.reviewFooterNote : jdt.draftFooterNote}
            </p>
          </section>
        </div>

        {/* T009: Khung đối chiếu năng lực theo bằng chứng (hiển thị ngay sau khi đã chốt phiên bản JD) */}
        {((latestVersion && !latestVersion.draft) || matchResult) && (
          <JdMatchPanel
            latestVersion={latestVersion}
            matchResult={matchResult}
            matchState={matchState}
            matchFeedback={matchFeedback}
            isDemoPreview={isDemoPreview}
            demoPreset={demoPreset}
            onDemoPresetChange={handleDemoPresetChange}
            onSimulateStaleSource={handleSimulateStaleSource}
            onSimulateDeleteSource={handleSimulateDeleteSource}
            onRunMatch={() => runJdMatch()}
            onRetryMatch={(resetKey) => runJdMatch({ forceNewIdempotencyKey: resetKey })}
            jdt={jdt}
            uiLang={activeUiLang}
          />
        )}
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
