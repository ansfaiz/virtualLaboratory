import { useState, useEffect } from 'react'
import { useNavigate, useLocation, Link } from 'react-router-dom'
import {
  FlaskConical, Eye, EyeOff, Lock, Mail, ArrowRight,
  CheckCircle2, BookOpen, ShieldCheck, Code2, Building2
} from 'lucide-react'
import { useAuth } from '../../context/useAuth'
import { DEMO_MODE } from '../../services'
import { getRoleHomePath } from '../../utils'

const SHOW_DEMO_QUICK_FILL = import.meta.env.DEV && DEMO_MODE

const DEMO_ACCOUNTS = SHOW_DEMO_QUICK_FILL ? [
  {
    label: 'Global Admin',
    role: 'GLOBAL_ADMIN',
    email: 'admin@vlab.edu',
    password: 'Admin@123',
    dot: 'bg-walnut-500',
    description: 'Platform & college onboarding',
  },
  {
    label: 'Teacher',
    role: 'TEACHER',
    email: 'priya@cs.edu',
    password: 'Teacher@123',
    dot: 'bg-amber-500',
    description: 'Assignments & grading',
  },
  {
    label: 'Student',
    role: 'STUDENT',
    email: 'student@vlab.edu',
    password: 'Student@123',
    dot: 'bg-sage-500',
    description: 'Code & submit work',
  },
] : []

const PILLARS = [
  { icon: Code2, label: 'Multi-language laboratory', sub: 'Write, compile, and test coursework in one workspace' },
  { icon: BookOpen, label: 'Structured coursework', sub: 'Organized by college, academic batches, sections, and deadlines' },
  { icon: ShieldCheck, label: 'Tenant-isolated academic portal', sub: 'Dedicated workspaces for Deans, instructors, students, and platform admins' },
]

