import { useState, useCallback } from 'react'
import { CheckCircle2, XCircle, AlertCircle, Info, X } from 'lucide-react'
import { cn } from '../../utils'
import { ToastContext } from './ToastContext'

const icons = {
  success: <CheckCircle2 className="h-4 w-4 text-sage-600" />,
  error:   <XCircle className="h-4 w-4 text-rose-500" />,
  warning: <AlertCircle className="h-4 w-4 text-amber-500" />,
  info:    <Info className="h-4 w-4 text-[#A87950]" />,
}

const borders = {
  success: 'border-l-[#87947A]',
  error:   'border-l-rose-500',
  warning: 'border-l-amber-500',
  info:    'border-l-[#A87950]',
}

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([])

  const add = useCallback((message, type = 'info', duration = 4000) => {
    const id = Date.now() + Math.random()
    setToasts(t => [...t, { id, message, type }])
    setTimeout(() => setToasts(t => t.filter(x => x.id !== id)), duration)
  }, [])

  const remove = useCallback((id) => setToasts(t => t.filter(x => x.id !== id)), [])

  return (
    <ToastContext.Provider value={{ toast: add }}>
      {children}
      <div className="fixed top-4 right-4 z-[100] flex flex-col gap-2 max-w-sm w-full pointer-events-none px-4 sm:px-0">
        {toasts.map(t => (
          <div
            key={t.id}
            className={cn(
              'bg-[#FFFEFA] rounded-xl border border-[#E5DCCB] shadow-card-hover border-l-4 pointer-events-auto',
              'flex items-start gap-3 px-4 py-3 animate-slide-in-right',
              borders[t.type] || borders.info
            )}
          >
            <div className="mt-0.5 shrink-0">{icons[t.type] || icons.info}</div>
            <p className="text-sm text-[#40352B] flex-1 leading-relaxed">{t.message}</p>
            <button
              onClick={() => remove(t.id)}
              className="shrink-0 text-[#817568] hover:text-[#40352B] mt-0.5"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  )
}
