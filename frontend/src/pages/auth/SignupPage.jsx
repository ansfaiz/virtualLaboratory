import { useState, useEffect } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import {
  FlaskConical, ArrowLeft, ArrowRight, Building2, GraduationCap,
  Briefcase, Mail, Lock, User, Hash, Eye, EyeOff, BookOpen, AlertCircle
} from 'lucide-react'
import { AutocompleteSelect } from '../../components/forms'
import { useDebounce } from '../../hooks'
import { collegeService, userService } from '../../services'

export default function SignupPage() {
  const navigate = useNavigate()

  const [accountType, setAccountType] = useState('STUDENT')
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)

  const [rollNumber, setRollNumber] = useState('')
  const [employeeId, setEmployeeId] = useState('')
  const [designation, setDesignation] = useState('')

  // Searchable ACTIVE College Autocomplete
  const [collegeQuery, setCollegeQuery] = useState('')
  const [selectedCollege, setSelectedCollege] = useState(null)
  const [collegeOptions, setCollegeOptions] = useState([])
  const [collegesLoading, setCollegesLoading] = useState(false)
  const debouncedCollegeQuery = useDebounce(collegeQuery, 300)

  // College-dependent Active Department Suggestions
  const [departmentQuery, setDepartmentQuery] = useState('')
  const [selectedDepartment, setSelectedDepartment] = useState(null)
  const [departmentOptions, setDepartmentOptions] = useState([])
  const [departmentsLoading, setDepartmentsLoading] = useState(false)
  const debouncedDepartmentQuery = useDebounce(departmentQuery, 250)

  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [fieldErrors, setFieldErrors] = useState({})

  useEffect(() => {
    let active = true
    setCollegesLoading(true)
    collegeService.getApproved({ q: debouncedCollegeQuery || undefined, page: 0, size: 15 })
      .then((res) => {
        if (!active) return
        const content = res?.data?.content ?? []
        setCollegeOptions(content.map(c => ({
          id: c.id,
          label: c.name,
          sublabel: c.code,
          raw: c,
        })))
      })
      .catch(() => {
        if (active) setCollegeOptions([])
      })
      .finally(() => {
        if (active) setCollegesLoading(false)
      })
    return () => { active = false }
  }, [debouncedCollegeQuery])

  useEffect(() => {
    if (!selectedCollege?.id) {
      setDepartmentOptions([])
      return
    }
    let active = true
    setDepartmentsLoading(true)
    collegeService.getPublicDepartments(selectedCollege.id, {
      q: debouncedDepartmentQuery || undefined,
    })
      .then((res) => {
        if (!active) return
        const list = Array.isArray(res?.data) ? res.data : []
        setDepartmentOptions(list.map(d => ({
          id: d.id,
          label: d.name,
          sublabel: d.code,
          raw: d,
        })))
      })
      .catch(() => {
        if (active) setDepartmentOptions([])
      })
      .finally(() => {
        if (active) setDepartmentsLoading(false)
      })
    return () => { active = false }
  }, [selectedCollege?.id, debouncedDepartmentQuery])

  const handleSelectCollege = (opt) => {
    setSelectedCollege(opt)
    setCollegeQuery(opt.label)
    // Reset dependent department selection whenever college changes
    setSelectedDepartment(null)
    setDepartmentQuery('')
    setFieldErrors(fe => ({ ...fe, collegeId: '', departmentId: '' }))
  }

  const handleClearCollege = () => {
    setSelectedCollege(null)
    setCollegeQuery('')
    setSelectedDepartment(null)
    setDepartmentQuery('')
    setDepartmentOptions([])
  }

  const handleSelectDepartment = (opt) => {
    setSelectedDepartment(opt)
    setDepartmentQuery(opt.label)
    setFieldErrors(fe => ({ ...fe, departmentId: '' }))
  }

  const handleClearDepartment = () => {
    setSelectedDepartment(null)
    setDepartmentQuery('')
  }

  const validate = () => {
    const errs = {}
    if (!name.trim()) errs.name = 'Full name is required'
    const trimmedEmail = email.trim()
    if (!trimmedEmail) errs.email = 'Email address is required'
    else if (!/^\S+@\S+\.\S+$/.test(trimmedEmail)) errs.email = 'Enter a valid email address'
    if (!password) errs.password = 'Password is required'
    else if (password.length < 8) errs.password = 'Password must be at least 8 characters'
    if (password !== confirmPassword) errs.confirmPassword = 'Passwords do not match'
    if (!selectedCollege?.id) errs.collegeId = 'Select an approved college from the list'
    if (!selectedDepartment?.id) errs.departmentId = 'Select an active department in your college'

    if (accountType === 'STUDENT') {
      if (!rollNumber.trim()) errs.rollNumber = 'Roll number is required'
    } else {
      if (!employeeId.trim()) errs.employeeId = 'Employee ID is required'
    }

    setFieldErrors(errs)
    return Object.keys(errs).length === 0
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError('')
    if (!validate()) return

    setSubmitting(true)
    try {
      const payload = {
        name: name.trim(),
        email: email.trim(),
        password,
        collegeId: selectedCollege.id,
        departmentId: selectedDepartment.id,
        accountType,
        ...(accountType === 'STUDENT'
          ? { rollNumber: rollNumber.trim() }
          : {
              employeeId: employeeId.trim(),
              designation: designation.trim() || undefined,
            }),
      }
      await userService.register(payload)
      navigate('/pending-approval', {
        replace: true,
        state: {
          email: email.trim(),
          accountType,
          collegeName: selectedCollege.label,
          departmentName: selectedDepartment.label,
        },
      })
    } catch (err) {
      const data = err?.response?.data
      if (data && typeof data === 'object' && !data.message && !data.error) {
        setFieldErrors(fe => ({ ...fe, ...data }))
        setError('Please correct the highlighted fields.')
      } else {
        setError(data?.message || 'Registration failed. Please check your details and try again.')
      }
    } finally {
      setSubmitting(false)
    }
  }

  const noDepartmentsInCollege = Boolean(
    selectedCollege?.id && !departmentsLoading && !debouncedDepartmentQuery && departmentOptions.length === 0
  )

  return (
    <div className="min-h-screen bg-[#F7F4EC] flex items-center justify-center p-5 sm:p-10">
      <div className="w-full max-w-[580px] animate-slide-up">
        <div className="flex items-center justify-center gap-3 mb-7">
          <div className="w-10 h-10 bg-[#A87950] rounded-xl flex items-center justify-center shadow-paper">
            <FlaskConical className="h-5 w-5 text-[#FFFEFA]" strokeWidth={2} />
          </div>
          <div>
            <p className="font-serif text-lg font-bold text-[#40352B] leading-none">
              Virtual Laboratory
            </p>
            <p className="text-[11px] font-medium text-[#A87950] mt-1 tracking-[0.14em] uppercase">
              Student &amp; Teacher Registration
            </p>
          </div>
        </div>

        <div className="bg-[#FFFEFA] rounded-2xl border border-[#E5DCCB] shadow-card p-6 sm:p-8 space-y-6">
          <div>
            <h1 className="font-serif text-2xl font-bold text-[#40352B] tracking-tight">
              Create your academic account
            </h1>
            <p className="text-sm text-[#817568] mt-1">
              Select your institution and department. Your College Dean will review and activate your account.
            </p>
          </div>

          {/* Account Type Switcher */}
          <div className="grid grid-cols-2 gap-2.5 p-1 bg-[#F7F4EC] border border-[#E5DCCB] rounded-xl">
            <button
              type="button"
              onClick={() => {
                setAccountType('STUDENT')
                setFieldErrors(fe => ({ ...fe, employeeId: '', rollNumber: '' }))
              }}
              className={`flex items-center justify-center gap-2 py-2.5 px-3 rounded-lg text-sm font-semibold transition-all ${
                accountType === 'STUDENT'
                  ? 'bg-[#FFFEFA] text-[#40352B] shadow-paper border border-[#E5DCCB]'
                  : 'text-[#817568] hover:text-[#40352B]'
              }`}
            >
              <GraduationCap className="h-4 w-4 text-[#A87950]" />
              Student
            </button>
            <button
              type="button"
              onClick={() => {
                setAccountType('TEACHER')
                setFieldErrors(fe => ({ ...fe, employeeId: '', rollNumber: '' }))
              }}
              className={`flex items-center justify-center gap-2 py-2.5 px-3 rounded-lg text-sm font-semibold transition-all ${
                accountType === 'TEACHER'
                  ? 'bg-[#FFFEFA] text-[#40352B] shadow-paper border border-[#E5DCCB]'
                  : 'text-[#817568] hover:text-[#40352B]'
              }`}
            >
              <Briefcase className="h-4 w-4 text-[#A87950]" />
              Teacher
            </button>
          </div>

          {error && (
            <div className="flex items-start gap-2.5 p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-sm" role="alert">
              <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
              <span>{error}</span>
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-4" noValidate>
            {/* College Autocomplete */}
            <AutocompleteSelect
              label="Approved College"
              icon={Building2}
              placeholder="Search college by name or code..."
              options={collegeOptions}
              value={selectedCollege?.id ?? null}
              selectedLabel={selectedCollege ? `${selectedCollege.label} (${selectedCollege.sublabel})` : ''}
              query={collegeQuery}
              onQueryChange={setCollegeQuery}
              onSelect={handleSelectCollege}
              onClear={handleClearCollege}
              loading={collegesLoading}
              error={fieldErrors.collegeId}
              emptyMessage="No active colleges match your search"
            />

            {/* Dependent Department Suggestions */}
            <AutocompleteSelect
              label="Department"
              icon={BookOpen}
              placeholder={selectedCollege ? 'Search department in selected college...' : 'Select a college first'}
              options={departmentOptions}
              value={selectedDepartment?.id ?? null}
              selectedLabel={selectedDepartment ? `${selectedDepartment.label} (${selectedDepartment.sublabel})` : ''}
              query={departmentQuery}
              onQueryChange={setDepartmentQuery}
              onSelect={handleSelectDepartment}
              onClear={handleClearDepartment}
              loading={departmentsLoading}
              disabled={!selectedCollege?.id}
              error={fieldErrors.departmentId}
              emptyMessage={
                noDepartmentsInCollege
                  ? 'No active departments configured for this college yet'
                  : 'No active departments match your search'
              }
              hint={
                noDepartmentsInCollege
                  ? 'Your College Dean must create departments before registration can proceed.'
                  : undefined
              }
            />

            {/* Name & Email */}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div className="space-y-1.5">
                <label htmlFor="reg-name" className="block text-xs font-semibold text-[#40352B] uppercase tracking-wide">
                  Full Name
                </label>
                <div className="relative">
                  <User className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                  <input
                    id="reg-name"
                    type="text"
                    value={name}
                    onChange={(e) => {
                      setName(e.target.value)
                      if (fieldErrors.name) setFieldErrors(fe => ({ ...fe, name: '' }))
                    }}
                    placeholder="Alex Morgan"
                    className={`w-full pl-10 pr-3.5 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border text-[#40352B] placeholder-[#817568]/70 focus:outline-none focus:ring-2 ${
                      fieldErrors.name
                        ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20'
                        : 'border-[#E5DCCB] focus:border-[#A87950] focus:ring-[#A87950]/20'
                    }`}
                  />
                </div>
                {fieldErrors.name && <p className="text-xs text-rose-600">{fieldErrors.name}</p>}
              </div>

              <div className="space-y-1.5">
                <label htmlFor="reg-email" className="block text-xs font-semibold text-[#40352B] uppercase tracking-wide">
                  Email Address
                </label>
                <div className="relative">
                  <Mail className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                  <input
                    id="reg-email"
                    type="email"
                    value={email}
                    onChange={(e) => {
                      setEmail(e.target.value)
                      if (fieldErrors.email) setFieldErrors(fe => ({ ...fe, email: '' }))
                    }}
                    placeholder="you@college.edu"
                    className={`w-full pl-10 pr-3.5 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border text-[#40352B] placeholder-[#817568]/70 focus:outline-none focus:ring-2 ${
                      fieldErrors.email
                        ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20'
                        : 'border-[#E5DCCB] focus:border-[#A87950] focus:ring-[#A87950]/20'
                    }`}
                  />
                </div>
                {fieldErrors.email && <p className="text-xs text-rose-600">{fieldErrors.email}</p>}
              </div>
            </div>

            {/* Conditional Student / Teacher Identifier Fields (Zero Batch field per DEC-04) */}
            {accountType === 'STUDENT' ? (
              <div className="space-y-1.5">
                <label htmlFor="reg-roll" className="block text-xs font-semibold text-[#40352B] uppercase tracking-wide">
                  Roll Number
                </label>
                <div className="relative">
                  <Hash className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                  <input
                    id="reg-roll"
                    type="text"
                    value={rollNumber}
                    onChange={(e) => {
                      setRollNumber(e.target.value)
                      if (fieldErrors.rollNumber) setFieldErrors(fe => ({ ...fe, rollNumber: '' }))
                    }}
                    placeholder="e.g., 2026CSE042"
                    className={`w-full pl-10 pr-3.5 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border text-[#40352B] placeholder-[#817568]/70 focus:outline-none focus:ring-2 ${
                      fieldErrors.rollNumber
                        ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20'
                        : 'border-[#E5DCCB] focus:border-[#A87950] focus:ring-[#A87950]/20'
                    }`}
                  />
                </div>
                {fieldErrors.rollNumber && <p className="text-xs text-rose-600">{fieldErrors.rollNumber}</p>}
                <p className="text-xs text-[#817568]">
                  Your academic batch will be assigned by your College Dean upon approval.
                </p>
              </div>
            ) : (
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div className="space-y-1.5">
                  <label htmlFor="reg-emp" className="block text-xs font-semibold text-[#40352B] uppercase tracking-wide">
                    Employee ID
                  </label>
                  <div className="relative">
                    <Hash className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                    <input
                      id="reg-emp"
                      type="text"
                      value={employeeId}
                      onChange={(e) => {
                        setEmployeeId(e.target.value)
                        if (fieldErrors.employeeId) setFieldErrors(fe => ({ ...fe, employeeId: '' }))
                      }}
                      placeholder="e.g., FAC-108"
                      className={`w-full pl-10 pr-3.5 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border text-[#40352B] placeholder-[#817568]/70 focus:outline-none focus:ring-2 ${
                        fieldErrors.employeeId
                          ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20'
                          : 'border-[#E5DCCB] focus:border-[#A87950] focus:ring-[#A87950]/20'
                      }`}
                    />
                  </div>
                  {fieldErrors.employeeId && <p className="text-xs text-rose-600">{fieldErrors.employeeId}</p>}
                </div>

                <div className="space-y-1.5">
                  <label htmlFor="reg-desig" className="block text-xs font-semibold text-[#40352B] uppercase tracking-wide">
                    Designation <span className="text-[#817568] font-normal">(Optional)</span>
                  </label>
                  <input
                    id="reg-desig"
                    type="text"
                    value={designation}
                    onChange={(e) => setDesignation(e.target.value)}
                    placeholder="e.g., Assistant Professor"
                    className="w-full px-3.5 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] placeholder-[#817568]/70 focus:outline-none focus:ring-2 focus:border-[#A87950] focus:ring-[#A87950]/20"
                  />
                </div>
              </div>
            )}

            {/* Passwords */}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div className="space-y-1.5">
                <label htmlFor="reg-password" className="block text-xs font-semibold text-[#40352B] uppercase tracking-wide">
                  Password
                </label>
                <div className="relative">
                  <Lock className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                  <input
                    id="reg-password"
                    type={showPassword ? 'text' : 'password'}
                    value={password}
                    onChange={(e) => {
                      setPassword(e.target.value)
                      if (fieldErrors.password) setFieldErrors(fe => ({ ...fe, password: '' }))
                    }}
                    placeholder="Min 8 characters"
                    className={`w-full pl-10 pr-10 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border text-[#40352B] placeholder-[#817568]/70 focus:outline-none focus:ring-2 ${
                      fieldErrors.password
                        ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20'
                        : 'border-[#E5DCCB] focus:border-[#A87950] focus:ring-[#A87950]/20'
                    }`}
                  />
                  <button
                    type="button"
                    onClick={() => setShowPassword(v => !v)}
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                    className="absolute right-3 top-1/2 -translate-y-1/2 p-1 text-[#817568] hover:text-[#40352B]"
                  >
                    {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                  </button>
                </div>
                {fieldErrors.password && <p className="text-xs text-rose-600">{fieldErrors.password}</p>}
              </div>

              <div className="space-y-1.5">
                <label htmlFor="reg-confirm" className="block text-xs font-semibold text-[#40352B] uppercase tracking-wide">
                  Confirm Password
                </label>
                <div className="relative">
                  <Lock className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-[#817568]" />
                  <input
                    id="reg-confirm"
                    type={showPassword ? 'text' : 'password'}
                    value={confirmPassword}
                    onChange={(e) => {
                      setConfirmPassword(e.target.value)
                      if (fieldErrors.confirmPassword) setFieldErrors(fe => ({ ...fe, confirmPassword: '' }))
                    }}
                    placeholder="Re-enter password"
                    className={`w-full pl-10 pr-3.5 py-2.5 rounded-xl text-sm bg-[#FFFEFA] border text-[#40352B] placeholder-[#817568]/70 focus:outline-none focus:ring-2 ${
                      fieldErrors.confirmPassword
                        ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20'
                        : 'border-[#E5DCCB] focus:border-[#A87950] focus:ring-[#A87950]/20'
                    }`}
                  />
                </div>
                {fieldErrors.confirmPassword && <p className="text-xs text-rose-600">{fieldErrors.confirmPassword}</p>}
              </div>
            </div>

            <div className="pt-2 flex flex-col sm:flex-row gap-3">
              <button
                type="submit"
                disabled={submitting}
                className="flex-1 inline-flex items-center justify-center gap-2 px-5 py-2.5 rounded-xl text-sm font-semibold bg-[#A87950] hover:bg-walnut-600 text-[#FFFEFA] shadow-paper transition-colors disabled:opacity-60 disabled:cursor-not-allowed"
              >
                {submitting ? 'Submitting registration…' : `Register as ${accountType === 'STUDENT' ? 'Student' : 'Teacher'}`}
                {!submitting && <ArrowRight className="h-4 w-4" />}
              </button>
              <Link
                to="/login"
                className="inline-flex items-center justify-center gap-2 px-5 py-2.5 rounded-xl text-sm font-semibold bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] hover:bg-[#F1EBDD] transition-colors"
              >
                <ArrowLeft className="h-4 w-4" />
                Sign In
              </Link>
            </div>
          </form>

          <div className="pt-4 border-t border-[#E5DCCB] text-center text-xs text-[#817568]">
            Onboarding a new institution?{' '}
            <Link to="/register/college" className="text-[#A87950] font-semibold hover:underline">
              Submit college registration →
            </Link>
          </div>
        </div>
      </div>
    </div>
  )
}
