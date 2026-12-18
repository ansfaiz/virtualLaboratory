import { Link, useLocation } from 'react-router-dom'
import { FlaskConical, Clock, ShieldCheck, ArrowLeft, UserPlus } from 'lucide-react'

export default function PendingApprovalPage() {
  const { state } = useLocation()
  const email = state?.email
  const accountType = state?.accountType
  const collegeName = state?.collegeName
  const departmentName = state?.departmentName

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
              Registration Submitted
            </p>
          </div>
        </div>

        <div className="bg-[#FFFEFA] rounded-2xl border border-[#E5DCCB] shadow-card p-6 sm:p-8 space-y-6">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-amber-50 border border-amber-200 text-amber-800 text-xs font-semibold">
            <Clock className="h-3.5 w-3.5" />
            Pending Dean Approval
          </div>

          <div>
            <h1 className="font-serif text-2xl font-bold text-[#40352B] tracking-tight">
              Your account is awaiting review
            </h1>
            <p className="text-sm text-[#817568] mt-2 leading-relaxed">
              {email ? (
                <>
                  Registration for <strong className="text-[#40352B]">{email}</strong>
                  {accountType ? ` (${accountType})` : ''} has been submitted
                  {collegeName ? ` to ${collegeName}` : ''}
                  {departmentName ? ` · ${departmentName}` : ''}.
                </>
              ) : (
                <>
                  Your account registration has been submitted to your institution&apos;s College Dean for verification.
                </>
              )}
            </p>
          </div>

          <div className="rounded-xl bg-[#F7F4EC] border border-[#E5DCCB] p-4 space-y-2.5 text-xs text-[#6F6255]">
            <div className="flex items-start gap-2.5">
              <ShieldCheck className="h-4 w-4 text-[#87947A] shrink-0 mt-0.5" />
              <p>
                Your College Dean will review your details. Students are assigned to an academic batch upon approval.
              </p>
            </div>
            <div className="flex items-start gap-2.5">
              <Clock className="h-4 w-4 text-[#A87950] shrink-0 mt-0.5" />
              <p>
                You cannot sign in until your status becomes <strong>ACTIVE</strong>. Signing in before approval will show your live review status.
              </p>
            </div>
          </div>

          <div className="flex flex-col sm:flex-row gap-3 pt-1">
            <Link
              to="/login"
              className="flex-1 inline-flex items-center justify-center gap-2 px-5 py-2.5 rounded-xl text-sm font-semibold bg-[#A87950] hover:bg-walnut-600 text-[#FFFEFA] shadow-paper transition-colors"
            >
              <ArrowLeft className="h-4 w-4" />
              Back to Sign In
            </Link>
            <Link
              to="/register"
              className="inline-flex items-center justify-center gap-2 px-5 py-2.5 rounded-xl text-sm font-semibold bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] hover:bg-[#F1EBDD] transition-colors"
            >
              <UserPlus className="h-4 w-4" />
              Register Another
            </Link>
          </div>
        </div>
      </div>
    </div>
  )
}
