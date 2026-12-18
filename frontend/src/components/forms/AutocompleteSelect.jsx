import { useState, useRef, useEffect, useId } from 'react'
import { ChevronDown, X, Loader2 } from 'lucide-react'
import { cn } from '../../utils'

export default function AutocompleteSelect({
  label,
  placeholder = 'Search...',
  options = [],
  value = null,
  selectedLabel = '',
  query = '',
  onQueryChange,
  onSelect,
  onClear,
  loading = false,
  disabled = false,
  error = '',
  hint = '',
  emptyMessage = 'No matching results',
  icon: Icon,
}) {
  const inputId = useId()
  const containerRef = useRef(null)
  const [open, setOpen] = useState(false)
  const [highlightedIndex, setHighlightedIndex] = useState(0)

  useEffect(() => {
    const handleOutside = (e) => {
      if (containerRef.current && !containerRef.current.contains(e.target)) {
        setOpen(false)
      }
    }
    document.addEventListener('mousedown', handleOutside)
    return () => document.removeEventListener('mousedown', handleOutside)
  }, [])

  useEffect(() => {
    setHighlightedIndex(0)
  }, [options.length, open])

  const displayValue = value != null && !open ? selectedLabel : query

  const handleSelect = (option) => {
    onSelect?.(option)
    setOpen(false)
  }

  const handleClear = (e) => {
    e.stopPropagation()
    onClear?.()
    setOpen(true)
  }

  const handleKeyDown = (e) => {
    if (disabled) return
    if (e.key === 'ArrowDown') {
      e.preventDefault()
      if (!open) setOpen(true)
      else setHighlightedIndex(i => Math.min(i + 1, Math.max(0, options.length - 1)))
    } else if (e.key === 'ArrowUp') {
      e.preventDefault()
      setHighlightedIndex(i => Math.max(i - 1, 0))
    } else if (e.key === 'Enter' && open && options[highlightedIndex]) {
      e.preventDefault()
      handleSelect(options[highlightedIndex])
    } else if (e.key === 'Escape') {
      setOpen(false)
    }
  }

  return (
    <div ref={containerRef} className="space-y-1.5 relative">
      {label && (
        <label htmlFor={inputId} className="block text-xs font-semibold text-[#40352B] uppercase tracking-wide">
          {label}
        </label>
      )}
      <div className="relative">
        {Icon && (
          <Icon className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568] pointer-events-none" />
        )}
        <input
          id={inputId}
          type="text"
          role="combobox"
          aria-expanded={open}
          aria-autocomplete="list"
          autoComplete="off"
          disabled={disabled}
          value={displayValue}
          placeholder={placeholder}
          onFocus={() => {
            if (!disabled) setOpen(true)
          }}
          onChange={(e) => {
            if (value != null) {
              onClear?.()
            }
            onQueryChange?.(e.target.value)
            setOpen(true)
          }}
          onKeyDown={handleKeyDown}
          className={cn(
            'w-full py-2.5 pr-10 rounded-xl text-sm bg-[#FFFEFA] border text-[#40352B] placeholder-[#817568]/70 transition-colors focus:outline-none focus:ring-2 disabled:opacity-60 disabled:cursor-not-allowed disabled:bg-[#F7F4EC]',
            Icon ? 'pl-10' : 'pl-3.5',
            error
              ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20'
              : 'border-[#E5DCCB] focus:border-[#A87950] focus:ring-[#A87950]/20'
          )}
        />
        <div className="absolute right-2.5 top-1/2 -translate-y-1/2 flex items-center gap-1">
          {loading && <Loader2 className="h-4 w-4 text-[#A87950] animate-spin" />}
          {!loading && value != null && !disabled && (
            <button
              type="button"
              onClick={handleClear}
              aria-label="Clear selection"
              className="p-1 rounded-md text-[#817568] hover:text-[#40352B] hover:bg-[#F1EBDD] transition-colors"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          )}
          {!loading && (
            <ChevronDown className={cn('h-4 w-4 text-[#817568] pointer-events-none transition-transform', open && 'rotate-180')} />
          )}
        </div>
      </div>

      {open && !disabled && (
        <div
          role="listbox"
          className="absolute left-0 right-0 top-full mt-1.5 max-h-56 overflow-y-auto rounded-xl bg-[#FFFEFA] border border-[#E5DCCB] shadow-card-hover z-40 py-1"
        >
          {loading ? (
            <div className="px-3.5 py-3 text-xs text-[#817568]">Searching…</div>
          ) : options.length === 0 ? (
            <div className="px-3.5 py-3 text-xs text-[#817568]">{emptyMessage}</div>
          ) : (
            options.map((opt, idx) => {
              const isSelected = value === opt.id
              const isHighlighted = idx === highlightedIndex
              return (
                <button
                  key={opt.id}
                  type="button"
                  role="option"
                  aria-selected={isSelected}
                  onMouseEnter={() => setHighlightedIndex(idx)}
                  onMouseDown={(e) => {
                    e.preventDefault()
                    handleSelect(opt)
                  }}
                  className={cn(
                    'w-full text-left px-3.5 py-2 text-sm transition-colors flex items-center justify-between gap-2',
                    isSelected
                      ? 'bg-[#F1EBDD] text-[#40352B] font-medium'
                      : isHighlighted
                        ? 'bg-[#F7F4EC] text-[#40352B]'
                        : 'text-[#40352B]'
                  )}
                >
                  <span className="truncate">{opt.label}</span>
                  {opt.sublabel && (
                    <span className="text-[11px] font-mono px-1.5 py-0.5 rounded bg-[#F1EBDD] text-[#817568] shrink-0">
                      {opt.sublabel}
                    </span>
                  )}
                </button>
              )
            })
          )}
        </div>
      )}

      {error && <p className="text-xs text-rose-600">{error}</p>}
      {hint && !error && <p className="text-xs text-[#817568]">{hint}</p>}
    </div>
  )
}
