import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Building2, Clock, Users, Code2, ShieldCheck, ArrowRight, Power } from 'lucide-react'
import { StatCard, Card, CardHeader, Badge, Avatar } from '../../components/ui/index.jsx'
import ErrorState from '../../components/ui/ErrorState'
import Skeleton from '../../components/ui/Skeleton'
import { useFetch } from '../../hooks'
import { analyticsService, collegeService } from '../../services'
import { useToast } from '../../components/ui/useToast'
import { useAuth } from '../../context/useAuth'

export default function GlobalAdminDashboard() {
  const toast = useToast()
  const { user: currentUser } = useAuth()
  const [togglingId, setTogglingId] = useState(null)

  const {
    data: stats,
    loading: statsLoading,
    error: statsError,
    errorStatus: statsErrorStatus,
    refetch: refetchStats,
  } = useFetch(() => analyticsService.globalAdminStats().then(r => r.data))

  const {
    data: globalAdmins = [],
    loading: adminsLoading,
    error: adminsError,
    errorStatus: adminsErrorStatus,
    refetch: refetchAdmins,
  } = useFetch(() => collegeService.listGlobalAdmins().then(r => r.data))

  const handleToggleGlobalAdmin = async (admin) => {
    setTogglingId(admin.id)
    try {
      const nextActive = admin.accountStatus !== 'ACTIVE'
      await collegeService.updateGlobalAdminStatus(admin.id, { active: nextActive })
      toast(`Global Admin ${nextActive ? 'activated' : 'deactivated'}`, 'success')
      refetchAdmins()
      refetchStats()
    } catch (e) {
      toast(e?.response?.data?.message || 'Could not update Global Admin status', 'error')
    } finally {
      setTogglingId(null)
    }
  }

  return (
    <div className="space-y-6 animate-slide-up">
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
            title="Colleges"
            value={stats?.totalColleges ?? 0}
            subtitle={`${stats?.activeColleges ?? 0} active · ${stats?.suspendedColleges ?? 0} suspended`}
            icon={Building2}
            color="walnut"
          />
          <StatCard
            title="Pending College Requests"
            value={stats?.pendingCollegeRequests ?? 0}
            subtitle="Awaiting Global Admin review"
            icon={Clock}
            color="amber"
          />
          <StatCard
            title="Platform Users"
            value={(stats?.totalDeans ?? 0) + (stats?.totalTeachers ?? 0) + (stats?.totalStudents ?? 0)}
            subtitle={`${stats?.totalDeans ?? 0} Deans · ${stats?.totalTeachers ?? 0} Teachers · ${stats?.totalStudents ?? 0} Students`}
            icon={Users}
            color="sage"
          />
          <StatCard
            title="Language Catalog"
            value={stats?.totalLanguages ?? 0}
            subtitle="Global supported runtimes"
            icon={Code2}
            color="walnut"
          />
        </div>
      )}

      {/* Quick Navigation & Global Admins */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <Card className="p-5 space-y-4">
          <CardHeader title="Platform Workflows" subtitle="Manage onboarding & catalog" />
          <div className="space-y-3">
            <Link
              to="/global-admin/colleges"
              className="flex items-center justify-between p-3.5 rounded-xl bg-[#F7F4EC] border border-[#E5DCCB] hover:border-[#A87950] transition-colors"
            >
              <div>
                <p className="text-sm font-semibold text-[#40352B]">Review College Requests</p>
                <p className="text-xs text-[#817568] mt-0.5">
                  {stats?.pendingCollegeRequests ?? 0} pending applications
                </p>
              </div>
              <ArrowRight className="h-4 w-4 text-[#A87950]" />
            </Link>

            <Link
              to="/global-admin/languages"
              className="flex items-center justify-between p-3.5 rounded-xl bg-[#F7F4EC] border border-[#E5DCCB] hover:border-[#A87950] transition-colors"
            >
              <div>
                <p className="text-sm font-semibold text-[#40352B]">Global Language Catalog</p>
                <p className="text-xs text-[#817568] mt-0.5">
                  Configure platform-wide coding runtimes
                </p>
              </div>
              <ArrowRight className="h-4 w-4 text-[#A87950]" />
            </Link>
          </div>
        </Card>

        <Card className="lg:col-span-2 p-5 space-y-4">
          <CardHeader
            title="Global Administrators"
            subtitle="Platform-level administrators (college academic data isolated)"
          />
          {adminsError ? (
            <ErrorState status={adminsErrorStatus} message={adminsError} onRetry={refetchAdmins} />
          ) : adminsLoading ? (
            <div className="space-y-2.5">
              {Array(2).fill(0).map((_, i) => <Skeleton key={i} className="h-14 rounded-xl" />)}
            </div>
          ) : (
            <div className="divide-y divide-[#E5DCCB]">
              {globalAdmins.map((admin) => {
                const isSelf = currentUser?.id === admin.id
                const isActive = admin.accountStatus === 'ACTIVE'
                return (
                  <div key={admin.id} className="py-3 flex items-center justify-between gap-3">
                    <div className="flex items-center gap-3 min-w-0">
                      <Avatar name={admin.name} size="sm" />
                      <div className="min-w-0">
                        <p className="text-sm font-medium text-[#40352B] truncate flex items-center gap-1.5">
                          {admin.name}
                          {isSelf && <Badge variant="blue">You</Badge>}
                        </p>
                        <p className="text-xs text-[#817568] truncate">{admin.email}</p>
                      </div>
                    </div>
                    <div className="flex items-center gap-2 shrink-0">
                      <Badge variant={isActive ? 'green' : 'rose'}>
                        {admin.accountStatus}
                      </Badge>
                      <button
                        type="button"
                        disabled={isSelf || togglingId === admin.id}
                        aria-label={isActive ? `Deactivate ${admin.name}` : `Activate ${admin.name}`}
                        onClick={() => handleToggleGlobalAdmin(admin)}
                        className="p-1.5 rounded-lg border border-[#E5DCCB] text-[#817568] hover:text-[#40352B] hover:bg-[#F1EBDD] disabled:opacity-40 disabled:cursor-not-allowed transition-colors"
                        title={isSelf ? 'Cannot deactivate your own account' : (isActive ? 'Deactivate' : 'Activate')}
                      >
                        <Power className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  </div>
                )
              })}
              {globalAdmins.length === 0 && (
                <div className="py-6 text-center text-sm text-[#817568] flex items-center justify-center gap-2">
                  <ShieldCheck className="h-4 w-4 text-[#A87950]" />
                  No Global Admins found.
                </div>
              )}
            </div>
          )}
        </Card>
      </div>
    </div>
  )
}
