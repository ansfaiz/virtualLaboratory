import { cn, getInitials } from '../../utils'

// ─── Card ─────────────────────────────────────────────────────────────────────
export function Card({ children, className, hover = false, ...props }) {
  return (
    <div
      className={cn(
        'bg-[#FFFEFA] rounded-xl border border-[#E5DCCB]',
        hover ? 'shadow-card transition-all duration-200 hover:shadow-card-hover hover:-translate-y-0.5 cursor-pointer' : 'shadow-card',
        className
      )}
      {...props}
    >
      {children}
    </div>
  )
}

export function CardHeader({ children, className, ...props }) {
  return (
    <div className={cn('px-5 py-4 border-b border-[#E5DCCB]', className)} {...props}>
      {children}
    </div>
  )
}

export function CardBody({ children, className, ...props }) {
  return (
    <div className={cn('px-5 py-4', className)} {...props}>
      {children}
    </div>
  )
}

export function CardFooter({ children, className, ...props }) {
  return (
    <div className={cn('px-5 py-4 border-t border-[#E5DCCB]', className)} {...props}>
      {children}
    </div>
  )
}

// ─── Stats Card ───────────────────────────────────────────────────────────────
export function StatCard({ label, value, icon: Icon, delta, color = 'blue', className }) {
  const colorMap = {
    blue:   { bg: 'bg-walnut-50', icon: 'text-[#A87950]', border: 'border-[#E5DCCB]' },
    green:  { bg: 'bg-sage-50',   icon: 'text-sage-600',  border: 'border-sage-200' },
    amber:  { bg: 'bg-amber-50',  icon: 'text-amber-600', border: 'border-amber-200' },
    violet: { bg: 'bg-violet-50', icon: 'text-violet-600', border: 'border-violet-200' },
    rose:   { bg: 'bg-rose-50',   icon: 'text-rose-600',  border: 'border-rose-200' },
  }
  const c = colorMap[color] || colorMap.blue

  return (
    <Card className={cn('animate-slide-up', className)}>
      <div className="p-5">
        <div className="flex items-start justify-between gap-3">
          <div className="min-w-0">
            <p className="text-[11px] font-semibold text-[#817568] uppercase tracking-[0.08em]">{label}</p>
            <p className="text-3xl font-semibold text-[#40352B] mt-1.5 font-mono tabular-nums">{value ?? '—'}</p>
            {delta !== undefined && (
              <p className={cn('text-xs mt-1.5 font-medium', delta >= 0 ? 'text-sage-700' : 'text-rose-600')}>
                {delta >= 0 ? '↑' : '↓'} {Math.abs(delta)}% from last week
              </p>
            )}
          </div>
          {Icon && (
            <div className={cn('p-2.5 rounded-xl border shrink-0', c.bg, c.border)}>
              <Icon className={cn('h-5 w-5', c.icon)} />
            </div>
          )}
        </div>
      </div>
    </Card>
  )
}

// ─── Badge ────────────────────────────────────────────────────────────────────
export function Badge({ children, variant = 'default', className }) {
  const variants = {
    default:  'bg-[#F1EBDD] text-[#40352B] border border-[#E5DCCB]',
    blue:     'bg-walnut-50 text-walnut-700 border border-walnut-200',
    green:    'bg-sage-50 text-sage-700 border border-sage-200',
    amber:    'bg-amber-50 text-amber-700 border border-amber-200',
    rose:     'bg-rose-50 text-rose-700 border border-rose-200',
    violet:   'bg-violet-50 text-violet-700 border border-violet-200',
  }
  return (
    <span className={cn('inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium', variants[variant] || variants.default, className)}>
      {children}
    </span>
  )
}

// ─── Avatar ───────────────────────────────────────────────────────────────────
export function Avatar({ name, src, size = 'md', className }) {
  const sizes = { xs: 'w-6 h-6 text-xs', sm: 'w-8 h-8 text-xs', md: 'w-9 h-9 text-sm', lg: 'w-11 h-11 text-base', xl: 'w-14 h-14 text-lg' }
  const colors = ['bg-[#A87950]', 'bg-[#87947A]', 'bg-amber-500', 'bg-violet-500', 'bg-rose-500']
  const color = colors[(name?.charCodeAt(0) || 0) % colors.length]

  return (
    <div className={cn('rounded-full flex items-center justify-center font-semibold text-[#FFFEFA] shrink-0 overflow-hidden', sizes[size], src ? '' : color, className)}>
      {src ? <img src={src} alt={name} className="w-full h-full object-cover" /> : getInitials(name)}
    </div>
  )
}

// ─── Spinner ──────────────────────────────────────────────────────────────────
export function Spinner({ size = 'md', className }) {
  const sizes = { sm: 'h-4 w-4', md: 'h-6 w-6', lg: 'h-8 w-8' }
  return (
    <svg className={cn('animate-spin text-[#A87950]', sizes[size], className)} fill="none" viewBox="0 0 24 24">
      <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
      <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z" />
    </svg>
  )
}

// ─── Empty State ──────────────────────────────────────────────────────────────
export function EmptyState({ icon: Icon, title, description, action }) {
  return (
    <div className="flex flex-col items-center justify-center py-14 px-4 text-center">
      {Icon && (
        <div className="w-14 h-14 bg-[#F1EBDD] border border-[#E5DCCB] rounded-2xl flex items-center justify-center mb-4">
          <Icon className="h-7 w-7 text-[#A87950]" />
        </div>
      )}
      <p className="text-base font-medium text-[#40352B]">{title}</p>
      {description && <p className="text-sm text-[#817568] mt-1 max-w-xs">{description}</p>}
      {action && <div className="mt-4">{action}</div>}
    </div>
  )
}

// ─── Loading Skeleton ─────────────────────────────────────────────────────────
export function Skeleton({ className }) {
  return (
    <div className={cn('animate-pulse bg-[#EAE2D1] rounded-md', className)} />
  )
}

// ─── Divider ──────────────────────────────────────────────────────────────────
export function Divider({ label, className }) {
  return (
    <div className={cn('flex items-center gap-3 my-4', className)}>
      <div className="flex-1 h-px bg-[#E5DCCB]" />
      {label && <span className="text-xs text-[#817568] font-medium">{label}</span>}
      <div className="flex-1 h-px bg-[#E5DCCB]" />
    </div>
  )
}
