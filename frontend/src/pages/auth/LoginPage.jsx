import { useState, useEffect } from 'react'
import { useNavigate, useLocation, Link } from 'react-router-dom'
import { FlaskConical, Eye, EyeOff, Lock, Mail, ArrowRight, CheckCircle2, BookOpen, ShieldCheck, Code2 } from 'lucide-react'
import { useAuth } from '../../context/useAuth'
import { DEMO_MODE } from '../../services'

// ─── Constants ────────────────────────────────────────────────────────────────

const ROLE_ROUTES = {
  ADMIN:   '/admin',
  TEACHER: '/teacher',
  STUDENT: '/student',
}

const SHOW_DEMO_QUICK_FILL = import.meta.env.DEV && DEMO_MODE

const DEMO_ACCOUNTS = SHOW_DEMO_QUICK_FILL ? [
  {
    label: 'Admin',
    role: 'ADMIN',
    email: 'admin@vlab.edu',
    password: 'Admin@123',
    dot: 'bg-walnut-500',
    description: 'Platform & roster control',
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
  { icon: BookOpen, label: 'Structured coursework', sub: 'Organized by academic batches, sections, and deadlines' },
  { icon: ShieldCheck, label: 'Role-based academic portal', sub: 'Dedicated workflows for students, instructors, and administrators' },
]

// ─── Component ────────────────────────────────────────────────────────────────

export default function LoginPage() {
  const navigate = useNavigate()
  const { login } = useAuth()
  const location = useLocation()

  const [form, setForm]               = useState({ email: '', password: '' })
  const [showPassword, setShowPassword] = useState(false)
  const [loading, setLoading]         = useState(false)
  const [error, setError]             = useState('')
  const [fieldErrors, setFieldErrors] = useState({})
  const [activeDemo, setActiveDemo]   = useState(null)
  const [registered, setRegistered]   = useState(false)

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

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError('')
    if (!validate()) return
    setLoading(true)
    try {
      const user = await login({ email: form.email.trim(), password: form.password })
      navigate(ROLE_ROUTES[user.role] || '/student')
    } catch (err) {
      setError(err?.response?.data?.message || 'Invalid email or password. Please try again.')
    } finally {
      setLoading(false)
    }
  }

  const fillDemo = (acc) => {
    setForm({ email: acc.email, password: acc.password })
    setActiveDemo(acc.role)
    setError('')
    setFieldErrors({})
  }

  return (
    <div className="min-h-screen bg-[#F7F4EC] flex flex-col lg:flex-row">

      {/* ── Left Editorial / Library Panel ───────────────────────────────── */}
      <aside className="hidden lg:flex flex-col w-[46%] xl:w-[48%] bg-[#EEE8DA] text-[#40352B] p-12 xl:p-14 border-r border-[#E5DCCB] relative overflow-hidden">
        {/* Subtle top light walnut accent rule */}
        <div className="absolute top-0 inset-x-0 h-1 bg-[#A87950]" />

        <div className="relative z-10 flex flex-col h-full justify-between">
          {/* VLS Brand */}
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

          {/* Editorial Copy */}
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

            {/* Academic pillars */}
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

          {/* Footer citation */}
          <div className="pt-6 border-t border-[#E5DCCB] flex items-center justify-between text-xs text-[#817568]">
            <span>Virtual Laboratory System</span>
            <span className="font-mono text-[#A87950]">VLS · Academic Edition</span>
          </div>
        </div>
      </aside>

      {/* ── Right Authentication Panel ───────────────────────────────────── */}
      <main className="flex-1 flex items-center justify-center p-5 sm:p-10">
        <div className="w-full max-w-[430px] animate-slide-up">

          {/* Mobile / Tablet Header */}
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

            {/* Heading */}
            <div className="mb-6">
              <h1 className="font-serif text-2xl sm:text-[1.75rem] font-bold text-[#40352B] tracking-tight">
                Sign in to VLS
              </h1>
              <p className="text-[#817568] text-sm mt-1">
                Enter your academic credentials to access your workspace.
              </p>
            </div>

            {/* Quick demo account selector (dev + DEMO_MODE only) */}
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

                {/* Divider */}
                <div className="flex items-center gap-3 mb-5">
                  <div className="flex-1 h-px bg-[#E5DCCB]" />
                  <span className="text-[11px] text-[#817568] font-medium uppercase tracking-wider">Credentials</span>
                  <div className="flex-1 h-px bg-[#E5DCCB]" />
                </div>
              </>
            )}

            <form onSubmit={handleSubmit} className="space-y-4" noValidate>
              {/* Registration success banner */}
              {registered && !error && (
                <div className="flex items-center gap-2.5 p-3.5 rounded-xl bg-sage-50 border border-sage-200 animate-slide-up">
                  <CheckCircle2 className="h-4 w-4 text-sage-600 shrink-0" />
                  <p className="text-sm text-sage-700 leading-snug">
                    Account created! Sign in below to continue.
                  </p>
                </div>
              )}

              {/* Server / form error banner */}
              {error && (
                <div className="flex items-start gap-2.5 p-3.5 rounded-xl bg-rose-50 border border-rose-200 animate-slide-up" role="alert">
                  <div className="w-1.5 h-1.5 rounded-full bg-rose-500 mt-1.5 shrink-0" />
                  <p className="text-sm text-rose-700 leading-snug">{error}</p>
                </div>
              )}

              {/* Email */}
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

              {/* Password */}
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

              {/* Submit */}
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

            {/* Sign up link */}
            <p className="mt-6 text-center text-sm text-[#817568]">
              New student?{' '}
              <Link
                to="/signup"
                className="text-[#A87950] hover:underline font-semibold inline-flex items-center gap-1"
              >
                Create student account
                <ArrowRight className="h-3.5 w-3.5" />
              </Link>
            </p>
          </div>

          {/* Footer */}
          <p className="mt-6 text-center text-xs text-[#817568]">
            Virtual Laboratory &copy; {new Date().getFullYear()} · Academic Coding Platform
          </p>
        </div>
      </main>
    </div>
  )
}
