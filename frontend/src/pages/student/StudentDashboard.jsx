import { Link } from 'react-router-dom'
import { BookMarked, CheckCircle2, Clock, Trophy, TrendingUp, Flame } from 'lucide-react'
import { StatCard, Card, CardHeader, CardBody } from '../../components/ui/index.jsx'
import ErrorState from '../../components/ui/ErrorState'
import { statusColor, formatDate } from '../../utils'
import { useAuth } from '../../context/useAuth'
import Button from '../../components/ui/Button'
import { useFetch } from '../../hooks'
import { analyticsService, assignmentService, submissionService } from '../../services'
import { getLanguageName } from '../../utils/dataHelpers'
import Skeleton from '../../components/ui/Skeleton'

export default function StudentDashboard() {
  const { user } = useAuth()

  // GET /analytics/student
  // Response: { pending, submitted, graded, avgScore, streak, rank }
  const { data: stats, loading: statsLoading, error: statsError, errorStatus: statsErrorStatus, refetch: refetchStats } = useFetch(() =>
    analyticsService.studentStats().then(r => r.data)
  )

  // GET /assignments/student
  const { data: assignments = [], loading: assnLoading, error: assnError, errorStatus: assnErrorStatus, refetch: refetchAssn } = useFetch(() =>
    assignmentService.getForStudent().then(r => r.data)
  )

  // GET /submissions/my
  const { data: mySubmissions = [], loading: subsLoading, error: subsError, errorStatus: subsErrorStatus, refetch: refetchSubs } = useFetch(() =>
    submissionService.getMine().then(r => r.data)
  )

  const upcomingAssignments = assignments.filter(a => a.submissionStatus !== 'GRADED').slice(0, 3)
  const recentGrades = mySubmissions.filter(s => s.status === 'GRADED' && s.marks != null).slice(0, 3)

  // Find assignment title for a submission
  const titleFor = (assignmentId) => assignments.find(a => a.id === assignmentId)?.title ?? `Assignment #${assignmentId}`

  return (
    <div className="space-y-6 animate-slide-up">
      <div className="rounded-2xl bg-[#FFFEFA] border border-[#E5DCCB] p-5 sm:p-6 shadow-card flex items-center justify-between flex-wrap gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.12em] text-[#A87950]">
            Student Workspace
          </p>
          <h2 className="font-serif text-2xl font-bold text-[#40352B] mt-1">
            Welcome back, {user?.name?.split(' ')[0] ?? 'Student'}
          </h2>
          <p className="text-sm text-[#817568] mt-0.5">
            You have <span className="text-amber-600 font-semibold">{stats?.pending ?? 0} pending</span> assignment{stats?.pending !== 1 ? 's' : ''}
          </p>
        </div>
        <div className="flex items-center gap-2 px-4 py-2 bg-amber-50 rounded-xl border border-amber-200">
          <Flame className="h-5 w-5 text-amber-600" />
          <span className="text-sm font-semibold text-amber-700">
            {stats?.streak != null ? `${stats.streak} day streak` : '—'}
          </span>
        </div>
      </div>

      {statsError ? (
        <ErrorState status={statsErrorStatus} message={statsError} onRetry={refetchStats} />
      ) : (
        <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
          {statsLoading ? Array(4).fill(0).map((_, i) => <Skeleton key={i} className="h-24 rounded-xl" />) : <>
            <StatCard label="Pending"    value={stats?.pending   ?? 0}                      icon={Clock}        color="amber"  />
            <StatCard label="Submitted"  value={stats?.submitted ?? 0}                      icon={CheckCircle2} color="blue"   />
            <StatCard label="Graded"     value={stats?.graded    ?? 0}                      icon={Trophy}       color="green"  />
            <StatCard label="Avg. Score" value={stats?.avgScore != null ? `${Math.round(stats.avgScore)}%` : '—'} icon={TrendingUp} color="violet" />
          </>}
        </div>
      )}

      <div className="grid grid-cols-1 xl:grid-cols-3 gap-6">
        <div className="xl:col-span-2">
          <Card>
            <CardHeader>
              <div className="flex items-center justify-between">
                <h3 className="font-serif text-base font-semibold text-[#40352B]">My Assignments</h3>
                <Link to="/student/assignments" className="text-xs text-[#A87950] hover:underline font-semibold">
                  View all ({assignments.length}) →
                </Link>
              </div>
            </CardHeader>
            {assnError ? (
              <div className="p-4"><ErrorState status={assnErrorStatus} message={assnError} onRetry={refetchAssn} /></div>
            ) : assnLoading ? (
              <div className="p-4 space-y-3">{Array(3).fill(0).map((_, i) => <Skeleton key={i} className="h-14 rounded-lg" />)}</div>
            ) : upcomingAssignments.length === 0 ? (
              <div className="px-5 py-10 text-center text-sm text-[#817568]">All caught up! No pending assignments.</div>
            ) : (
              <div className="divide-y divide-[#E5DCCB]/70">
                {upcomingAssignments.map(a => (
                  <div key={a.id} className="flex items-center gap-4 px-5 py-4 hover:bg-[#F7F4EC] transition-colors">
                    <div className="w-10 h-10 bg-[#F1EBDD] border border-[#E5DCCB] rounded-xl flex items-center justify-center shrink-0">
                      <BookMarked className="h-5 w-5 text-[#A87950]" />
                    </div>
                    <div className="flex-1 min-w-0">
                      <p className="text-sm font-medium text-[#40352B] truncate">{a.title}</p>
                      <div className="flex items-center gap-2 mt-0.5 flex-wrap">
                        <span className="code-chip">{getLanguageName(a.languageId)}</span>
                        <span className="text-xs text-[#817568]">Due {formatDate(a.dueDate)}</span>
                      </div>
                    </div>
                    <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium shrink-0 ${statusColor[a.submissionStatus]}`}>
                      {a.submissionStatus}
                    </span>
                    {a.submissionStatus === 'PENDING' && (
                      <Link to={`/student/assignments/${a.id}/code`} className="shrink-0">
                        <Button size="xs">Start</Button>
                      </Link>
                    )}
                  </div>
                ))}
              </div>
            )}
          </Card>
        </div>

        <Card>
          <CardHeader>
            <h3 className="font-serif text-base font-semibold text-[#40352B]">Recent Grades</h3>
          </CardHeader>
          <CardBody className="space-y-3">
            {subsError ? (
              <ErrorState status={subsErrorStatus} message={subsError} onRetry={refetchSubs} />
            ) : subsLoading ? (
              Array(3).fill(0).map((_, i) => <Skeleton key={i} className="h-16 rounded-xl" />)
            ) : recentGrades.length === 0 ? (
              <p className="text-sm text-[#817568] text-center py-4">No grades yet</p>
            ) : recentGrades.map((s) => {
              const max = s.assignmentMaxScore ?? s.maxScore ?? 100
              const pct = s.marks / max
              return (
                <div key={s.id} className="p-3.5 rounded-xl bg-[#F7F4EC] border border-[#E5DCCB]">
                  <div className="flex items-center justify-between mb-2">
                    <p className="text-sm font-medium text-[#40352B] leading-snug truncate pr-2">
                      {titleFor(s.assignmentId)}
                    </p>
                    <span className={`font-mono text-sm font-bold shrink-0 ${
                      pct >= 0.9 ? 'text-sage-700' : pct >= 0.7 ? 'text-amber-600' : 'text-rose-600'
                    }`}>{s.marks}/{max}</span>
                  </div>
                  <div className="h-1.5 bg-[#E5DCCB] rounded-full overflow-hidden mb-2">
                    <div className={`h-full rounded-full ${pct >= 0.9 ? 'bg-[#87947A]' : pct >= 0.7 ? 'bg-amber-500' : 'bg-rose-500'}`}
                      style={{ width: `${pct * 100}%` }} />
                  </div>
                  {s.feedback && <p className="text-xs text-[#817568] italic truncate">&quot;{s.feedback}&quot;</p>}
                </div>
              )
            })}
          </CardBody>
        </Card>
      </div>
    </div>
  )
}