export default function LoginPage() {
  const navigate = useNavigate()
  const { login } = useAuth()
  const location = useLocation()

  const [form, setForm]                 = useState({ email: '', password: '' })
  const [showPassword, setShowPassword] = useState(false)
  const [loading, setLoading]           = useState(false)
  const [error, setError]               = useState(null)
  const [fieldErrors, setFieldErrors]   = useState({})
  const [activeDemo, setActiveDemo]     = useState(null)
  const [registered, setRegistered]     = useState(false)

  useEffect(() => {
    if (new URLSearchParams(location.search).get('registered') === '1') {
      setRegistered(true)
    }
  }, [location])

  const validate = () => {
    const errs = {}
    const email = form.email.trim()
    if (!email) errs.email = 'Email address is required'
    else if (!/^\S+@\S+\.\S+$/.test(email)) errs.email = 'Enter a valid email address'
    if (!form.password) errs.password = 'Password is required'
    setFieldErrors(errs)
    return Object.keys(errs).length === 0
  }

  const mapAuthError = (err) => {
    const data = err?.response?.data
    const code = data?.code
    if (code === 'ACCOUNT_PENDING_APPROVAL') {
      return {
        tone: 'amber',
        title: 'Pending Dean Approval',
        message: 'Your registration is awaiting review by your College Dean.',
        showPendingLink: true,
      }
    }
    if (code === 'ACCOUNT_REJECTED') {
      return {
        tone: 'rose',
        title: 'Registration Rejected',
        message: data?.rejectionReason
          ? `Reason: ${data.rejectionReason}`
          : (data?.message || 'Your registration request was rejected by your College Dean.'),
      }
    }
    if (code === 'ACCOUNT_INACTIVE') {
      return {
        tone: 'amber',
        title: 'Account Inactive',
        message: data?.message || 'Your account has been deactivated. Contact your College Dean.',
      }
    }
    if (code === 'COLLEGE_SUSPENDED') {
      return {
        tone: 'rose',
        title: 'Institution Suspended',
        message: data?.message || 'Your institution is currently suspended.',
      }
    }
    if (code === 'NO_ACTIVE_DEAN_APPOINTMENT') {
      return {
        tone: 'rose',
        title: 'No Active Dean Appointment',
        message: data?.message || 'No active Dean appointment found for your account.',
      }
    }
    return {
      tone: 'rose',
      title: null,
      message: data?.message || 'Invalid email or password. Please try again.',
    }
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError(null)
    if (!validate()) return
    setLoading(true)
    try {
      const user = await login({ email: form.email.trim(), password: form.password })
      navigate(getRoleHomePath(user))
    } catch (err) {
      setError(mapAuthError(err))
    } finally {
      setLoading(false)
    }
  }

  const fillDemo = (acc) => {
    setForm({ email: acc.email, password: acc.password })
    setActiveDemo(acc.role)
    setError(null)
    setFieldErrors({})
  }

  return (
    <div className="min-h-screen bg-[#F7F4EC] flex flex-col lg:flex-row">
      {/* Left Editorial / Library Panel */}
      <aside className="hidden lg:flex flex-col w-[46%] xl:w-[48%] bg-[#EEE8DA] text-[#40352B] p-12 xl:p-14 border-r border-[#E5DCCB] relative overflow-hidden">
        <div className="absolute top-0 inset-x-0 h-1 bg-[#A87950]" />

        <div className="relative z-10 flex flex-col h-full justify-between">
          <div className="flex items-center gap-3.5">
            <div className="w-10 h-10 bg-[#A87950] rounded-xl flex items-center justify-center shadow-paper">
              <FlaskConical className="h-5 w-5 text-[#FFFEFA]" strokeWidth={2} />
            </div>
            <div>
              <p className="font-serif text-lg font-bold text-[#40352B] leading-none">
                Virtual Laboratory
              </p>
              <p className="text-[11px] font-medium text-[#A87950] mt-1 tracking-[0.14em] uppercase">
                VLS Academic Portal
              </p>
            </div>
          </div>

          <div className="my-auto py-10 max-w-md">
            <p className="text-xs font-semibold uppercase tracking-[0.16em] text-[#87947A] mb-4">
              University Coding Studio
            </p>
            <h2 className="font-serif text-4xl xl:text-[2.65rem] font-semibold text-[#40352B] leading-[1.15] tracking-tight">
              A bright, welcoming space for programming coursework.
            </h2>
            <p className="text-[#817568] text-[15px] leading-relaxed mt-5">
              Write, execute, and evaluate laboratory assignments in an academic environment built for clarity and focus.
            </p>

            <div className="mt-10 space-y-5">
              {PILLARS.map(({ icon: Icon, label, sub }) => (
                <div key={label} className="flex items-start gap-3.5">
                  <div className="w-9 h-9 rounded-lg bg-[#FFFEFA] border border-[#E5DCCB] shadow-paper flex items-center justify-center shrink-0 mt-0.5">
                    <Icon className="h-4 w-4 text-[#A87950]" />
                  </div>
                  <div>
                    <p className="text-sm font-semibold text-[#40352B]">{label}</p>
                    <p className="text-xs text-[#817568] mt-0.5 leading-relaxed">{sub}</p>
                  </div>
                </div>
              ))}
            </div>
          </div>

          <div className="pt-6 border-t border-[#E5DCCB] flex items-center justify-between text-xs text-[#817568]">
            <span>Virtual Laboratory System</span>
            <span className="font-mono text-[#A87950]">VLS · Multi-Tenant Edition</span>
          </div>
        </div>
      </aside>

      {/* Right Authentication Panel */}
      <main className="flex-1 flex items-center justify-center p-5 sm:p-10">
        <div className="w-full max-w-[430px] animate-slide-up">
          <div className="flex items-center gap-3 mb-8 lg:hidden">
            <div className="w-9 h-9 bg-[#A87950] rounded-xl flex items-center justify-center shadow-paper">
              <FlaskConical className="h-4 w-4 text-[#FFFEFA]" />
            </div>
            <div>
              <p className="font-serif font-bold text-[#40352B] leading-none">
                Virtual Laboratory
              </p>
              <p className="text-[11px] text-[#A87950] font-medium tracking-wider uppercase mt-0.5">
                VLS Academic Portal
              </p>
            </div>
          </div>

          <div className="bg-[#FFFEFA] rounded-2xl border border-[#E5DCCB] shadow-card p-6 sm:p-8">
            <div className="mb-6">
              <h1 className="font-serif text-2xl sm:text-[1.75rem] font-bold text-[#40352B] tracking-tight">
                Sign in to VLS
              </h1>
              <p className="text-[#817568] text-sm mt-1">
                Enter your academic credentials to access your workspace.
              </p>
            </div>

            {SHOW_DEMO_QUICK_FILL && (
              <>
                <div className="mb-6">
                  <p className="text-[11px] font-semibold text-[#817568] uppercase tracking-[0.08em] mb-2">
                    Demo quick-fill
                  </p>
                  <div className="grid grid-cols-3 gap-2">
                    {DEMO_ACCOUNTS.map(acc => (
                      <button
                        key={acc.role}
                        type="button"
                        onClick={() => fillDemo(acc)}
                        className={`relative flex flex-col items-start px-3 py-2.5 rounded-xl text-left border transition-all duration-150 ${
                          activeDemo === acc.role
                            ? 'border-[#A87950] bg-walnut-50'
                            : 'border-[#E5DCCB] bg-[#F7F4EC] hover:border-walnut-300'
                        }`}
                      >
                        {activeDemo === acc.role && (
                          <CheckCircle2 className="absolute top-2 right-2 h-3.5 w-3.5 text-[#A87950]" />
                        )}
                        <span className={`w-2 h-2 rounded-full mb-1.5 ${acc.dot}`} />
                        <span className="text-xs font-semibold text-[#40352B] leading-none">{acc.label}</span>
                        <span className="text-[10px] text-[#817568] mt-1 leading-tight">{acc.description}</span>
                      </button>
                    ))}
                  </div>
                </div>

                <div className="flex items-center gap-3 mb-5">
                  <div className="flex-1 h-px bg-[#E5DCCB]" />
                  <span className="text-[11px] text-[#817568] font-medium uppercase tracking-wider">Credentials</span>
                  <div className="flex-1 h-px bg-[#E5DCCB]" />
                </div>
              </>
            )}

            <form onSubmit={handleSubmit} className="space-y-4" noValidate>
              {registered && !error && (
                <div className="flex items-center gap-2.5 p-3.5 rounded-xl bg-sage-50 border border-sage-200 animate-slide-up">
                  <CheckCircle2 className="h-4 w-4 text-sage-600 shrink-0" />
                  <p className="text-sm text-sage-700 leading-snug">
                    Registration recorded. Sign in once your account is active.
                  </p>
                </div>
              )}

              {error && (
                <div
                  className={`flex items-start gap-2.5 p-3.5 rounded-xl border animate-slide-up ${
                    error.tone === 'amber'
                      ? 'bg-amber-50 border-amber-200 text-amber-800'
                      : 'bg-rose-50 border-rose-200 text-rose-700'
                  }`}
                  role="alert"
                >
                  <div className={`w-1.5 h-1.5 rounded-full mt-1.5 shrink-0 ${error.tone === 'amber' ? 'bg-amber-500' : 'bg-rose-500'}`} />
                  <div className="text-sm leading-snug space-y-1">
                    {error.title && <p className="font-semibold">{error.title}</p>}
                    <p>{error.message}</p>
                    {error.showPendingLink && (
                      <Link to="/pending-approval" className="inline-block text-xs font-semibold underline">
                        View approval details →
                      </Link>
                    )}
                  </div>
                </div>
              )}

              <div className="space-y-1.5">
                <label htmlFor="login-email" className="block text-xs font-semibold text-[#40352B] uppercase tracking-wide">
                  Email address
                </label>
                <div className="relative">
                  <Mail className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                  <input
                    id="login-email"
                    type="email"
                    required
                    autoComplete="email"
                    value={form.email}
                    onChange={e => {
                      setForm(f => ({ ...f, email: e.target.value }))
                      if (fieldErrors.email) setFieldErrors(fe => ({ ...fe, email: '' }))
                    }}
                    placeholder="you@university.edu"
                    className={`w-full pl-10 pr-4 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border text-[#40352B] placeholder-[#817568]/70 transition-colors focus:outline-none focus:ring-2 ${
                      fieldErrors.email
                        ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20'
                        : 'border-[#E5DCCB] focus:border-[#A87950] focus:ring-[#A87950]/20'
                    }`}
                  />
                </div>
                {fieldErrors.email && (
                  <p className="text-xs text-rose-600">{fieldErrors.email}</p>
                )}
              </div>

              <div className="space-y-1.5">
                <label htmlFor="login-password" className="block text-xs font-semibold text-[#40352B] uppercase tracking-wide">
                  Password
                </label>
                <div className="relative">
                  <Lock className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                  <input
                    id="login-password"
                    type={showPassword ? 'text' : 'password'}
                    required
                    autoComplete="current-password"
                    value={form.password}
                    onChange={e => {
                      setForm(f => ({ ...f, password: e.target.value }))
                      if (fieldErrors.password) setFieldErrors(fe => ({ ...fe, password: '' }))
                    }}
                    placeholder="••••••••"
                    className={`w-full pl-10 pr-11 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border text-[#40352B] placeholder-[#817568]/70 transition-colors focus:outline-none focus:ring-2 ${
                      fieldErrors.password
                        ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20'
                        : 'border-[#E5DCCB] focus:border-[#A87950] focus:ring-[#A87950]/20'
                    }`}
                  />
                  <button
                    type="button"
                    onClick={() => setShowPassword(v => !v)}
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                    className="absolute right-3 top-1/2 -translate-y-1/2 p-1 rounded-lg text-[#817568] hover:text-[#40352B] transition-colors"
                  >
                    {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                  </button>
                </div>
                {fieldErrors.password && (
                  <p className="text-xs text-rose-600">{fieldErrors.password}</p>
                )}
              </div>

              <div className="pt-1">
                <button
                  type="submit"
                  disabled={loading}
                  className="w-full flex items-center justify-center gap-2 px-5 py-2.5 rounded-xl text-sm font-semibold bg-[#A87950] hover:bg-walnut-600 text-[#FFFEFA] shadow-paper transition-colors focus:outline-none focus:ring-2 focus:ring-[#A87950]/40 disabled:opacity-60 disabled:cursor-not-allowed"
                >
                  {loading ? (
                    <>
                      <svg className="animate-spin h-4 w-4 shrink-0" fill="none" viewBox="0 0 24 24">
                        <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                        <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z" />
                      </svg>
                      <span>Signing in…</span>
                    </>
                  ) : (
                    <>
                      <span>Sign in to your account</span>
                      <ArrowRight className="h-4 w-4 shrink-0" />
                    </>
                  )}
                </button>
              </div>
            </form>

            <div className="mt-6 pt-5 border-t border-[#E5DCCB] space-y-2.5 text-center text-sm text-[#817568]">
              <p>
                Onboarding an institution?{' '}
                <Link
                  to="/register/college"
                  className="text-[#A87950] hover:underline font-semibold inline-flex items-center gap-1"
                >
                  <Building2 className="h-3.5 w-3.5" />
                  Register your college
                </Link>
              </p>
              <p className="text-xs">
                Student or teacher?{' '}
                <Link to="/register" className="text-[#40352B] hover:underline font-medium">
                  Create an account
                </Link>
              </p>
            </div>
          </div>

          <p className="mt-6 text-center text-xs text-[#817568]">
            Virtual Laboratory &copy; {new Date().getFullYear()} · Academic Coding Platform
          </p>
        </div>
      </main>
    </div>
  )
}
