import { useMemo } from 'react'
import { UsersRound, BookOpen, GitBranch, ClipboardCheck, ShieldCheck, Layers } from 'lucide-react'
import { Card, Badge } from '../../components/ui/index.jsx'
import { useAuth } from '../../context/useAuth'
import { useFetch } from '../../hooks'
import { batchService } from '../../services'

const UPCOMING_MODULES = [
  {
    icon: UsersRound,
    title: 'Sections Management',
    stage: 'Stage 4',
    description: 'Create and organize sections within your assigned batches and semesters.',
  },
  {
    icon: BookOpen,
    title: 'Subjects Catalog',
    stage: 'Stage 4',
    description: 'Define subjects and associate them with section curricula.',
  },
  {
    icon: GitBranch,
    title: 'Teacher & Student Allocations',
    stage: 'Stage 4',
    description: 'Assign subject-wise instructors and enroll batch students into sections.',
  },
  {
    icon: ClipboardCheck,
    title: 'Test Approvals',
    stage: 'Stage 7',
    description: 'Review and approve coding tests before publishing to sections.',
  },
]

export default function CoordinatorDashboard() {
  const { user } = useAuth()
  const assignedIds = useMemo(
    () => (Array.isArray(user?.coordinatorBatchIds) ? user.coordinatorBatchIds : []),
    [user]
  )

  const { data: batchesData } = useFetch(() => batchService.getAll().then(r => r.data))
  const assignedBatches = useMemo(() => {
    const all = Array.isArray(batchesData) ? batchesData : (batchesData?.content ?? [])
    const idSet = new Set(assignedIds)
    return all.filter(b => idSet.has(b.id))
  }, [batchesData, assignedIds])

  return (
    <div className="space-y-6 animate-slide-up">
      <Card className="p-6 bg-[#FFFEFA]">
        <div className="flex items-start gap-3.5">
          <div className="w-11 h-11 rounded-xl bg-[#F1EBDD] border border-[#E5DCCB] flex items-center justify-center shrink-0">
            <ShieldCheck className="h-5 w-5 text-[#A87950]" />
          </div>
          <div className="flex-1 min-w-0">
            <Badge variant="green">Active Batch Coordinator</Badge>
            <h2 className="font-serif text-xl font-bold text-[#40352B] mt-2">
              Batch Coordinator Workspace
            </h2>
            <p className="text-sm text-[#817568] mt-1 max-w-2xl">
              Your Coordinator authority is scoped strictly to the batches assigned to you by your College Dean. Your regular Teaching portal remains active alongside this workspace.
            </p>
          </div>
        </div>
      </Card>

      {/* Assigned Batch Scopes */}
      <Card className="p-5 space-y-4">
        <div className="flex items-center justify-between gap-2">
          <div>
            <h3 className="font-serif text-base font-semibold text-[#40352B]">
              Assigned Batch Scopes ({assignedIds.length})
            </h3>
            <p className="text-xs text-[#817568]">
              Only batches explicitly listed here are authorized under your Coordinator role.
            </p>
          </div>
        </div>

        {assignedBatches.length > 0 ? (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
            {assignedBatches.map(b => (
              <div
                key={b.id}
                className="p-4 rounded-xl bg-[#F7F4EC] border border-[#E5DCCB] flex items-start gap-3"
              >
                <div className="w-9 h-9 rounded-lg bg-[#FFFEFA] border border-[#E5DCCB] flex items-center justify-center shrink-0">
                  <Layers className="h-4 w-4 text-[#A87950]" />
                </div>
                <div className="min-w-0">
                  <p className="text-sm font-semibold text-[#40352B] truncate">{b.name}</p>
                  <p className="text-xs text-[#817568] mt-0.5">
                    Year {b.year} · {b.studentCount ?? 0} students
                  </p>
                </div>
              </div>
            ))}
          </div>
        ) : (
          <div className="flex flex-wrap gap-2">
            {assignedIds.map(id => (
              <Badge key={id} variant="amber">Batch #{id}</Badge>
            ))}
          </div>
        )}
      </Card>

      {/* Upcoming Stage 4+ Modules */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {UPCOMING_MODULES.map(({ icon: Icon, title, stage, description }) => (
          <Card key={title} className="p-5 flex items-start gap-3.5">
            <div className="w-10 h-10 rounded-xl bg-[#F7F4EC] border border-[#E5DCCB] flex items-center justify-center shrink-0">
              <Icon className="h-5 w-5 text-[#A87950]" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-sm font-semibold text-[#40352B]">{title}</h3>
                <span className="text-[10px] font-semibold uppercase tracking-wider px-2 py-0.5 rounded bg-[#F1EBDD] text-[#817568]">
                  Upcoming ({stage})
                </span>
              </div>
              <p className="text-xs text-[#817568] mt-1.5 leading-relaxed">{description}</p>
            </div>
          </Card>
        ))}
      </div>
    </div>
  )
}
