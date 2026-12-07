import { useState } from 'react'
import { useNavigate, Link } from 'react-router-dom'
import {
  FlaskConical, Eye, EyeOff, Lock, Mail, User,
  ArrowRight, CheckCircle2, ArrowLeft, BookMarked, Terminal, Award, Info,
} from 'lucide-react'
import { useAuth } from '../../context/useAuth'
import { userService } from '../../services'

// Public POST /api/users { name, email, password } creates a STUDENT account
// Then auto-login via POST /api/auth/login

const HIGHLIGHTS = [
  { icon: Terminal, label: 'Ready-to-use workspace', sub: 'Code directly in your browser without local setup' },
  { icon: BookMarked, label: 'Assigned lab modules', sub: 'View due dates, problem statements, and starter templates' },
  { icon: Award, label: 'Grades & instructor feedback', sub: 'Track scores and review comments in one place' },
]

// Password strength helper
function getStrength(pw) {
  let score = 0
  if (pw.length >= 8)            score++
  if (/[A-Z]/.test(pw))          score++
  if (/[0-9]/.test(pw))          score++
  if (/[^A-Za-z0-9]/.test(pw))   score++
  return score // 0–4
}

const STRENGTH_LABEL = ['', 'Weak', 'Fair', 'Good', 'Strong']
const STRENGTH_COLOR = ['', 'bg-rose-500', 'bg-amber-500', 'bg-[#A87950]', 'bg-[#87947A]']
const STRENGTH_TEXT  = ['', 'text-rose-600', 'text-amber-600', 'text-walnut-600', 'text-sage-600']

function getSignupErrorMessage(err) {
  if (!err?.response) {
    return 'Unable to reach the server. Please check your connection and try again.'
  }
  const { status } = err.response
  if (status === 400) {
    return 'Invalid input. Please check your name, email, and password and try again.'
  }
  if (status === 409) {
    return 'An account with this email already exists.'
  }
  return 'Unable to complete registration right now. Please try again later.'
}

