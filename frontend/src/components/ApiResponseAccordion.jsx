import { useState } from 'react';
import { CheckCircleIcon, ChevronDownIcon, CodeIcon, CopyIcon } from './Icons.jsx';

function JsonPanel({ endpoint, responseObj, t }) {
  const [copied, setCopied] = useState(false);

  const payload =
    responseObj?.data ??
    (responseObj?.errorCode
      ? {
          errorCode: responseObj.errorCode,
          httpStatus: responseObj.httpStatus,
        }
      : null);
  const formatted = payload ? JSON.stringify(payload, null, 2) : t.noData;

  const handleCopy = async () => {
    if (!payload) {
      return;
    }
    try {
      await navigator.clipboard.writeText(formatted);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    } catch {
      // Bỏ qua nếu trình duyệt hạn chế Clipboard API trong ngữ cảnh không hỗ trợ
    }
  };

  return (
    <div className="flex min-w-0 flex-col rounded-[10px] border border-[#DCE3DF] bg-[#F2F3EF]">
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[#DCE3DF] px-3 py-2.5 sm:px-3.5">
        <span className="min-w-0 break-words font-mono text-xs font-medium text-[#203432] sm:text-[13px]">
          {endpoint}
        </span>
        <button
          type="button"
          onClick={handleCopy}
          disabled={!payload}
          className="inline-flex shrink-0 cursor-pointer items-center gap-1 rounded-md border border-[#DCE3DF] bg-[#FAFBF8] px-2.5 py-1 text-xs font-medium text-[#526763] transition-colors hover:border-[#6B9188] hover:text-[#203432] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] disabled:cursor-not-allowed disabled:opacity-50"
        >
          {copied ? (
            <>
              <CheckCircleIcon className="h-3.5 w-3.5 text-[#287052]" />
              <span className="text-[#287052]">{t.copied}</span>
            </>
          ) : (
            <>
              <CopyIcon className="h-3.5 w-3.5" />
              <span>{t.copy}</span>
            </>
          )}
        </button>
      </div>
      <pre
        lang="en"
        className="max-h-64 overflow-auto p-3.5 font-mono text-xs leading-relaxed text-[#203432] sm:text-[13px]"
      >
        {formatted}
      </pre>
    </div>
  );
}

export default function ApiResponseAccordion({ systemCheck, actuatorHealth, t }) {
  // Mặc định thu gọn theo thiết kế T003-System-Check-Laptop-Minimal đã duyệt
  const [isOpen, setIsOpen] = useState(false);

  return (
    <section className="rounded-xl border border-[#DCE3DF] bg-[#FAFBF8]">
      <button
        type="button"
        aria-expanded={isOpen}
        aria-controls="api-response-panel"
        onClick={() => setIsOpen((prev) => !prev)}
        className="grid w-full cursor-pointer grid-cols-[minmax(0,1fr)_auto] items-center gap-x-2 gap-y-2 px-3.5 py-3 text-left transition-colors hover:bg-[#F2F3EF]/60 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] sm:gap-x-3 sm:px-5 sm:py-3.5 lg:grid-cols-[auto_minmax(0,1fr)_auto] lg:gap-y-0"
      >
        <div className="flex min-w-0 items-center gap-2">
          <CodeIcon className="h-4 w-4 shrink-0 text-[#526763]" />
          <span className="text-sm font-medium text-[#203432] sm:text-[15px]">{t.title}</span>
        </div>

        <span className="col-start-2 row-start-1 inline-flex shrink-0 items-center justify-self-end gap-1 text-xs font-medium text-[#526763] sm:text-[13px] lg:col-start-3">
          <span>{isOpen ? t.collapse : t.expand}</span>
          <ChevronDownIcon
            className={`h-4 w-4 transition-transform duration-200 ${isOpen ? 'rotate-180' : ''}`}
          />
        </span>

        <div className="col-span-2 flex flex-wrap items-center gap-1.5 lg:col-span-1 lg:col-start-2 lg:row-start-1">
          <span className="rounded-md border border-[#DCE3DF] bg-[#F2F3EF] px-2 py-0.5 font-mono text-xs text-[#526763]">
            GET /internal/system-check
          </span>
          <span className="rounded-md border border-[#DCE3DF] bg-[#F2F3EF] px-2 py-0.5 font-mono text-xs text-[#526763]">
            GET /actuator/health
          </span>
        </div>
      </button>

      {isOpen && (
        <div
          id="api-response-panel"
          className="grid gap-4 border-t border-[#DCE3DF] p-4 sm:p-5 lg:grid-cols-2"
        >
          <JsonPanel endpoint="GET /internal/system-check" responseObj={systemCheck} t={t} />
          <JsonPanel endpoint="GET /actuator/health" responseObj={actuatorHealth} t={t} />
        </div>
      )}
    </section>
  );
}
