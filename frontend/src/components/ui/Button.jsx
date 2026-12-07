import { cn } from '../../utils'

const variants = {
  primary: 'bg-[#A87950] hover:bg-walnut-600 text-[#FFFEFA] shadow-paper',
  secondary: 'bg-[#F1EBDD] hover:bg-[#E5DCCB] text-[#40352B] border border-[#E5DCCB]',
  ghost: 'hover:bg-[#F1EBDD] text-[#817568] hover:text-[#40352B]',
  danger: 'bg-rose-500 hover:bg-rose-600 text-[#FFFEFA] shadow-paper',
  success: 'bg-[#87947A] hover:bg-sage-600 text-[#FFFEFA] shadow-paper',
  outline: 'border border-[#E5DCCB] bg-[#FFFEFA] hover:bg-[#F1EBDD] text-[#40352B]',
}

const sizes = {
  xs:  'px-2.5 py-1 text-xs rounded-md gap-1',
  sm:  'px-3 py-1.5 text-sm rounded-lg gap-1.5',
  md:  'px-4 py-2 text-sm rounded-lg gap-2',
  lg:  'px-5 py-2.5 text-base rounded-xl gap-2',
}

export default function Button({
  children,
  variant = 'primary',
  size = 'md',
  icon: Icon,
  iconRight: IconRight,
  loading = false,
  disabled = false,
  className,
  ...props
}) {
  return (
    <button
      className={cn(
        'inline-flex items-center justify-center font-medium transition-all duration-150 focus:outline-none focus:ring-2 focus:ring-walnut-500/30 disabled:opacity-50 disabled:cursor-not-allowed select-none',
        variants[variant],
        sizes[size],
        className
      )}
      disabled={disabled || loading}
      {...props}
    >
      {loading ? (
        <svg className="animate-spin h-4 w-4 shrink-0" fill="none" viewBox="0 0 24 24">
          <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
          <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z" />
        </svg>
      ) : Icon ? (
        <Icon className="shrink-0 h-4 w-4" />
      ) : null}
      {children}
      {IconRight && !loading && <IconRight className="shrink-0 h-4 w-4" />}
    </button>
  )
}
