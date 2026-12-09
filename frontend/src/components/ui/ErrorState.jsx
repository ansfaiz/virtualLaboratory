import { ShieldAlert, FileQuestion, WifiOff, AlertTriangle, RefreshCw } from 'lucide-react'
import Button from './Button'

export default function ErrorState({ status, message, onRetry, title: customTitle, action }) {
  const isForbidden = status === 403
  const isNotFound = status === 404
  const isServer = status != null && status >= 500
  const isNetwork = status === 0

  let Icon = AlertTriangle
  let title = customTitle || 'Unable to load data'
  let description = message || 'An unexpected error occurred while loading this page.'
  let iconBg = 'bg-rose-50 border-rose-200 text-rose-600'

  if (isForbidden) {
    Icon = ShieldAlert
    title = customTitle || 'Access Denied (403)'
    description = message || 'You do not have permission to view this resource.'
    iconBg = 'bg-amber-50 border-amber-200 text-amber-600'
  } else if (isNotFound) {
    Icon = FileQuestion
    title = customTitle || 'Not Found (404)'
    description = message || 'The requested resource could not be found.'
  } else if (isNetwork) {
    Icon = WifiOff
    title = customTitle || 'Network Error'
    description = message || 'Could not reach the server. Check your connection and try again.'
  } else if (isServer) {
    Icon = AlertTriangle
    title = customTitle || `Server Error (${status})`
    description = message || 'The server encountered an error. Please try again.'
  }

  return (
    <div
      role="alert"
      className="flex flex-col items-center justify-center py-12 px-4 text-center rounded-xl border border-[#E5DCCB] bg-[#FFFEFA]"
    >
      <div className={`w-14 h-14 rounded-2xl border flex items-center justify-center mb-4 ${iconBg}`}>
        <Icon className="h-7 w-7" />
      </div>
      <p className="text-base font-semibold text-[#40352B]">{title}</p>
      <p className="text-sm text-[#817568] mt-1 max-w-md">{description}</p>
      <div className="mt-4 flex items-center gap-2">
        {onRetry && (
          <Button variant="outline" size="sm" icon={RefreshCw} onClick={onRetry}>
            Try Again
          </Button>
        )}
        {action}
      </div>
    </div>
  )
}
