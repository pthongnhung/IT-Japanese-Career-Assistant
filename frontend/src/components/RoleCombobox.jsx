import { useEffect, useId, useMemo, useRef, useState } from 'react';
import { filterCareerRoles, getRoleLabel } from '../constants/careerTarget.js';
import { CheckIcon, ChevronDownIcon, SearchIcon } from './Icons.jsx';

/**
 * Combobox tìm kiếm và chọn 1 trong 15 vị trí ứng tuyển đang hoạt động (CareerRoleCatalog T005A).
 *
 * Bảo đảm:
 * - Chỉ hiển thị nhãn thân thiện VI/JA, KHÔNG hiển thị mã kỹ thuật (BACKEND, QA_QC...).
 * - Gõ từ khóa tìm kiếm mà chưa bấm/Enter chọn một mục sẽ KHÔNG được coi là đã chọn vị trí.
 * - Hỗ trợ bàn phím (ArrowDown, ArrowUp, Enter, Escape), tôn trọng IME tiếng Nhật (isComposing),
 *   vùng chạm tối thiểu 44×44px trên Mobile và gắn aria-invalid / aria-describedby cho lỗi.
 */
export default function RoleCombobox({
  id,
  value,
  lang,
  labels,
  errorId,
  hasError = false,
  disabled = false,
  triggerRef,
  onChange,
}) {
  const [isOpen, setIsOpen] = useState(false);
  const [query, setQuery] = useState('');
  const [highlightedIndex, setHighlightedIndex] = useState(0);

  const listboxId = useId();
  const containerRef = useRef(null);
  const searchInputRef = useRef(null);
  const internalTriggerRef = useRef(null);
  const resolvedTriggerRef = triggerRef || internalTriggerRef;

  const selectedLabel = useMemo(() => getRoleLabel(value, lang), [value, lang]);
  const filteredRoles = useMemo(() => filterCareerRoles(query), [query]);

  useEffect(() => {
    if (!isOpen) {
      return;
    }
    const timer = window.setTimeout(() => {
      searchInputRef.current?.focus();
    }, 0);
    return () => window.clearTimeout(timer);
  }, [isOpen]);

  useEffect(() => {
    setHighlightedIndex(0);
  }, [query, isOpen]);

  useEffect(() => {
    if (!isOpen) {
      return;
    }
    const handleOutsideClick = (event) => {
      if (containerRef.current && !containerRef.current.contains(event.target)) {
        setIsOpen(false);
        setQuery('');
      }
    };
    document.addEventListener('mousedown', handleOutsideClick);
    return () => document.removeEventListener('mousedown', handleOutsideClick);
  }, [isOpen]);

  const handleSelect = (role) => {
    onChange(role.code);
    setIsOpen(false);
    setQuery('');
    resolvedTriggerRef.current?.focus();
  };

  const handleSearchKeyDown = (event) => {
    // I18N-04: Không cắt ngang quá trình chốt ký tự của bộ gõ tiếng Nhật (IME)
    if (event.nativeEvent?.isComposing || event.keyCode === 229) {
      return;
    }

    if (event.key === 'ArrowDown') {
      event.preventDefault();
      setHighlightedIndex((prev) =>
        filteredRoles.length === 0 ? 0 : Math.min(prev + 1, filteredRoles.length - 1)
      );
    } else if (event.key === 'ArrowUp') {
      event.preventDefault();
      setHighlightedIndex((prev) => Math.max(prev - 1, 0));
    } else if (event.key === 'Enter') {
      event.preventDefault();
      const chosen = filteredRoles[highlightedIndex];
      if (chosen) {
        handleSelect(chosen);
      }
    } else if (event.key === 'Escape') {
      event.preventDefault();
      event.stopPropagation();
      setIsOpen(false);
      setQuery('');
      resolvedTriggerRef.current?.focus();
    }
  };

  return (
    <div ref={containerRef} className="relative min-w-0">
      <button
        id={id}
        ref={resolvedTriggerRef}
        type="button"
        role="combobox"
        aria-expanded={isOpen}
        aria-controls={listboxId}
        aria-haspopup="listbox"
        aria-invalid={hasError ? 'true' : 'false'}
        aria-describedby={hasError && errorId ? errorId : undefined}
        disabled={disabled}
        data-testid="role-combobox-trigger"
        onClick={() => setIsOpen((prev) => !prev)}
        className={`flex min-h-[44px] w-full cursor-pointer items-center justify-between gap-2 rounded-[10px] border bg-[#FAFBF8] px-3 py-2 text-left transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] disabled:cursor-not-allowed disabled:opacity-60 sm:min-h-[42px] ${
          hasError
            ? 'border-[#B34F4F] bg-[#FBF3F3]/40'
            : 'border-[#DCE3DF] hover:border-[#6B9188]'
        }`}
      >
        <span className="flex min-w-0 items-center gap-2">
          <SearchIcon className="h-4 w-4 shrink-0 text-[#526763]" />
          <span
            className={`truncate text-sm ${
              selectedLabel ? 'font-medium text-[#203432]' : 'text-[#6B9188]'
            }`}
          >
            {selectedLabel || labels.rolePlaceholder}
          </span>
        </span>
        <ChevronDownIcon
          className={`h-4 w-4 shrink-0 text-[#526763] transition-transform duration-150 ${
            isOpen ? 'rotate-180' : ''
          }`}
        />
      </button>

      {isOpen && (
        <div
          data-testid="role-combobox-dropdown"
          className="absolute right-0 left-0 z-30 mt-1.5 overflow-hidden rounded-[10px] border border-[#DCE3DF] bg-[#FAFBF8] shadow-[0_8px_24px_rgba(32,52,50,0.10)]"
        >
          <div className="flex items-center gap-2 border-b border-[#DCE3DF] bg-[#F2F3EF]/70 px-3 py-2">
            <SearchIcon className="h-4 w-4 shrink-0 text-[#526763]" />
            <input
              ref={searchInputRef}
              type="text"
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              onKeyDown={handleSearchKeyDown}
              placeholder={labels.roleSearchPlaceholder}
              aria-label={labels.roleSearchPlaceholder}
              data-testid="role-search-input"
              className="min-w-0 flex-1 bg-transparent text-sm text-[#203432] placeholder:text-[#6B9188] focus:outline-none"
            />
          </div>

          <ul
            id={listboxId}
            role="listbox"
            aria-label={labels.roleLabel}
            className="max-h-56 overflow-y-auto py-1"
          >
            {filteredRoles.length === 0 ? (
              <li
                data-testid="role-no-match"
                className="flex flex-wrap items-center justify-between gap-2 px-3 py-2.5 text-xs text-[#526763]"
              >
                <span>{labels.roleNoMatch}</span>
                {query && (
                  <button
                    type="button"
                    onClick={() => {
                      setQuery('');
                      searchInputRef.current?.focus();
                    }}
                    className="cursor-pointer font-medium text-[#285C57] underline-offset-2 hover:underline"
                  >
                    {labels.roleClearSearch}
                  </button>
                )}
              </li>
            ) : (
              filteredRoles.map((role, index) => {
                const isSelected = role.code === value;
                const isHighlighted = index === highlightedIndex;
                const displayLabel = lang === 'ja' ? role.labelJa : role.labelVi;
                return (
                  <li key={role.code} role="option" aria-selected={isSelected}>
                    <button
                      type="button"
                      onClick={() => handleSelect(role)}
                      onMouseEnter={() => setHighlightedIndex(index)}
                      className={`flex min-h-[44px] w-full cursor-pointer items-center justify-between gap-2 px-3 py-2 text-left text-sm transition-colors sm:min-h-[38px] ${
                        isSelected
                          ? 'bg-[#E8EFEB] font-medium text-[#285C57]'
                          : isHighlighted
                            ? 'bg-[#F2F3EF] text-[#203432]'
                            : 'text-[#203432]'
                      }`}
                    >
                      <span className="min-w-0 break-words">{displayLabel}</span>
                      {isSelected && <CheckIcon className="h-4 w-4 shrink-0 text-[#285C57]" />}
                    </button>
                  </li>
                );
              })
            )}
          </ul>
        </div>
      )}
    </div>
  );
}
