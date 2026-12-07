import { Link } from 'react-router-dom'
import { FlaskConical, ArrowLeft, Home } from 'lucide-react'
import { useAuth } from '../context/useAuth'

const ROLE_HOME = {
  ADMIN:       '/admin',
  TEACHER:     '/teacher',
  STUDENT:     '/student',
  Coordinator: '/admin',
  Deen:        '/admin',
}

export default function NotFoundPage() {
  const { user } = useAuth()
  const homeRoute = user ? (ROLE_HOME[user.role] ?? '/') : '/'

  return (
    <div className="min-h-screen bg-[#F7F4EC] flex items-center justify-center p-6">
      <div className="w-full max-w-lg text-center">

        {/* Logo */}
        <div className="flex items-center justify-center gap-3 mb-10">
          <div className="w-10 h-10 bg-[#A87950] rounded-xl flex items-center justify-center shadow-paper">
            <FlaskConical className="h-5 w-5 text-[#FFFEFA]" strokeWidth={2} />
          </div>
          <span className="font-serif text-lg text-[#40352B] font-bold">Virtual Laboratory</span>
        </div>

        {/* 404 Display */}
        <div className="relative mb-6">
          <p className="font-serif text-[7.5rem] font-bold text-[#E5DCCB] leading-none select-none">
            404
          </p>
          <div className="absolute inset-0 flex items-center justify-center">
            <div className="text-center">
              <p className="text-xs font-semibold uppercase tracking-[0.16em] text-[#A87950]">
                Archive Reference Missing
              </p>
            </div>
          </div>
        </div>

        {/* Message */}
        <h1 className="font-serif text-2xl font-bold text-[#40352B] mb-3">
          Page Not Found
        </h1>
        <p className="text-[#817568] leading-relaxed mb-8 max-w-sm mx-auto text-sm">
          The page you&apos;re looking for doesn&apos;t exist or has been moved. Check the URL and try again.
        </p>

        {/* Actions */}
        <div className="flex flex-col sm:flex-row gap-3 justify-center">
          <Link
            to={homeRoute}
            className="inline-flex items-center justify-center gap-2 px-6 py-3 rounded-xl bg-[#A87950] hover:bg-walnut-600 text-[#FFFEFA] text-sm font-semibold transition-colors shadow-paper"
          >
            <Home className="h-4 w-4" />
            Go to Dashboard
          </Link>
          <button
            onClick={() => window.history.back()}
            className="inline-flex items-center justify-center gap-2 px-6 py-3 rounded-xl bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] text-sm font-semibold hover:bg-[#F1EBDD] transition-colors"
          >
            <ArrowLeft className="h-4 w-4" />
            Go Back
          </button>
        </div>

        {/* Footer */}
        <p className="mt-12 text-xs text-[#817568]">
          Virtual Laboratory © {new Date().getFullYear()}
        </p>
      </div>
    </div>
  )
}
