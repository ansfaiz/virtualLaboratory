import { useState } from 'react'
import { Link } from 'react-router-dom'
import {
  FlaskConical, Building2, UserCheck, ArrowLeft, ArrowRight,
  CheckCircle2, Eye, EyeOff, Mail, Lock, User, Globe, MapPin, Phone, BadgeCheck
} from 'lucide-react'
import { collegeService } from '../../services'
import { formatDateTime } from '../../utils'

const INITIAL_FORM = {
  collegeName: '',
  collegeCode: '',
  officialEmail: '',
  websiteUrl: '',
  address: '',
  applicantName: '',
  applicantEmail: '',
  applicantPassword: '',
  confirmPassword: '',
  applicantDesignation: '',
  applicantPhone: '',
}

export default function CollegeRegisterPage() {
  const [form, setForm] = useState(INITIAL_FORM)
  const [fieldErrors, setFieldErrors] = useState({})
  const [showPassword, setShowPassword] = useState(false)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [submitted, setSubmitted] = useState(null)

  const set = (key, value) => {
    setForm(prev => ({ ...prev, [key]: value }))
    if (fieldErrors[key]) {
      setFieldErrors(prev => ({ ...prev, [key]: '' }))
    }
  }

  const validate = () => {
    const errs = {}
    if (!form.collegeName.trim()) errs.collegeName = 'College name is required'
    if (!form.collegeCode.trim()) errs.collegeCode = 'College code is required'
    if (!form.officialEmail.trim()) errs.officialEmail = 'Official college email is required'
    else if (!/^\S+@\S+\.\S+$/.test(form.officialEmail.trim())) errs.officialEmail = 'Enter a valid official email'

    if (!form.applicantName.trim()) errs.applicantName = 'Dean / applicant name is required'
    if (!form.applicantEmail.trim()) errs.applicantEmail = 'Applicant email is required'
    else if (!/^\S+@\S+\.\S+$/.test(form.applicantEmail.trim())) errs.applicantEmail = 'Enter a valid applicant email'

    if (!form.applicantPassword) errs.applicantPassword = 'Password is required'
    else if (form.applicantPassword.length < 8) errs.applicantPassword = 'Password must be at least 8 characters'
    if (form.applicantPassword !== form.confirmPassword) errs.confirmPassword = 'Passwords do not match'

    setFieldErrors(errs)
    return Object.keys(errs).length === 0
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (loading) return
    setError('')
    if (!validate()) return

    setLoading(true)
    try {
      const payload = {
        collegeName: form.collegeName.trim(),
        collegeCode: form.collegeCode.trim().toUpperCase(),
        officialEmail: form.officialEmail.trim(),
        websiteUrl: form.websiteUrl.trim() || null,
        address: form.address.trim() || null,
        applicantName: form.applicantName.trim(),
        applicantEmail: form.applicantEmail.trim(),
        applicantPassword: form.applicantPassword,
        applicantDesignation: form.applicantDesignation.trim() || null,
        applicantPhone: form.applicantPhone.trim() || null,
      }
      const res = await collegeService.register(payload)
      setSubmitted(res.data)
    } catch (err) {
      const data = err?.response?.data
      if (err?.response?.status === 400 && data && typeof data === 'object' && !data.message) {
        setFieldErrors(data)
        setError('Please correct the highlighted fields.')
      } else {
        setError(data?.message || data?.error || 'Could not submit college registration.')
      }
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="min-h-screen bg-[#F7F4EC] flex flex-col lg:flex-row">
      {/* Left Library Editorial Column */}
      <aside className="hidden lg:flex flex-col w-[38%] bg-[#EEE8DA] text-[#40352B] p-12 border-r border-[#E5DCCB] relative overflow-hidden">
        <div className="absolute top-0 inset-x-0 h-1 bg-[#A87950]" />
        <div className="flex flex-col h-full justify-between">
          <div className="flex items-center gap-3.5">
            <div className="w-10 h-10 bg-[#A87950] rounded-xl flex items-center justify-center shadow-paper">
              <FlaskConical className="h-5 w-5 text-[#FFFEFA]" strokeWidth={2} />
            </div>
            <div>
              <p className="font-serif text-lg font-bold text-[#40352B] leading-none">Virtual Laboratory</p>
              <p className="text-[11px] font-medium text-[#A87950] mt-1 tracking-[0.14em] uppercase">
                Institution Onboarding
              </p>
            </div>
          </div>

          <div className="my-auto py-8 max-w-sm space-y-6">
            <div>
              <p className="text-xs font-semibold uppercase tracking-[0.16em] text-[#87947A] mb-3">
                College Registration
              </p>
              <h2 className="font-serif text-3xl font-semibold text-[#40352B] leading-tight">
                Establish an isolated academic workspace for your college.
              </h2>
              <p className="text-sm text-[#817568] mt-3 leading-relaxed">
                Submit your institution details and designated Dean account. Once reviewed by a Global Admin, your
                college tenant and Dean access are activated atomically.
              </p>
            </div>

            <div className="space-y-4">
              <div className="flex items-start gap-3">
                <div className="w-8 h-8 rounded-lg bg-[#FFFEFA] border border-[#E5DCCB] flex items-center justify-center shrink-0">
                  <Building2 className="h-4 w-4 text-[#A87950]" />
                </div>
                <div>
                  <p className="text-sm font-semibold text-[#40352B]">Dedicated Tenant Boundary</p>
                  <p className="text-xs text-[#817568]">All batches, sections, assignments, and submissions remain strictly isolated.</p>
                </div>
              </div>
              <div className="flex items-start gap-3">
                <div className="w-8 h-8 rounded-lg bg-[#FFFEFA] border border-[#E5DCCB] flex items-center justify-center shrink-0">
                  <UserCheck className="h-4 w-4 text-[#87947A]" />
                </div>
                <div>
                  <p className="text-sm font-semibold text-[#40352B]">Verified Dean Governance</p>
                  <p className="text-xs text-[#817568]">The applicant becomes the initial College Dean upon approval.</p>
                </div>
              </div>
            </div>
          </div>

          <div className="pt-6 border-t border-[#E5DCCB] flex items-center justify-between text-xs text-[#817568]">
            <span>Pending Global Admin Review</span>
            <Link to="/login" className="text-[#A87950] font-semibold hover:underline">Sign In</Link>
          </div>
        </div>
      </aside>

      {/* Right Form / Confirmation Column */}
      <main className="flex-1 flex items-center justify-center p-5 sm:p-10">
        <div className="w-full max-w-2xl animate-slide-up">
          <div className="bg-[#FFFEFA] rounded-2xl border border-[#E5DCCB] shadow-card p-6 sm:p-8">
            {submitted ? (
              <div className="text-center py-4 space-y-5">
                <div className="w-14 h-14 rounded-2xl bg-sage-50 border border-sage-200 flex items-center justify-center mx-auto">
                  <CheckCircle2 className="h-7 w-7 text-sage-600" />
                </div>
                <div>
                  <span className="inline-flex items-center px-3 py-1 rounded-full text-xs font-semibold bg-amber-100 text-amber-800 border border-amber-200">
                    Pending Global Admin Approval
                  </span>
                  <h1 className="font-serif text-2xl font-bold text-[#40352B] mt-3">
                    College Registration Submitted
                  </h1>
                  <p className="text-sm text-[#817568] mt-1.5 max-w-md mx-auto">
                    Your request for <strong className="text-[#40352B]">{submitted.collegeName}</strong> ({submitted.collegeCode})
                    has been recorded. You can sign in once a Global Admin approves the request.
                  </p>
                </div>

                <div className="rounded-xl bg-[#F7F4EC] border border-[#E5DCCB] p-4 text-left max-w-md mx-auto space-y-2 text-sm">
                  <div className="flex justify-between">
                    <span className="text-[#817568]">Request ID</span>
                    <span className="font-mono font-semibold text-[#40352B]">#{submitted.requestId}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-[#817568]">Status</span>
                    <span className="font-semibold text-amber-700">{submitted.status}</span>
                  </div>
                  {submitted.expiresAt && (
                    <div className="flex justify-between">
                      <span className="text-[#817568]">Valid Until</span>
                      <span className="text-[#40352B]">{formatDateTime(submitted.expiresAt)}</span>
                    </div>
                  )}
                </div>

                <div className="pt-2">
                  <Link
                    to="/login"
                    className="inline-flex items-center justify-center gap-2 px-6 py-2.5 rounded-xl bg-[#A87950] hover:bg-walnut-600 text-[#FFFEFA] text-sm font-semibold transition-colors shadow-paper"
                  >
                    <ArrowLeft className="h-4 w-4" />
                    Return to Sign In
                  </Link>
                </div>
              </div>
            ) : (
              <>
                <div className="mb-6 flex items-start justify-between gap-4">
                  <div>
                    <h1 className="font-serif text-2xl font-bold text-[#40352B] tracking-tight">
                      Register Your College
                    </h1>
                    <p className="text-sm text-[#817568] mt-1">
                      Complete institution and Dean applicant details for Global Admin verification.
                    </p>
                  </div>
                  <Link to="/login" className="text-xs font-semibold text-[#A87950] hover:underline shrink-0 mt-1">
                    Back to Login
                  </Link>
                </div>

                {error && (
                  <div className="mb-5 p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-sm text-rose-700" role="alert">
                    {error}
                  </div>
                )}

                <form onSubmit={handleSubmit} className="space-y-6" noValidate>
                  {/* Institution Section */}
                  <div className="space-y-4">
                    <p className="text-xs font-semibold uppercase tracking-[0.12em] text-[#A87950] border-b border-[#E5DCCB] pb-2">
                      1. Institution Details
                    </p>
                    <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
                      <div className="sm:col-span-2 space-y-1">
                        <label htmlFor="collegeName" className="block text-xs font-semibold text-[#40352B]">
                          College Name *
                        </label>
                        <div className="relative">
                          <Building2 className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                          <input
                            id="collegeName"
                            value={form.collegeName}
                            onChange={e => set('collegeName', e.target.value)}
                            placeholder="National Institute of Technology"
                            className="w-full pl-9 pr-3 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] focus:outline-none focus:border-[#A87950]"
                          />
                        </div>
                        {fieldErrors.collegeName && <p className="text-xs text-rose-600">{fieldErrors.collegeName}</p>}
                      </div>

                      <div className="space-y-1">
                        <label htmlFor="collegeCode" className="block text-xs font-semibold text-[#40352B]">
                          College Code *
                        </label>
                        <input
                          id="collegeCode"
                          value={form.collegeCode}
                          onChange={e => set('collegeCode', e.target.value)}
                          placeholder="NIT-01"
                          className="w-full px-3 py-2.5 rounded-xl text-sm font-mono uppercase bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] focus:outline-none focus:border-[#A87950]"
                        />
                        {fieldErrors.collegeCode && <p className="text-xs text-rose-600">{fieldErrors.collegeCode}</p>}
                      </div>
                    </div>

                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                      <div className="space-y-1">
                        <label htmlFor="officialEmail" className="block text-xs font-semibold text-[#40352B]">
                          Official College Email *
                        </label>
                        <div className="relative">
                          <Mail className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                          <input
                            id="officialEmail"
                            type="email"
                            value={form.officialEmail}
                            onChange={e => set('officialEmail', e.target.value)}
                            placeholder="office@college.edu"
                            className="w-full pl-9 pr-3 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] focus:outline-none focus:border-[#A87950]"
                          />
                        </div>
                        {fieldErrors.officialEmail && <p className="text-xs text-rose-600">{fieldErrors.officialEmail}</p>}
                      </div>

                      <div className="space-y-1">
                        <label htmlFor="websiteUrl" className="block text-xs font-semibold text-[#40352B]">
                          Website URL (optional)
                        </label>
                        <div className="relative">
                          <Globe className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                          <input
                            id="websiteUrl"
                            value={form.websiteUrl}
                            onChange={e => set('websiteUrl', e.target.value)}
                            placeholder="https://college.edu"
                            className="w-full pl-9 pr-3 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] focus:outline-none focus:border-[#A87950]"
                          />
                        </div>
                      </div>
                    </div>

                    <div className="space-y-1">
                      <label htmlFor="address" className="block text-xs font-semibold text-[#40352B]">
                        Campus Address (optional)
                      </label>
                      <div className="relative">
                        <MapPin className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                        <input
                          id="address"
                          value={form.address}
                          onChange={e => set('address', e.target.value)}
                          placeholder="123 Academic Way, City"
                          className="w-full pl-9 pr-3 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] focus:outline-none focus:border-[#A87950]"
                        />
                      </div>
                    </div>
                  </div>

                  {/* Dean Applicant Section */}
                  <div className="space-y-4">
                    <p className="text-xs font-semibold uppercase tracking-[0.12em] text-[#87947A] border-b border-[#E5DCCB] pb-2">
                      2. Dean / Applicant Credentials
                    </p>
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                      <div className="space-y-1">
                        <label htmlFor="applicantName" className="block text-xs font-semibold text-[#40352B]">
                          Applicant Full Name *
                        </label>
                        <div className="relative">
                          <User className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                          <input
                            id="applicantName"
                            value={form.applicantName}
                            onChange={e => set('applicantName', e.target.value)}
                            placeholder="Dr. Ananya Rao"
                            className="w-full pl-9 pr-3 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] focus:outline-none focus:border-[#A87950]"
                          />
                        </div>
                        {fieldErrors.applicantName && <p className="text-xs text-rose-600">{fieldErrors.applicantName}</p>}
                      </div>

                      <div className="space-y-1">
                        <label htmlFor="applicantEmail" className="block text-xs font-semibold text-[#40352B]">
                          Applicant Login Email *
                        </label>
                        <div className="relative">
                          <Mail className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                          <input
                            id="applicantEmail"
                            type="email"
                            value={form.applicantEmail}
                            onChange={e => set('applicantEmail', e.target.value)}
                            placeholder="dean@college.edu"
                            className="w-full pl-9 pr-3 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] focus:outline-none focus:border-[#A87950]"
                          />
                        </div>
                        {fieldErrors.applicantEmail && <p className="text-xs text-rose-600">{fieldErrors.applicantEmail}</p>}
                      </div>
                    </div>

                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                      <div className="space-y-1">
                        <label htmlFor="applicantPassword" className="block text-xs font-semibold text-[#40352B]">
                          Password *
                        </label>
                        <div className="relative">
                          <Lock className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                          <input
                            id="applicantPassword"
                            type={showPassword ? 'text' : 'password'}
                            value={form.applicantPassword}
                            onChange={e => set('applicantPassword', e.target.value)}
                            placeholder="Min. 8 characters"
                            className="w-full pl-9 pr-10 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] focus:outline-none focus:border-[#A87950]"
                          />
                          <button
                            type="button"
                            aria-label={showPassword ? 'Hide password' : 'Show password'}
                            onClick={() => setShowPassword(v => !v)}
                            className="absolute right-3 top-1/2 -translate-y-1/2 text-[#817568] hover:text-[#40352B]"
                          >
                            {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                          </button>
                        </div>
                        {fieldErrors.applicantPassword && <p className="text-xs text-rose-600">{fieldErrors.applicantPassword}</p>}
                      </div>

                      <div className="space-y-1">
                        <label htmlFor="confirmPassword" className="block text-xs font-semibold text-[#40352B]">
                          Confirm Password *
                        </label>
                        <div className="relative">
                          <Lock className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                          <input
                            id="confirmPassword"
                            type={showPassword ? 'text' : 'password'}
                            value={form.confirmPassword}
                            onChange={e => set('confirmPassword', e.target.value)}
                            placeholder="Re-enter password"
                            className="w-full pl-9 pr-3 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] focus:outline-none focus:border-[#A87950]"
                          />
                        </div>
                        {fieldErrors.confirmPassword && <p className="text-xs text-rose-600">{fieldErrors.confirmPassword}</p>}
                      </div>
                    </div>

                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                      <div className="space-y-1">
                        <label htmlFor="applicantDesignation" className="block text-xs font-semibold text-[#40352B]">
                          Designation (optional)
                        </label>
                        <div className="relative">
                          <BadgeCheck className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                          <input
                            id="applicantDesignation"
                            value={form.applicantDesignation}
                            onChange={e => set('applicantDesignation', e.target.value)}
                            placeholder="Dean of Computing"
                            className="w-full pl-9 pr-3 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] focus:outline-none focus:border-[#A87950]"
                          />
                        </div>
                      </div>

                      <div className="space-y-1">
                        <label htmlFor="applicantPhone" className="block text-xs font-semibold text-[#40352B]">
                          Contact Phone (optional)
                        </label>
                        <div className="relative">
                          <Phone className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                          <input
                            id="applicantPhone"
                            value={form.applicantPhone}
                            onChange={e => set('applicantPhone', e.target.value)}
                            placeholder="+1 555 0100"
                            className="w-full pl-9 pr-3 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] focus:outline-none focus:border-[#A87950]"
                          />
                        </div>
                      </div>
                    </div>
                  </div>

                  <button
                    type="submit"
                    disabled={loading}
                    className="w-full flex items-center justify-center gap-2 px-5 py-3 rounded-xl text-sm font-semibold bg-[#A87950] hover:bg-walnut-600 text-[#FFFEFA] shadow-paper transition-colors disabled:opacity-60"
                  >
                    <span>{loading ? 'Submitting Request…' : 'Submit College Registration'}</span>
                    <ArrowRight className="h-4 w-4" />
                  </button>
                </form>
              </>
            )}
          </div>
        </div>
      </main>
    </div>
  )
}
