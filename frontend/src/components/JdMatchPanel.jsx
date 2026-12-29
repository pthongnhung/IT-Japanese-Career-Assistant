import {
  formatMatchNumber,
  formatMatchPercent,
  JD_MATCH_RULE_VERSION,
} from '../utils/jdMatching.js';

function CheckCircleIcon({ className = 'h-4 w-4' }) {
  return (
    <svg className={className} viewBox="0 0 20 20" fill="none" aria-hidden="true">
      <circle cx="10" cy="10" r="8" stroke="currentColor" strokeWidth="1.6" />
      <path
        d="M6.7 10.2 9 12.4l4.4-4.7"
        stroke="currentColor"
        strokeWidth="1.7"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function WarningIcon({ className = 'h-4 w-4' }) {
  return (
    <svg className={className} viewBox="0 0 20 20" fill="none" aria-hidden="true">
      <circle cx="10" cy="10" r="8" stroke="currentColor" strokeWidth="1.6" />
      <path d="M10 6.2v4.6" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" />
      <circle cx="10" cy="13.6" r="0.9" fill="currentColor" />
    </svg>
  );
}

function QuestionIcon({ className = 'h-4 w-4' }) {
  return (
    <svg className={className} viewBox="0 0 20 20" fill="none" aria-hidden="true">
      <circle cx="10" cy="10" r="8" stroke="currentColor" strokeWidth="1.6" />
      <path
        d="M8.1 7.8a2 2 0 1 1 3.2 1.6c-.8.6-1.3 1-1.3 2"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinecap="round"
      />
      <circle cx="10" cy="14" r="0.9" fill="currentColor" />
    </svg>
  );
}

function RefreshIcon({ className = 'h-4 w-4' }) {
  return (
    <svg className={className} viewBox="0 0 20 20" fill="none" aria-hidden="true">
      <path
        d="M15.8 9.2A5.8 5.8 0 1 0 14.4 13.7M15.8 9.2V5.3M15.8 9.2H11.9"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function SpinnerIcon({ className = 'h-4 w-4 animate-spin' }) {
  return (
    <svg className={className} viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <circle cx="12" cy="12" r="9" stroke="currentColor" strokeOpacity="0.25" strokeWidth="3" />
      <path d="M21 12a9 9 0 0 0-9-9" stroke="currentColor" strokeWidth="3" strokeLinecap="round" />
    </svg>
  );
}

function getStatusBadgeStyle(status) {
  switch (status) {
    case 'MET':
      return {
        badgeClass: 'border-[#B9DCCB] bg-[#E8F4EE] text-[#287052]',
        cardAccent: 'border-[#DCE3DF]',
        icon: 'check',
      };
    case 'PARTIAL':
      return {
        badgeClass: 'border-[#E6CFA6] bg-[#FBF6EE] text-[#92601D]',
        cardAccent: 'border-[#E6CFA6]/80',
        icon: 'warn',
      };
    case 'NEEDS_VERIFICATION':
      return {
        badgeClass: 'border-[#E6CFA6] bg-[#FBF6EE] text-[#92601D]',
        cardAccent: 'border-[#E6CFA6]',
        icon: 'question',
      };
    case 'MISSING_EVIDENCE':
      return {
        badgeClass: 'border-[#E8CACA] bg-[#FBF3F3] text-[#B34F4F]',
        cardAccent: 'border-[#E8CACA]',
        icon: 'warn',
      };
    default:
      return {
        badgeClass: 'border-[#DCE3DF] bg-[#F2F3EF] text-[#526763]',
        cardAccent: 'border-[#DCE3DF]',
        icon: 'question',
      };
  }
}

function getCategoryStyle(category) {
  if (category === 'MUST') {
    return 'border-[#E8CACA] bg-[#FBF3F3] text-[#B34F4F]';
  }
  if (category === 'PREFERRED') {
    return 'border-[#C9DED8] bg-[#E8EFEB] text-[#285C57]';
  }
  return 'border-[#DCE3DF] bg-[#F2F3EF] text-[#526763]';
}

function MatchItemCard({ item, jdt, mt, uiLang, testIdPrefix = 'jd-match-item' }) {
  const style = getStatusBadgeStyle(item.status);
  const weightFormatted = formatMatchNumber(item.weight, uiLang);

  return (
    <article
      data-testid={testIdPrefix}
      data-match-status={item.status}
      data-match-category={item.category}
      className={`rounded-xl border bg-[#FAFBF8] p-3.5 sm:p-4 ${style.cardAccent}`}
    >
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-wrap items-center gap-1.5">
          <span
            className={`inline-flex items-center rounded-md border px-2 py-0.5 text-[11px] font-semibold ${getCategoryStyle(
              item.category
            )}`}
          >
            {jdt.categoryLabel[item.category] || item.category}
          </span>
          <span
            data-testid={`${testIdPrefix}-status`}
            className={`inline-flex items-center gap-1 rounded-md border px-2 py-0.5 text-[11px] font-semibold ${style.badgeClass}`}
          >
            {style.icon === 'check' && <CheckCircleIcon className="h-3.5 w-3.5 shrink-0" />}
            {style.icon === 'warn' && <WarningIcon className="h-3.5 w-3.5 shrink-0" />}
            {style.icon === 'question' && <QuestionIcon className="h-3.5 w-3.5 shrink-0" />}
            <span>{mt.statusLabel[item.status] || item.status}</span>
          </span>
        </div>
        <span className="text-[11px] font-medium text-[#526763]">
          {mt.weightText(weightFormatted)}
        </span>
      </div>

      <h4 className="mt-2 break-words [overflow-wrap:anywhere] text-sm font-semibold text-[#203432] sm:text-[15px]">
        {item.criterion}
      </h4>

      {item.quote ? (
        <p className="mt-1 break-words [overflow-wrap:anywhere] text-xs leading-relaxed text-[#526763]">
          「{item.quote}」
        </p>
      ) : null}

      <p className="mt-2 break-words [overflow-wrap:anywhere] text-[13px] leading-relaxed text-[#203432]">
        {item.reason}
      </p>

      {item.hiddenDueToDeletedSource && (
        <p
          data-testid="jd-match-hidden-note"
          className="mt-2 inline-flex items-center gap-1.5 rounded-lg border border-[#E8CACA] bg-[#FBF3F3] px-2.5 py-1 text-xs font-medium text-[#B34F4F]"
        >
          <WarningIcon className="h-3.5 w-3.5 shrink-0" />
          <span>{mt.hiddenSourceBadge}</span>
        </p>
      )}

      {(item.matchedPart || item.missingPart) && !item.hiddenDueToDeletedSource && (
        <div className="mt-2 flex flex-wrap gap-1.5">
          {item.matchedPart && (
            <span
              data-testid="jd-match-matched-part"
              className="inline-flex items-center gap-1 rounded-md border border-[#B9DCCB] bg-[#E8F4EE] px-2.5 py-0.5 text-xs font-medium text-[#287052]"
            >
              <CheckCircleIcon className="h-3.5 w-3.5 shrink-0" />
              <span>
                {mt.matchedPartLabel} {item.matchedPart}
              </span>
            </span>
          )}
          {item.missingPart && (
            <span
              data-testid="jd-match-missing-part"
              className="inline-flex items-center gap-1 rounded-md border border-[#E8CACA] bg-[#FBF3F3] px-2.5 py-0.5 text-xs font-medium text-[#B34F4F]"
            >
              <WarningIcon className="h-3.5 w-3.5 shrink-0" />
              <span>
                {mt.missingPartLabel} {item.missingPart}
              </span>
            </span>
          )}
        </div>
      )}

      {Array.isArray(item.evidences) && item.evidences.length > 0 && !item.hiddenDueToDeletedSource && (
        <div className="mt-2.5 flex flex-wrap items-center gap-1.5">
          <span className="text-[11px] font-medium text-[#526763]">{mt.evidenceHeading}</span>
          {item.evidences.map((ev, idx) => (
            <span
              key={`${ev.sourceId || idx}-${ev.field}`}
              data-testid="jd-match-evidence-chip"
              className="inline-flex max-w-full items-center gap-1 rounded-md border border-[#DCE3DF] bg-[#F2F3EF] px-2 py-0.5 text-[11px] text-[#203432]"
            >
              <span className="break-words [overflow-wrap:anywhere]">
                {ev.label} ({ev.field} · {ev.locator})
              </span>
            </span>
          ))}
        </div>
      )}

      {(item.verificationQuestion || item.preparationAction) && (
        <div className="mt-2.5 space-y-1.5 rounded-lg border border-[#DCE3DF] bg-[#F2F3EF]/75 p-2.5 text-xs leading-relaxed text-[#203432]">
          {item.verificationQuestion && (
            <p data-testid="jd-match-question" className="break-words [overflow-wrap:anywhere]">
              <span className="font-semibold text-[#285C57]">{mt.questionHeading} </span>
              <span>{item.verificationQuestion}</span>
            </p>
          )}
          {item.preparationAction && (
            <p data-testid="jd-match-action" className="break-words [overflow-wrap:anywhere]">
              <span className="font-semibold text-[#203432]">{mt.actionHeading} </span>
              <span className="text-[#526763]">{item.preparationAction}</span>
            </p>
          )}
        </div>
      )}
    </article>
  );
}

/**
 * Khung Đối chiếu năng lực theo bằng chứng (T009 — FR-JD-002, API-026, BR-007, BR-014, BR-033).
 * Đồng bộ trực tiếp với 2 mẫu Google Stitch:
 * - Desktop VI: T009-JD-Match-Desktop-VI (73c1cff8010b40828c844279171e0c61)
 * - Mobile JA: T009-JD-Match-Mobile-JA (a48f946d44494c81ab2e45b166466e76)
 */
export default function JdMatchPanel({
  latestVersion,
  matchResult,
  matchState,
  matchFeedback,
  isDemoPreview,
  demoPreset,
  onDemoPresetChange,
  onSimulateStaleSource,
  onSimulateDeleteSource,
  onRunMatch,
  onRetryMatch,
  jdt,
  uiLang,
}) {
  const mt = jdt.matching;
  const isMatching = matchState === 'matching';
  const scoreDisplay = matchResult ? formatMatchPercent(matchResult.score, uiLang) : null;
  const numDisplay = matchResult ? formatMatchNumber(matchResult.numerator, uiLang) : '0';
  const denDisplay = matchResult ? formatMatchNumber(matchResult.denominator, uiLang) : '0';

  const items = Array.isArray(matchResult?.items) ? matchResult.items : [];
  const priorityItems = items.filter(
    (item) =>
      (item.category === 'MUST' && item.status !== 'MET') ||
      item.status === 'NEEDS_VERIFICATION'
  );

  return (
    <section
      aria-label={mt.sectionTitle}
      data-testid="jd-match-panel"
      className="mt-6 rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-4 sm:p-5"
    >
      {/* Tiêu đề, phiên bản quy tắc và nút Đối chiếu / Đối chiếu lại */}
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <h2 className="text-lg font-semibold text-[#203432] sm:text-xl">{mt.sectionTitle}</h2>
            <span
              data-testid="jd-match-meta-pill"
              className="inline-flex items-center rounded-full border border-[#DCE3DF] bg-[#F2F3EF] px-2.5 py-0.5 text-xs font-medium text-[#526763]"
            >
              {mt.metaPill(
                matchResult?.jdRev ?? latestVersion.rev,
                matchResult?.profileRev ?? 1,
                matchResult?.ruleVersion ?? JD_MATCH_RULE_VERSION
              )}
            </span>
          </div>
          {!matchResult && (
            <p className="mt-1 text-xs leading-relaxed text-[#526763] sm:text-sm">
              {mt.readyPrompt}
            </p>
          )}
        </div>

        <button
          type="button"
          data-testid="jd-match-btn"
          disabled={isMatching}
          onClick={() => onRunMatch()}
          className="inline-flex min-h-[44px] w-full shrink-0 cursor-pointer items-center justify-center gap-2 rounded-[10px] bg-[#285C57] px-4 py-2.5 text-sm font-medium text-white transition-colors hover:bg-[#204A46] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] disabled:cursor-not-allowed disabled:opacity-60 sm:w-auto"
        >
          {isMatching ? <SpinnerIcon className="h-4 w-4" /> : <RefreshIcon className="h-4 w-4" />}
          <span>
            {isMatching
              ? mt.runningButton
              : matchResult
                ? mt.rerunMatchButton
                : mt.runMatchButton}
          </span>
        </button>
      </div>

      {/* Thanh chọn hồ sơ giả & mô phỏng BR-033 (CHỈ hiển thị trong DEV ?demo=1) */}
      {isDemoPreview && (
        <div
          data-testid="jd-match-demo-controls"
          className="mt-3.5 flex flex-wrap items-center gap-2 rounded-xl border border-[#DCE3DF] bg-[#F2F3EF]/80 p-3 text-xs"
        >
          <label
            htmlFor="jd-demo-profile-select"
            className="font-medium text-[#203432]"
          >
            {mt.demoProfileLabel}:
          </label>
          <select
            id="jd-demo-profile-select"
            data-testid="jd-demo-profile-select"
            value={demoPreset}
            onChange={(e) => onDemoPresetChange(e.target.value)}
            className="min-h-[38px] max-w-full rounded-lg border border-[#DCE3DF] bg-white px-2.5 py-1 text-xs text-[#203432] focus:border-[#285C57] focus:outline-none"
          >
            <option value="tc051">{mt.demoPresetTc051}</option>
            <option value="empty">{mt.demoPresetEmpty}</option>
          </select>

          {matchResult && (
            <>
              <button
                type="button"
                data-testid="jd-demo-simulate-stale-btn"
                onClick={onSimulateStaleSource}
                className="inline-flex min-h-[36px] cursor-pointer items-center rounded-lg border border-[#E6CFA6] bg-[#FBF6EE] px-2.5 py-1 text-xs font-medium text-[#92601D] hover:bg-[#F5E9D3]"
              >
                {mt.demoSimulateStaleButton}
              </button>
              <button
                type="button"
                data-testid="jd-demo-simulate-delete-btn"
                onClick={onSimulateDeleteSource}
                className="inline-flex min-h-[36px] cursor-pointer items-center rounded-lg border border-[#E8CACA] bg-[#FBF3F3] px-2.5 py-1 text-xs font-medium text-[#B34F4F] hover:bg-[#F5E3E3]"
              >
                {mt.demoSimulateDeleteButton}
              </button>
            </>
          )}
        </div>
      )}

      {/* Phản hồi lỗi API / mạng / xung đột khi đối chiếu */}
      {matchFeedback && (
        <div
          role="alert"
          aria-live="polite"
          data-testid="jd-match-feedback"
          data-feedback-type={matchFeedback.type}
          className="mt-3.5 flex flex-col gap-2.5 rounded-xl border border-[#E8CACA] bg-[#FBF3F3] px-3.5 py-3 text-sm text-[#203432] sm:flex-row sm:items-center sm:justify-between"
        >
          <div className="flex min-w-0 items-start gap-2">
            <WarningIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#B34F4F]" />
            <div className="min-w-0">
              <p className="font-semibold text-[#B34F4F]">{matchFeedback.title}</p>
              <p className="mt-0.5 text-[13px] text-[#526763]">{matchFeedback.detail}</p>
            </div>
          </div>
          {matchFeedback.retryable && (
            <button
              type="button"
              data-testid="jd-match-retry-btn"
              disabled={isMatching}
              onClick={() => onRetryMatch(Boolean(matchFeedback.resetKey))}
              className="inline-flex min-h-[38px] shrink-0 cursor-pointer items-center gap-1.5 rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3 py-1.5 text-xs font-medium text-[#285C57] hover:bg-[#E8EFEB] disabled:opacity-60"
            >
              <RefreshIcon className="h-3.5 w-3.5" />
              <span>{mt.retryMatchButton}</span>
            </button>
          )}
        </div>
      )}

      {/* Cảnh báo BR-033: Nguồn thay đổi hoặc bị xóa */}
      {matchResult?.stale && (
        <div
          role="alert"
          data-testid="jd-match-stale-banner"
          data-source-deleted={String(Boolean(matchResult.sourceDeleted))}
          className="mt-3.5 flex flex-col gap-2 rounded-xl border border-[#E6CFA6] bg-[#FBF6EE] px-4 py-3 text-sm text-[#203432] sm:flex-row sm:items-center sm:justify-between"
        >
          <div className="flex min-w-0 items-start gap-2">
            <WarningIcon className="mt-0.5 h-4 w-4 shrink-0 text-[#92601D]" />
            <div className="min-w-0">
              <p className="font-semibold text-[#92601D]">{mt.staleBannerTitle}</p>
              <p className="mt-0.5 text-xs leading-relaxed text-[#526763]">
                {matchResult.sourceDeleted ? mt.staleDeletedDetail : mt.staleBannerDetail}
              </p>
            </div>
          </div>
          <button
            type="button"
            data-testid="jd-match-stale-rerun-btn"
            disabled={isMatching}
            onClick={() => onRunMatch()}
            className="inline-flex min-h-[38px] shrink-0 cursor-pointer items-center justify-center gap-1.5 rounded-lg bg-[#285C57] px-3.5 py-1.5 text-xs font-medium text-white hover:bg-[#204A46]"
          >
            <RefreshIcon className="h-3.5 w-3.5" />
            <span>{mt.rerunMatchButton}</span>
          </button>
        </div>
      )}

      {/* Thẻ tóm tắt tỷ lệ bao phủ & phân bổ trạng thái (đồng bộ Stitch T009) */}
      {matchResult && (
        <>
          <div
            data-testid="jd-match-summary-card"
            className="mt-4 rounded-xl border border-[#DCE3DF] bg-[#F2F3EF]/60 p-4"
          >
            <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
              <div className="min-w-0">
                <div className="flex flex-wrap items-baseline gap-3">
                  <span
                    data-testid="jd-match-score"
                    className={`text-3xl font-bold tracking-tight sm:text-4xl ${
                      matchResult.insufficientData ? 'text-[#526763]' : 'text-[#285C57]'
                    }`}
                  >
                    {scoreDisplay}
                  </span>
                  <span className="text-sm font-semibold text-[#203432]">{mt.coverageLabel}</span>
                </div>

                <p
                  data-testid="jd-match-fraction"
                  className="mt-1.5 text-xs font-medium text-[#203432] sm:text-[13px]"
                >
                  {mt.fractionLabel(numDisplay, denDisplay)}
                  <span className="ml-1.5 font-normal text-[#526763]">· {mt.weightFormula}</span>
                </p>

                <p
                  data-testid="jd-match-disclaimer"
                  className="mt-2 inline-flex items-center gap-1.5 rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-2.5 py-1 text-xs text-[#526763]"
                >
                  <WarningIcon className="h-3.5 w-3.5 shrink-0 text-[#285C57]" />
                  <span>{mt.disclaimer}</span>
                </p>
              </div>

              <div className="flex flex-wrap gap-1.5 lg:max-w-[360px] lg:justify-end">
                <span className="inline-flex items-center gap-1 rounded-full border border-[#B9DCCB] bg-[#E8F4EE] px-2.5 py-1 text-xs font-medium text-[#287052]">
                  <CheckCircleIcon className="h-3.5 w-3.5" />
                  <span>{mt.counts.met(matchResult.metCount)}</span>
                </span>
                <span className="inline-flex items-center gap-1 rounded-full border border-[#E6CFA6] bg-[#FBF6EE] px-2.5 py-1 text-xs font-medium text-[#92601D]">
                  <WarningIcon className="h-3.5 w-3.5" />
                  <span>{mt.counts.partial(matchResult.partialCount)}</span>
                </span>
                <span className="inline-flex items-center gap-1 rounded-full border border-[#E6CFA6] bg-[#FBF6EE] px-2.5 py-1 text-xs font-medium text-[#92601D]">
                  <QuestionIcon className="h-3.5 w-3.5" />
                  <span>{mt.counts.needsVerification(matchResult.needsVerificationCount)}</span>
                </span>
                <span className="inline-flex items-center gap-1 rounded-full border border-[#E8CACA] bg-[#FBF3F3] px-2.5 py-1 text-xs font-medium text-[#B34F4F]">
                  <WarningIcon className="h-3.5 w-3.5" />
                  <span>{mt.counts.missingEvidence(matchResult.missingEvidenceCount)}</span>
                </span>
                <span className="inline-flex items-center gap-1 rounded-full border border-[#DCE3DF] bg-[#FAFBF8] px-2.5 py-1 text-xs font-medium text-[#526763]">
                  <QuestionIcon className="h-3.5 w-3.5" />
                  <span>{mt.counts.unclear(matchResult.unclearCount)}</span>
                </span>
              </div>
            </div>

            {matchResult.insufficientData && (
              <div
                data-testid="jd-match-na-card"
                className="mt-3.5 rounded-xl border border-[#DCE3DF] bg-[#FAFBF8] p-3.5 text-sm text-[#203432]"
              >
                <div className="flex flex-wrap items-center gap-2">
                  <span className="inline-flex items-center rounded-md border border-[#DCE3DF] bg-[#F2F3EF] px-2 py-0.5 text-xs font-bold text-[#203432]">
                    N/A
                  </span>
                  <span className="font-semibold text-[#203432]">{mt.naCardTitle}</span>
                </div>
                <p className="mt-1.5 text-xs leading-relaxed text-[#526763]">
                  {matchResult.insufficientDataReason || mt.naHint}
                </p>
              </div>
            )}
          </div>

          {/* Hai cột Desktop / Một cột Mobile: Ưu tiên mục bắt buộc còn thiếu + Phân rã chi tiết */}
          <div className="mt-5 grid grid-cols-1 gap-5 lg:grid-cols-2 lg:items-start">
            <div data-testid="jd-match-priority-section" className="min-w-0 space-y-3">
              <h3 className="text-sm font-semibold text-[#203432] sm:text-base">
                {mt.priorityColumnTitle}
              </h3>
              {priorityItems.length === 0 ? (
                <p className="rounded-xl border border-dashed border-[#DCE3DF] bg-[#F2F3EF]/50 p-4 text-xs text-[#526763]">
                  {mt.priorityEmptyText}
                </p>
              ) : (
                <div className="space-y-3">
                  {priorityItems.map((item) => (
                    <MatchItemCard
                      key={`prio-${item.itemId || item.jdRequirementId}`}
                      item={item}
                      jdt={jdt}
                      mt={mt}
                      uiLang={uiLang}
                      testIdPrefix="jd-match-priority-item"
                    />
                  ))}
                </div>
              )}
            </div>

            <div data-testid="jd-match-breakdown-section" className="min-w-0 space-y-3">
              <h3 className="text-sm font-semibold text-[#203432] sm:text-base">
                {mt.breakdownColumnTitle}
              </h3>
              {items.length === 0 ? (
                <p className="rounded-xl border border-dashed border-[#DCE3DF] bg-[#F2F3EF]/50 p-4 text-xs text-[#526763]">
                  {mt.breakdownEmptyText}
                </p>
              ) : (
                <div className="space-y-3">
                  {items.map((item) => (
                    <MatchItemCard
                      key={`all-${item.itemId || item.jdRequirementId}`}
                      item={item}
                      jdt={jdt}
                      mt={mt}
                      uiLang={uiLang}
                      testIdPrefix="jd-match-item"
                    />
                  ))}
                </div>
              )}
            </div>
          </div>

          {isDemoPreview && (
            <p className="mt-4 border-t border-[#DCE3DF] pt-3 text-xs text-[#526763]">
              {mt.demoMatchNote}
            </p>
          )}
        </>
      )}
    </section>
  );
}