export default function SignupPage() {
  const navigate = useNavigate()
  const { login } = useAuth()

  const [form, setForm] = useState({
    name: '', email: '', password: '', confirm: '',
  })
  const [fieldErrors, setFieldErrors] = useState({})
  const [showPassword, setShowPassword] = useState(false)
  const [showConfirm, setShowConfirm]   = useState(false)
  const [loading, setLoading]           = useState(false)
  const [error, setError]               = useState('')
  const [success, setSuccess]           = useState(false)

  const strength = getStrength(form.password)

  const set = (key, val) => {
    setForm(f => ({ ...f, [key]: val }))
    if (fieldErrors[key]) setFieldErrors(fe => ({ ...fe, [key]: '' }))
  }

  const validate = () => {
    const errs = {}
    const trimmedName  = form.name.trim()
    const trimmedEmail = form.email.trim()

    if (!trimmedName) errs.name = 'Full name is required'
    if (!trimmedEmail) errs.email = 'Email address is required'
    else if (!/^\S+@\S+\.\S+$/.test(trimmedEmail)) errs.email = 'Enter a valid email address'
    if (!form.password) errs.password = 'Password is required'
    else if (form.password.length < 8) errs.password = 'Password must be at least 8 characters'
    if (!form.confirm) errs.confirm = 'Please confirm your password'
    else if (form.password !== form.confirm) errs.confirm = 'Passwords do not match'

    setFieldErrors(errs)
    if (Object.keys(errs).length > 0) {
      return Object.values(errs)[0]
    }
    return null
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (loading || success) return

    setError('')
    const msg = validate()
    if (msg) { setError(msg); return }

    const trimmedName  = form.name.trim()
    const trimmedEmail = form.email.trim()

    setLoading(true)
    try {
      // Step 1: POST /api/users — create public Student account
      await userService.create({
        name:     trimmedName,
        email:    trimmedEmail,
        password: form.password,
      })
    } catch (err) {
      setSuccess(false)
      setError(getSignupErrorMessage(err))
      setLoading(false)
      return
    }

    // Step 2: Account created — auto-login with the same credentials
    setSuccess(true)
    try {
      const user = await login({ email: trimmedEmail, password: form.password })
      if (!user) {
        navigate('/login?registered=1')
        return
      }
      navigate('/student')
    } catch {
      // Account was created, but auto-login failed — redirect to login page
      navigate('/login?registered=1')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="min-h-screen bg-[#F7F4EC] flex flex-col lg:flex-row">

      {/* ── Left Editorial / Library Panel ───────────────────────────────── */}
      <aside className="hidden lg:flex flex-col w-[46%] xl:w-[48%] bg-[#EEE8DA] text-[#40352B] p-12 xl:p-14 border-r border-[#E5DCCB] relative overflow-hidden">
        <div className="absolute top-0 inset-x-0 h-1 bg-[#87947A]" />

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
                VLS Student Enrollment
              </p>
            </div>
          </div>

          {/* Editorial Copy */}
          <div className="my-auto py-10 max-w-md">
            <p className="text-xs font-semibold uppercase tracking-[0.16em] text-[#87947A] mb-4">
              Student Registration
            </p>
            <h2 className="font-serif text-4xl xl:text-[2.65rem] font-semibold text-[#40352B] leading-[1.15] tracking-tight">
              Begin your laboratory coursework today.
            </h2>
            <p className="text-[#817568] text-[15px] leading-relaxed mt-5">
              Create your student account to access section assignments, run code in supported languages, and review instructor feedback.
            </p>

            <div className="mt-10 space-y-5">
              {HIGHLIGHTS.map(({ icon: Icon, label, sub }) => (
                <div key={label} className="flex items-start gap-3.5">
                  <div className="w-9 h-9 rounded-lg bg-[#FFFEFA] border border-[#E5DCCB] shadow-paper flex items-center justify-center shrink-0 mt-0.5">
                    <Icon className="h-4 w-4 text-[#87947A]" />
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
            <span className="font-mono text-[#87947A]">Student Portal</span>
          </div>
        </div>
      </aside>

      {/* ── Right Form Panel ─────────────────────────────────────────────── */}
      <main className="flex-1 flex items-center justify-center p-5 sm:p-10">
        <div className="w-full max-w-[440px] animate-slide-up">

          {/* Mobile / Tablet Logo */}
          <div className="flex items-center gap-3 mb-8 lg:hidden">
            <div className="w-9 h-9 bg-[#A87950] rounded-xl flex items-center justify-center shadow-paper">
              <FlaskConical className="h-4 w-4 text-[#FFFEFA]" />
            </div>
            <div>
              <p className="font-serif font-bold text-[#40352B] leading-none">
                Virtual Laboratory
              </p>
              <p className="text-[11px] text-[#A87950] font-medium tracking-wider uppercase mt-0.5">
                VLS Student Registration
              </p>
            </div>
          </div>

          <div className="bg-[#FFFEFA] rounded-2xl border border-[#E5DCCB] shadow-card p-6 sm:p-8">

            {/* Heading */}
            <div className="mb-5">
              <h1 className="font-serif text-2xl sm:text-[1.75rem] font-bold text-[#40352B] tracking-tight">
                Create student account
              </h1>
              <p className="text-[#817568] text-sm mt-1">
                Register below to access your student coding workspace.
              </p>
            </div>

            {/* Public signup notice */}
            <div className="mb-5 flex items-start gap-2.5 p-3.5 rounded-xl bg-[#F1EBDD] border border-[#E5DCCB]">
              <Info className="h-4 w-4 text-[#A87950] mt-0.5 shrink-0" />
              <p className="text-xs text-[#40352B] leading-relaxed">
                Public registration creates a <strong>Student</strong> account. Teacher and Admin accounts are provisioned by an authorized administrator.
              </p>
            </div>

            <form onSubmit={handleSubmit} className="space-y-4" noValidate>

              {/* Error banner */}
              {error && (
                <div className="flex items-start gap-2.5 p-3.5 rounded-xl bg-rose-50 border border-rose-200 animate-slide-up" role="alert">
                  <div className="w-1.5 h-1.5 rounded-full bg-rose-500 mt-1.5 shrink-0" />
                  <p className="text-sm text-rose-700 leading-snug">{error}</p>
                </div>
              )}

              {/* Success flash */}
              {success && (
                <div className="flex items-center gap-2.5 p-3.5 rounded-xl bg-sage-50 border border-sage-200 animate-slide-up">
                  <CheckCircle2 className="h-4 w-4 text-sage-600 shrink-0" />
                  <p className="text-sm text-sage-700">Account created! Signing you in…</p>
                </div>
              )}

              {/* Full name */}
              <div className="space-y-1.5">
                <label htmlFor="signup-name" className="block text-xs font-semibold text-[#40352B] uppercase tracking-wide">
                  Full name
                </label>
                <div className="relative">
                  <User className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                  <input
                    id="signup-name"
                    type="text"
                    required
                    autoComplete="name"
                    value={form.name}
                    onChange={e => set('name', e.target.value)}
                    placeholder="John Doe"
                    className={`${INPUT_CLS} ${fieldErrors.name ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20' : ''}`}
                  />
                </div>
                {fieldErrors.name && <p className="text-xs text-rose-600">{fieldErrors.name}</p>}
              </div>

              {/* Email */}
              <div className="space-y-1.5">
                <label htmlFor="signup-email" className="block text-xs font-semibold text-[#40352B] uppercase tracking-wide">
                  Email address
                </label>
                <div className="relative">
                  <Mail className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                  <input
                    id="signup-email"
                    type="email"
                    required
                    autoComplete="email"
                    value={form.email}
                    onChange={e => set('email', e.target.value)}
                    placeholder="you@university.edu"
                    className={`${INPUT_CLS} ${fieldErrors.email ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20' : ''}`}
                  />
                </div>
                {fieldErrors.email && <p className="text-xs text-rose-600">{fieldErrors.email}</p>}
              </div>

              {/* Password */}
              <div className="space-y-1.5">
                <label htmlFor="signup-password" className="block text-xs font-semibold text-[#40352B] uppercase tracking-wide">
                  Password
                </label>
                <div className="relative">
                  <Lock className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                  <input
                    id="signup-password"
                    type={showPassword ? 'text' : 'password'}
                    required
                    autoComplete="new-password"
                    value={form.password}
                    onChange={e => set('password', e.target.value)}
                    placeholder="Min. 8 characters"
                    className={`${INPUT_CLS} pr-11 ${fieldErrors.password ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20' : ''}`}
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
                {fieldErrors.password && <p className="text-xs text-rose-600">{fieldErrors.password}</p>}

                {/* Strength meter */}
                {form.password && (
                  <div className="space-y-1 pt-0.5">
                    <div className="flex gap-1">
                      {[1, 2, 3, 4].map(i => (
                        <div
                          key={i}
                          className={`h-1 flex-1 rounded-full transition-colors duration-300 ${
                            i <= strength ? STRENGTH_COLOR[strength] : 'bg-[#E5DCCB]'
                          }`}
                        />
                      ))}
                    </div>
                    {strength > 0 && (
                      <p className={`text-[11px] font-medium ${STRENGTH_TEXT[strength]}`}>
                        {STRENGTH_LABEL[strength]} password
                      </p>
                    )}
                  </div>
                )}
              </div>

              {/* Confirm password */}
              <div className="space-y-1.5">
                <label htmlFor="signup-confirm" className="block text-xs font-semibold text-[#40352B] uppercase tracking-wide">
                  Confirm password
                </label>
                <div className="relative">
                  <Lock className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                  <input
                    id="signup-confirm"
                    type={showConfirm ? 'text' : 'password'}
                    required
                    autoComplete="new-password"
                    value={form.confirm}
                    onChange={e => set('confirm', e.target.value)}
                    placeholder="Re-enter password"
                    className={[
                      INPUT_CLS,
                      'pr-11',
                      fieldErrors.confirm || (form.confirm && form.confirm !== form.password)
                        ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20'
                        : form.confirm && form.confirm === form.password
                          ? 'border-sage-400 focus:border-sage-500 focus:ring-sage-500/20'
                          : '',
                    ].join(' ')}
                  />
                  <button
                    type="button"
                    onClick={() => setShowConfirm(v => !v)}
                    aria-label={showConfirm ? 'Hide confirm password' : 'Show confirm password'}
                    className="absolute right-3 top-1/2 -translate-y-1/2 p-1 rounded-lg text-[#817568] hover:text-[#40352B] transition-colors"
                  >
                    {showConfirm ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                  </button>
                  {form.confirm && form.confirm === form.password && (
                    <CheckCircle2 className="absolute right-9 top-1/2 -translate-y-1/2 h-3.5 w-3.5 text-sage-500 pointer-events-none" />
                  )}
                </div>
                {fieldErrors.confirm && <p className="text-xs text-rose-600">{fieldErrors.confirm}</p>}
              </div>

              {/* Submit */}
              <div className="pt-1">
                <button
                  type="submit"
                  disabled={loading || success}
                  className="w-full flex items-center justify-center gap-2 px-5 py-2.5 rounded-xl text-sm font-semibold bg-[#A87950] hover:bg-walnut-600 text-[#FFFEFA] shadow-paper transition-colors focus:outline-none focus:ring-2 focus:ring-[#A87950]/40 disabled:opacity-60 disabled:cursor-not-allowed"
                >
                  {loading ? (
                    <>
                      <svg className="animate-spin h-4 w-4 shrink-0" fill="none" viewBox="0 0 24 24">
                        <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                        <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z" />
                      </svg>
                      <span>Creating account…</span>
                    </>
                  ) : (
                    <>
                      <span>Create student account</span>
                      <ArrowRight className="h-4 w-4 shrink-0" />
                    </>
                  )}
                </button>
              </div>
            </form>

            {/* Sign in link */}
            <p className="mt-6 text-center text-sm text-[#817568]">
              Already have an account?{' '}
              <Link
                to="/login"
                className="text-[#A87950] hover:underline font-semibold inline-flex items-center gap-1"
              >
                <ArrowLeft className="h-3.5 w-3.5" />
                Sign in
              </Link>
            </p>
          </div>

          <p className="mt-6 text-center text-xs text-[#817568]">
            Virtual Laboratory &copy; {new Date().getFullYear()} · Academic Coding Platform
          </p>
        </div>
      </main>
    </div>
  )
}

const INPUT_CLS = [
  'w-full pl-10 pr-4 py-2.5 rounded-xl text-sm',
  'bg-[#FFFEFA] border border-[#E5DCCB]',
  'text-[#40352B] placeholder-[#817568]/70',
  'transition-colors focus:outline-none focus:border-[#A87950] focus:ring-2 focus:ring-[#A87950]/20',
].join(' ')
