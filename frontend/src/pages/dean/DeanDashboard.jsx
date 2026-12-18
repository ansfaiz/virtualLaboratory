import { Link } from 'react-router-dom'
import { Layers, UsersRound, ClipboardList, Building2, ArrowRight, UserCheck, ShieldCheck, AlertTriangle } from 'lucide-react'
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
            to="/dean/registrations"
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl text-sm font-medium bg-[#F7F4EC] border border-[#E5DCCB] text-[#40352B] hover:border-[#A87950] transition-colors"
          >
            Registrations ({stats?.pendingRegistrations ?? 0})
            <ArrowRight className="h-3.5 w-3.5 text-[#A87950]" />
          </Link>
          <Link
            to="/dean/departments"
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl text-sm font-medium bg-[#F7F4EC] border border-[#E5DCCB] text-[#40352B] hover:border-[#A87950] transition-colors"
          >
            Departments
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

      {/* Setup Banner when college has 0 departments (DEC-08) */}
      {!statsLoading && !statsError && (stats?.totalDepartments ?? 0) === 0 && (
        <Card className="p-4 bg-amber-50/90 border-amber-200 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-start gap-3">
            <AlertTriangle className="h-5 w-5 text-amber-700 shrink-0 mt-0.5" />
            <div>
              <p className="text-sm font-semibold text-amber-900">No departments configured yet</p>
              <p className="text-xs text-amber-800 mt-0.5">
                Students and teachers cannot register until you create at least one active department for your college.
              </p>
            </div>
          </div>
          <Link
            to="/dean/departments"
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl text-xs font-semibold bg-amber-700 text-white hover:bg-amber-800 transition-colors shrink-0"
          >
            Create Department
            <ArrowRight className="h-3.5 w-3.5" />
          </Link>
        </Card>
      )}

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
            title="Pending Registrations"
            value={stats?.pendingRegistrations ?? 0}
            subtitle={`${stats?.totalUsers ?? 0} total college users`}
            icon={UserCheck}
            color="amber"
          />
          <StatCard
            title="Departments"
            value={stats?.totalDepartments ?? 0}
            subtitle={`${stats?.totalTeachers ?? 0} Teachers · ${stats?.totalStudents ?? 0} Students`}
            icon={Building2}
            color="walnut"
          />
          <StatCard
            title="Academic Batches"
            value={stats?.totalBatches ?? 0}
            subtitle={`${stats?.activeCoordinators ?? 0} Active Batch Coordinators`}
            icon={Layers}
            color="sage"
          />
          <StatCard
            title="Lab Submissions"
            value={stats?.totalSubmissions ?? 0}
            subtitle={`${stats?.totalSections ?? 0} Sections (Stage 4)`}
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
          <CardHeader title="College Workflows" subtitle="Onboarding & governance shortcuts" />
          <div className="space-y-3 text-xs text-[#6F6255]">
            <Link to="/dean/registrations" className="block p-3.5 rounded-xl bg-[#F7F4EC] border border-[#E5DCCB] hover:border-[#A87950] transition-colors space-y-1">
              <p className="font-semibold text-[#40352B] flex items-center gap-1.5">
                <UserCheck className="h-4 w-4 text-[#A87950]" />
                Review Pending Registrations
              </p>
              <p>Approve students into batches, activate teachers, or purge rejected stubs.</p>
            </Link>
            <Link to="/dean/coordinators" className="block p-3.5 rounded-xl bg-[#F7F4EC] border border-[#E5DCCB] hover:border-[#A87950] transition-colors space-y-1">
              <p className="font-semibold text-[#40352B] flex items-center gap-1.5">
                <ShieldCheck className="h-4 w-4 text-[#87947A]" />
                Batch-Scoped Coordinators
              </p>
              <p>Appoint, reassign, or revoke Batch Coordinators across your college.</p>
            </Link>
            <div className="p-3.5 rounded-xl bg-[#F7F4EC]/60 border border-[#E5DCCB] space-y-1">
              <p className="font-semibold text-[#40352B] flex items-center gap-1.5">
                <UsersRound className="h-4 w-4 text-[#817568]" />
                Sections &amp; Subjects (Stage 4)
              </p>
              <p>Coordinator-managed sections and subject allocations activate in Stage 4.</p>
            </div>
          </div>
        </Card>
      </div>
    </div>
  )
}
