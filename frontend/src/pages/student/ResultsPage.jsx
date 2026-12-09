import { Trophy, TrendingUp, Target, Star } from 'lucide-react'
import { BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer } from 'recharts'
import { StatCard, Card, CardHeader, CardBody } from '../../components/ui/index.jsx'
import ErrorState from '../../components/ui/ErrorState'
import { useFetch } from '../../hooks'
import { analyticsService, submissionService, assignmentService } from '../../services'
import Skeleton from '../../components/ui/Skeleton'

const CustomTooltip = ({ active, payload, label }) => {
  if (!active || !payload?.length) return null
  return (
    <div className="bg-[#FFFEFA] border border-[#E5DCCB] rounded-lg px-3 py-2 shadow-card">
      <p className="text-xs text-[#817568]">{label}</p>
      <p className="text-sm font-semibold text-[#40352B]">{payload[0].value}</p>
    </div>
  )
}

export default function ResultsPage() {
  const { data: stats, loading: statsLoading, error: statsError, errorStatus: statsErrorStatus, refetch: refetchStats } = useFetch(() =>
    analyticsService.studentStats().then(r => r.data)
  )

  const { data: mySubmissions = [], loading: subsLoading, error: subsError, errorStatus: subsErrorStatus, refetch: refetchSubs } = useFetch(() =>
    submissionService.getMine().then(r => r.data)
  )

  const { data: assignments = [] } = useFetch(() =>
    assignmentService.getForStudent().then(r => r.data)
  )
  const titleFor = (assignmentId) => {
    const a = assignments.find(x => x.id === assignmentId)
    return a?.title?.split(' ').slice(0, 3).join(' ') ?? `#${assignmentId}`
  }

  const gradedSubs = mySubmissions.filter(s => s.status === 'GRADED' && s.marks != null)
  const topScore   = gradedSubs.length ? Math.max(...gradedSubs.map(s => s.marks)) : 0

  const scoreHistory = gradedSubs.map(s => ({
    name:  titleFor(s.assignmentId),
    score: s.marks,
  }))

  return (
    <div className="space-y-6 animate-slide-up">
      {statsError ? (
        <ErrorState status={statsErrorStatus} message={statsError} onRetry={refetchStats} />
      ) : (
        <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
          {statsLoading ? Array(4).fill(0).map((_, i) => <Skeleton key={i} className="h-24 rounded-xl" />) : <>
            <StatCard label="Avg. Score"  value={stats?.avgScore != null ? `${Math.round(stats.avgScore)}%` : '—'} icon={TrendingUp} color="blue"   />
            <StatCard label="Completed"   value={`${stats?.graded ?? 0}/${(stats?.graded ?? 0) + (stats?.submitted ?? 0) + (stats?.pending ?? 0)}`}
                                                                                                   icon={Target}     color="green"  />
            <StatCard label="Class Rank"  value={stats?.rank ? `#${stats.rank}` : '—'}            icon={Trophy}     color="amber"  />
            <StatCard label="Top Score"   value={topScore > 0 ? topScore : '—'}                   icon={Star}       color="violet" />
          </>}
        </div>
      )}

      {subsError ? (
        <ErrorState status={subsErrorStatus} message={subsError} onRetry={refetchSubs} />
      ) : (
        <>
          <Card>
            <CardHeader><h3 className="font-serif text-base font-semibold text-[#40352B]">Score History</h3></CardHeader>
            <CardBody>
              {subsLoading ? <Skeleton className="h-48 rounded-xl" /> :
                scoreHistory.length === 0 ? (
                  <p className="text-sm text-[#817568] text-center py-8">No graded submissions yet</p>
                ) : (
                  <ResponsiveContainer width="100%" height={220}>
                    <BarChart data={scoreHistory} barCategoryGap="30%">
                      <CartesianGrid strokeDasharray="3 3" stroke="#E5DCCB" />
                      <XAxis dataKey="name" tick={{ fontSize: 11, fill: '#817568' }} axisLine={false} tickLine={false} />
                      <YAxis domain={[0, 'auto']} tick={{ fontSize: 11, fill: '#817568' }} axisLine={false} tickLine={false} />
                      <Tooltip content={<CustomTooltip />} />
                      <Bar dataKey="score" fill="#A87950" radius={[6, 6, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                )
              }
            </CardBody>
          </Card>

          <Card>
            <CardHeader><h3 className="font-serif text-base font-semibold text-[#40352B]">All Graded Submissions</h3></CardHeader>
            {subsLoading ? (
              <div className="p-4 space-y-3">{Array(3).fill(0).map((_, i) => <Skeleton key={i} className="h-14 rounded-lg" />)}</div>
            ) : gradedSubs.length === 0 ? (
              <div className="px-5 py-10 text-center text-sm text-[#817568]">No graded submissions yet</div>
            ) : (
              <div className="divide-y divide-[#E5DCCB]/70">
                {gradedSubs.map(s => {
                  const max = s.assignmentMaxScore ?? assignments.find(x => x.id === s.assignmentId)?.maxScore ?? 100
                  const pct = s.marks / max
                  return (
                    <div key={s.id} className="flex items-start gap-4 px-5 py-4 hover:bg-[#F7F4EC] transition-colors">
                      <div className={`w-10 h-10 rounded-xl flex items-center justify-center shrink-0 font-mono font-bold text-sm ${
                        pct >= 0.9 ? 'bg-sage-50 text-sage-700 border border-sage-200' :
                        pct >= 0.7 ? 'bg-amber-50 text-amber-700 border border-amber-200' :
                        'bg-rose-50 text-rose-700 border border-rose-200'
                      }`}>{s.marks}</div>
                      <div className="flex-1 min-w-0">
                        <p className="text-sm font-medium text-[#40352B]">{titleFor(s.assignmentId)}</p>
                        {s.feedback && <p className="text-xs text-[#817568] mt-0.5 italic">&quot;{s.feedback}&quot;</p>}
                        {s.executionMs != null && <p className="text-xs text-[#817568] mt-0.5">{s.executionMs}ms · exit {s.exitCode}</p>}
                      </div>
                      <div className="text-right shrink-0">
                        <div className="h-1.5 w-24 bg-[#E5DCCB] rounded-full overflow-hidden">
                          <div className={`h-full rounded-full ${pct >= 0.9 ? 'bg-[#87947A]' : pct >= 0.7 ? 'bg-amber-500' : 'bg-rose-500'}`}
                            style={{ width: `${Math.min(pct * 100, 100)}%` }} />
                        </div>
                        <p className="text-xs text-[#817568] mt-1">{s.marks}/{max}</p>
                      </div>
                    </div>
                  )
                })}
              </div>
            )}
          </Card>
        </>
      )}
    </div>
  )
}
