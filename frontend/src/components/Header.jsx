import { SettingsGearIcon, SpinnerIcon } from './Icons.jsx';

export default function Header({
  lang,
  onChangeLang,
  onOpenSettings,
  settingsButtonRef,
  isLoadingLanguage = false,
  t,
}) {
  return (
    <header className="w-full border-b border-[#DCE3DF] bg-[#FAFBF8]">
      <div className="mx-auto flex h-14 max-w-[1120px] items-center justify-between gap-2 px-3 sm:h-16 sm:gap-3 sm:px-6">
        <div className="flex min-w-0 items-center gap-2 sm:gap-2.5">
          <span
            className="inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-[#285C57] text-xs font-semibold tracking-tight text-white"
            aria-hidden="true"
          >
            {t.brandShort}
          </span>
          <span className="text-[13px] font-semibold leading-tight tracking-tight text-[#203432] sm:text-base sm:leading-normal">
            {t.brandName}
          </span>
        </div>

        <div className="flex shrink-0 items-center gap-1.5 sm:gap-2">
          <div
            role="group"
            aria-label={t.languageGroupLabel}
            aria-busy={isLoadingLanguage}
            className="inline-flex shrink-0 items-center rounded-lg border border-[#DCE3DF] bg-[#F2F3EF] p-0.5"
          >
            <button
              type="button"
              lang="vi"
              aria-label="Tiếng Việt"
              aria-pressed={lang === 'vi'}
              onMouseDown={(event) => event.preventDefault()}
              onClick={() => onChangeLang('vi')}
              className={`inline-flex min-h-[44px] min-w-[44px] cursor-pointer items-center justify-center rounded-md px-2 text-xs font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] sm:min-h-0 sm:min-w-0 sm:px-3 sm:py-1.5 sm:text-[13px] ${
                lang === 'vi'
                  ? 'bg-[#E8EFEB] text-[#285C57]'
                  : 'text-[#526763] hover:text-[#203432]'
              }`}
            >
              <span className="sm:hidden">VI</span>
              <span className="hidden sm:inline">Tiếng Việt</span>
            </button>
            <button
              type="button"
              lang="ja"
              aria-label="日本語"
              aria-pressed={lang === 'ja'}
              onMouseDown={(event) => event.preventDefault()}
              onClick={() => onChangeLang('ja')}
              className={`inline-flex min-h-[44px] min-w-[44px] cursor-pointer items-center justify-center rounded-md px-2 text-xs font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] sm:min-h-0 sm:min-w-0 sm:px-3 sm:py-1.5 sm:text-[13px] ${
                lang === 'ja'
                  ? 'bg-[#E8EFEB] text-[#285C57]'
                  : 'text-[#526763] hover:text-[#203432]'
              }`}
            >
              日本語
            </button>
          </div>

          {onOpenSettings && (
            <button
              ref={settingsButtonRef}
              type="button"
              onClick={onOpenSettings}
              aria-label={t.settingsButtonLabel}
              aria-haspopup="dialog"
              title={t.settingsButtonLabel}
              className="inline-flex min-h-[44px] min-w-[44px] shrink-0 cursor-pointer items-center justify-center rounded-lg border border-transparent text-[#526763] transition-colors hover:border-[#DCE3DF] hover:bg-[#E8EFEB]/70 hover:text-[#285C57] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#285C57] sm:min-h-0 sm:min-w-0 sm:h-9 sm:w-9"
            >
              {isLoadingLanguage ? (
                <SpinnerIcon className="h-[18px] w-[18px] animate-spin text-[#6B9188]" />
              ) : (
                <SettingsGearIcon className="h-[18px] w-[18px]" />
              )}
            </button>
          )}
        </div>
      </div>
    </header>
  );
}
