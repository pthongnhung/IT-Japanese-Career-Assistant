import { useEffect, useId, useMemo, useRef, useState } from 'react';
import {
  filterTimeZoneOptions,
  getTimeZoneOption,
  getTimeZoneOptions,
} from '../constants/timezones.js';
import { CheckIcon, ChevronDownIcon, GlobeIcon, SearchIcon } from './Icons.jsx';

/**
 * Combobox tìm kiếm và lựa chọn múi giờ IANA hợp lệ (BR-015, I18N-03).
 * Hỗ trợ điều hướng bàn phím (ArrowDown, ArrowUp, Enter, Escape),
 * vùng chạm >= 44px trên Mobile và không tràn ngang.
 */
export default function TimezoneCombobox({ value, lang, onChange, labels, disabled = false }) {
  const [isOpen, setIsOpen] = useState(false);
  const [query, setQuery] = useState('');
  const [highlightedIndex, setHighlightedIndex] = useState(0);

  const listboxId = useId();
  const containerRef = useRef(null);
  const searchInputRef = useRef(null);
  const triggerRef = useRef(null);

  const allOptions = useMemo(() => getTimeZoneOptions(lang), [lang]);
  const selectedOption = useMemo(() => getTimeZoneOption(value, lang), [value, lang]);
  const filteredOptions = useMemo(
    () => filterTimeZoneOptions(allOptions, query).slice(0, 60),
    [allOptions, query]
  );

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

  const handleSelect = (option) => {
    onChange(option.id);
    setIsOpen(false);
    setQuery('');
    triggerRef.current?.focus();
  };

  const handleSearchKeyDown = (event) => {
    if (event.key === 'ArrowDown') {
      event.preventDefault();
      setHighlightedIndex((prev) =>
        filteredOptions.length === 0 ? 0 : Math.min(prev + 1, filteredOptions.length - 1)
      );
    } else if (event.key === 'ArrowUp') {
      event.preventDefault();
      setHighlightedIndex((prev) => Math.max(prev - 1, 0));
    } else if (event.key === 'Enter') {
      event.preventDefault();
      const chosen = filteredOptions[highlightedIndex];
      if (chosen) {
        handleSelect(chosen);
      }
    } else if (event.key === 'Escape') {
      event.preventDefault();
      event.stopPropagation();
      setIsOpen(false);
      setQuery('');
      triggerRef.current?.focus();
    }
  };

  return (
    <div ref={containerRef} className="relative min-w-0">
      <button
        ref={triggerRef}
        type="button"
        role="combobox"
        aria-expanded={isOpen}
        aria-controls={listboxId}
        aria-haspopup="listbox"
        disabled={disabled}
        onClick={() => setIsOpen((prev) => !prev)}
        className="flex min-h-[44px] w-full cursor-pointer items-center justify-between gap-2 rounded-lg border border-[#DCE3DF] bg-[#FAFBF8] px-3 py-2 text-left transition-colors hover:border-[#6B9188] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] disabled:cursor-not-allowed disabled:opacity-60"
      >
        <span className="flex min-w-0 flex-wrap items-baseline gap-x-2 gap-y-0.5">
          <GlobeIcon className="h-4 w-4 shrink-0 self-center text-[#526763]" />
          <span className="text-sm font-medium text-[#203432]">{selectedOption.displayLabel}</span>
          <span className="break-words font-mono text-xs text-[#526763]">{selectedOption.id}</span>
        </span>
        <ChevronDownIcon
          className={`h-4 w-4 shrink-0 text-[#526763] transition-transform duration-150 ${
            isOpen ? 'rotate-180' : ''
          }`}
        />
      </button>

      {isOpen && (
        <div className="mt-1.5 overflow-hidden rounded-[10px] border border-[#DCE3DF] bg-[#FAFBF8] shadow-[0_6px_20px_rgba(32,52,50,0.08)]">
          <div className="flex items-center gap-2 border-b border-[#DCE3DF] bg-[#F2F3EF]/60 px-3 py-2">
            <SearchIcon className="h-4 w-4 shrink-0 text-[#526763]" />
            <input
              ref={searchInputRef}
              type="text"
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              onKeyDown={handleSearchKeyDown}
              placeholder={labels.timezonePlaceholder}
              aria-label={labels.timezonePlaceholder}
              className="min-w-0 flex-1 bg-transparent text-sm text-[#203432] placeholder:text-[#6B9188] focus:outline-none"
            />
          </div>

          <ul
            id={listboxId}
            role="listbox"
            aria-label={labels.timezoneLabel}
            className="max-h-48 overflow-y-auto py-1"
          >
            {filteredOptions.length === 0 ? (
              <li className="px-3 py-2.5 text-xs text-[#526763]">{labels.timezoneNoMatch}</li>
            ) : (
              filteredOptions.map((option, index) => {
                const isSelected = option.id === value;
                const isHighlighted = index === highlightedIndex;
                return (
                  <li key={option.id} role="option" aria-selected={isSelected}>
                    <button
                      type="button"
                      onClick={() => handleSelect(option)}
                      onMouseEnter={() => setHighlightedIndex(index)}
                      className={`flex min-h-[40px] w-full cursor-pointer items-center justify-between gap-2 px-3 py-2 text-left transition-colors ${
                        isSelected
                          ? 'bg-[#E8EFEB] text-[#285C57]'
                          : isHighlighted
                            ? 'bg-[#F2F3EF] text-[#203432]'
                            : 'text-[#203432]'
                      }`}
                    >
                      <span className="flex min-w-0 flex-wrap items-baseline gap-x-2 gap-y-0.5">
                        <span className="text-[13px] font-medium">{option.displayLabel}</span>
                        <span className="font-mono text-xs text-[#526763]">{option.id}</span>
                      </span>
                      {isSelected && <CheckIcon className="h-3.5 w-3.5 shrink-0 text-[#285C57]" />}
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
