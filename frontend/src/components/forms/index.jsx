import { forwardRef, useId } from 'react'
import { ChevronDown } from 'lucide-react'
import { cn } from '../../utils'

export const Input = forwardRef(function Input({ label, error, hint, icon: Icon, className, wrapperClassName, id, ...props }, ref) {
  const generatedId = useId()
  const inputId = id || generatedId

  return (
    <div className={cn('space-y-1.5', wrapperClassName)}>
      {label && <label htmlFor={inputId} className="block text-sm font-medium text-[#40352B]">{label}</label>}
      <div className="relative">
        {Icon && (
          <div className="absolute left-3 top-1/2 -translate-y-1/2 text-[#817568]">
            <Icon className="h-4 w-4" />
          </div>
        )}
        <input
          ref={ref}
          id={inputId}
          className={cn(
            'w-full px-3.5 py-2.5 rounded-lg border text-sm transition-colors focus:outline-none focus:ring-2',
            'bg-[#FFFEFA] text-[#40352B] placeholder-[#817568]/70',
            error
              ? 'border-rose-400 focus:ring-rose-500/20 focus:border-rose-500'
              : 'border-[#E5DCCB] focus:ring-[#A87950]/20 focus:border-[#A87950]',
            Icon && 'pl-9',
            className
          )}
          {...props}
        />
      </div>
      {error && <p className="text-xs text-rose-600">{error}</p>}
      {hint && !error && <p className="text-xs text-[#817568]">{hint}</p>}
    </div>
  )
})

export const Textarea = forwardRef(function Textarea({ label, error, hint, className, wrapperClassName, id, ...props }, ref) {
  const generatedId = useId()
  const textareaId = id || generatedId

  return (
    <div className={cn('space-y-1.5', wrapperClassName)}>
      {label && <label htmlFor={textareaId} className="block text-sm font-medium text-[#40352B]">{label}</label>}
      <textarea
        ref={ref}
        id={textareaId}
        rows={4}
        className={cn(
          'w-full px-3.5 py-2.5 rounded-lg border text-sm transition-colors focus:outline-none focus:ring-2 resize-y',
          'bg-[#FFFEFA] text-[#40352B] placeholder-[#817568]/70',
          error
            ? 'border-rose-400 focus:ring-rose-500/20 focus:border-rose-500'
            : 'border-[#E5DCCB] focus:ring-[#A87950]/20 focus:border-[#A87950]',
          className
        )}
        {...props}
      />
      {error && <p className="text-xs text-rose-600">{error}</p>}
      {hint && !error && <p className="text-xs text-[#817568]">{hint}</p>}
    </div>
  )
})

export function Select({ label, error, hint, children, className, wrapperClassName, id, ...props }) {
  const generatedId = useId()
  const selectId = id || generatedId

  return (
    <div className={cn('space-y-1.5', wrapperClassName)}>
      {label && <label htmlFor={selectId} className="block text-sm font-medium text-[#40352B]">{label}</label>}
      <div className="relative">
        <select
          id={selectId}
          className={cn(
            'w-full px-3.5 pr-9 py-2.5 rounded-lg border text-sm transition-colors focus:outline-none focus:ring-2 appearance-none cursor-pointer disabled:opacity-60 disabled:cursor-not-allowed',
            'bg-[#FFFEFA] text-[#40352B]',
            error
              ? 'border-rose-400 focus:ring-rose-500/20 focus:border-rose-500'
              : 'border-[#E5DCCB] focus:ring-[#A87950]/20 focus:border-[#A87950]',
            className
          )}
          {...props}
        >
          {children}
        </select>
        <ChevronDown className="pointer-events-none absolute right-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
      </div>
      {error && <p className="text-xs text-rose-600">{error}</p>}
      {hint && !error && <p className="text-xs text-[#817568]">{hint}</p>}
    </div>
  )
}

export function SearchInput({ value, onChange, placeholder = 'Search...', className }) {
  return (
    <div className={cn('relative', className)}>
      <svg className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" fill="none" stroke="currentColor" viewBox="0 0 24 24">
        <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" />
      </svg>
      <input
        value={value}
        onChange={e => onChange(e.target.value)}
        placeholder={placeholder}
        className="w-full pl-9 pr-3.5 py-2 rounded-lg border border-[#E5DCCB] bg-[#FFFEFA] text-sm text-[#40352B] placeholder-[#817568]/70 focus:outline-none focus:ring-2 focus:ring-[#A87950]/20 focus:border-[#A87950] transition-colors"
      />
    </div>
  )
}

export { default as AutocompleteSelect } from './AutocompleteSelect'
