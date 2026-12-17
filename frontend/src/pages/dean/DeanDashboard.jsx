import { Link } from 'react-router-dom'
import { Users, Layers, UsersRound, ClipboardList, Building2, ArrowRight, GraduationCap, BookOpen } from 'lucide-react'
import { StatCard, Card, CardHeader, Avatar, Badge } from '../../components/ui/index.jsx'
import ErrorState from '../../components/ui/ErrorState'
import Skeleton from '../../components/ui/Skeleton'
import { useFetch } from '../../hooks'
import { analyticsService, userService } from '../../services'
import { useAuth } from '../../context/useAuth'
import { roleColor } from '../../utils'

export default function DeanDashboard() {
  const { user } = useAuth()

  const {
    data: stats,
    loading: statsLoading,
    error: statsError,
    errorStatus: statsErrorStatus,
    refetch: refetchStats,
  } = useFetch(() => analyticsService.deanStats().then(r => r.data))

  const {
    data: usersPage,
    loading: usersLoading,
    error: usersError,
    errorStatus: usersErrorStatus,
    refetch: refetchUsers,
  } = useFetch(() => userService.getAll({ page: 0, size: 6, sort: 'id,desc' }).then(r => r.data))

  const recentUsers = usersPage?.content ?? []

  return (
    <div className="space-y-6 animate-slide-up">
      {/* College Header Banner */}
      <Card className="p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4 bg-[#FFFEFA]">
        <div className="flex items-center gap-3.5">
          <div className="w-11 h-11 rounded-xl bg-[#F1EBDD] border border-[#E5DCCB] flex items-center justify-center shrink-0">
            <Building2 className="h-5 w-5 text-[#A87950]" />
          </div>
          <div>
            <p className="text-xs font-semibold uppercase tracking-[0.12em] text-[#A87950]">
              College Workspace
            </p>
            <h2 className="font-serif text-xl font-bold text-[#40352B]">
              {stats?.collegeName || user?.collegeName || 'Your College'}
            </h2>
          </div>
        </div>
        <div className="flex flex-wrap gap-2">
          <Link
            to="/dean/users"
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl text-sm font-medium bg-[#F7F4EC] border border-[#E5DCCB] text-[#40352B] hover:border-[#A87950] transition-colors"
          >
            User Directory
            <ArrowRight className="h-3.5 w-3.5 text-[#A87950]" />
          </Link>
          <Link
            to="/dean/batches"
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl text-sm font-medium bg-[#A87950] text-[#FFFEFA] hover:bg-walnut-600 transition-colors shadow-paper"
          >
            Manage Batches
            <ArrowRight className="h-3.5 w-3.5" />
          </Link>
        </div>
      </Card>

      {/* KPI Cards */}
      {statsError ? (
        <ErrorState status={statsErrorStatus} message={statsError} onRetry={refetchStats} />
      ) : statsLoading ? (
        <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
          {Array(4).fill(0).map((_, i) => <Skeleton key={i} className="h-28 rounded-2xl" />)}
        </div>
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
          <StatCard
            title="College Users"
            value={stats?.totalUsers ?? 0}
            subtitle={`${stats?.totalTeachers ?? 0} Teachers · ${stats?.totalStudents ?? 0} Students`}
            icon={Users}
            color="walnut"
          />
          <StatCard
            title="Academic Batches"
            value={stats?.totalBatches ?? 0}
            subtitle="Managed by College Dean"
            icon={Layers}
            color="sage"
          />
          <StatCard
            title="Sections"
            value={stats?.totalSections ?? 0}
            subtitle="Read-only overview (Stage 4 Coordinator)"
            icon={UsersRound}
            color="amber"
          />
          <StatCard
            title="Submissions"
            value={stats?.totalSubmissions ?? 0}
            subtitle="Total college lab submissions"
            icon={ClipboardList}
            color="walnut"
          />
        </div>
      )}

      {/* Recent College Users + Stage 3 Notice */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <Card className="lg:col-span-2 p-5 space-y-4">
          <CardHeader
            title="Recent College Users"
            subtitle="Read-only preview of users belonging to your college"
            action={
              <Link to="/dean/users" className="text-xs font-semibold text-[#A87950] hover:underline">
                View All →
              </Link>
            }
          />
          {usersError ? (
            <ErrorState status={usersErrorStatus} message={usersError} onRetry={refetchUsers} />
          ) : usersLoading ? (
            <div className="space-y-2.5">
              {Array(4).fill(0).map((_, i) => <Skeleton key={i} className="h-12 rounded-xl" />)}
            </div>
          ) : recentUsers.length === 0 ? (
            <p className="text-sm text-[#817568] py-6 text-center">No users in this college yet.</p>
          ) : (
            <div className="divide-y divide-[#E5DCCB]">
              {recentUsers.map(u => (
                <div key={u.id} className="py-3 flex items-center justify-between gap-3">
                  <div className="flex items-center gap-3 min-w-0">
                    <Avatar name={u.name} size="sm" />
                    <div className="min-w-0">
                      <p className="text-sm font-medium text-[#40352B] truncate">{u.name}</p>
                      <p className="text-xs text-[#817568] truncate">{u.email}</p>
                    </div>
                  </div>
                  <div className="flex items-center gap-2 shrink-0">
                    <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${roleColor[u.role] || ''}`}>
                      {u.role}
                    </span>
                    <Badge variant={u.active ? 'green' : 'rose'}>
                      {u.accountStatus || (u.active ? 'ACTIVE' : 'INACTIVE')}
                    </Badge>
                  </div>
                </div>
              ))}
            </div>
          )}
        </Card>

        <Card className="p-5 space-y-4">
          <CardHeader title="Upcoming Workflows" subtitle="Planned in Stages 3 & 4" />
          <div className="space-y-3 text-xs text-[#6F6255]">
            <div className="p-3.5 rounded-xl bg-[#F7F4EC] border border-[#E5DCCB] space-y-1">
              <p className="font-semibold text-[#40352B] flex items-center gap-1.5">
                <GraduationCap className="h-4 w-4 text-[#A87950]" />
                Student &amp; Teacher Approval (Stage 3)
              </p>
              <p>Review pending college applicants and assign batches upon approval.</p>
            </div>
            <div className="p-3.5 rounded-xl bg-[#F7F4EC] border border-[#E5DCCB] space-y-1">
              <p className="font-semibold text-[#40352B] flex items-center gap-1.5">
                <BookOpen className="h-4 w-4 text-[#87947A]" />
                Departments &amp; Coordinators (Stages 3–4)
              </p>
              <p>Appoint department-scoped Coordinators who manage sections and subjects.</p>
            </div>
          </div>
        </Card>
      </div>
    </div>
  )
}
