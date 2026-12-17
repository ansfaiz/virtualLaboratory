import { Link } from 'react-router-dom'
import { FlaskConical, ArrowLeft, Building2, Clock, ShieldCheck, ArrowRight } from 'lucide-react'

export default function SignupPage() {
  return (
    <div className="min-h-screen bg-[#F7F4EC] flex items-center justify-center p-5 sm:p-10">
      <div className="w-full max-w-[520px] animate-slide-up">
        <div className="flex items-center justify-center gap-3 mb-8">
          <div className="w-10 h-10 bg-[#A87950] rounded-xl flex items-center justify-center shadow-paper">
            <FlaskConical className="h-5 w-5 text-[#FFFEFA]" strokeWidth={2} />
          </div>
          <div>
            <p className="font-serif text-lg font-bold text-[#40352B] leading-none">
              Virtual Laboratory
            </p>
            <p className="text-[11px] font-medium text-[#A87950] mt-1 tracking-[0.14em] uppercase">
              VLS Onboarding
            </p>
          </div>
        </div>

        <div className="bg-[#FFFEFA] rounded-2xl border border-[#E5DCCB] shadow-card p-6 sm:p-8 space-y-6">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-amber-50 border border-amber-200 text-amber-800 text-xs font-semibold">
            <Clock className="h-3.5 w-3.5" />
            Stage 3 Onboarding Notice
          </div>

          <div>
            <h1 className="font-serif text-2xl font-bold text-[#40352B] tracking-tight">
              Student &amp; Teacher Self-Registration
            </h1>
            <p className="text-sm text-[#817568] mt-2 leading-relaxed">
              Virtual Laboratory is transitioning to strict college-scoped multi-tenancy. Public Student and Teacher
              registration with approved-college selection and Dean approval opens in <strong className="text-[#40352B]">Stage 3</strong>.
            </p>
          </div>

          <div className="rounded-xl bg-[#F7F4EC] border border-[#E5DCCB] p-4 space-y-3">
            <div className="flex items-start gap-3">
              <ShieldCheck className="h-4 w-4 text-[#87947A] mt-0.5 shrink-0" />
              <p className="text-xs text-[#6F6255] leading-relaxed">
                Every student and teacher account must belong to an approved college and undergo Dean verification before
                laboratory access is granted.
              </p>
            </div>
            <div className="flex items-start gap-3">
              <Building2 className="h-4 w-4 text-[#A87950] mt-0.5 shrink-0" />
              <p className="text-xs text-[#6F6255] leading-relaxed">
                Are you a college administrator or Dean onboarding a new institution? Submit a college registration request below.
              </p>
            </div>
          </div>

          <div className="flex flex-col sm:flex-row gap-3 pt-1">
            <Link
              to="/register/college"
              className="flex-1 inline-flex items-center justify-center gap-2 px-5 py-2.5 rounded-xl text-sm font-semibold bg-[#A87950] hover:bg-walnut-600 text-[#FFFEFA] shadow-paper transition-colors"
            >
              <Building2 className="h-4 w-4" />
              Register a College
              <ArrowRight className="h-4 w-4" />
            </Link>
            <Link
              to="/login"
              className="inline-flex items-center justify-center gap-2 px-5 py-2.5 rounded-xl text-sm font-semibold bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] hover:bg-[#F1EBDD] transition-colors"
            >
              <ArrowLeft className="h-4 w-4" />
              Back to Sign In
            </Link>
          </div>
        </div>
      </div>
    </div>
  )
}
