import { UsersRound, BookOpen, GitBranch, ClipboardCheck, ShieldCheck } from 'lucide-react'
import { Card, Badge } from '../../components/ui/index.jsx'

const UPCOMING_MODULES = [
  {
    icon: UsersRound,
    title: 'Sections Management',
    stage: 'Stage 4',
    description: 'Create and organize department sections within active batches and semesters.',
  },
  {
    icon: BookOpen,
    title: 'Subjects Catalog',
    stage: 'Stage 4',
    description: 'Define department subjects and associate them with section curricula.',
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
    description: 'Review and approve department coding tests before publishing to sections.',
  },
]

export default function CoordinatorDashboard() {
  return (
    <div className="space-y-6 animate-slide-up">
      <Card className="p-6 bg-[#FFFEFA]">
        <div className="flex items-start gap-3.5">
          <div className="w-11 h-11 rounded-xl bg-[#F1EBDD] border border-[#E5DCCB] flex items-center justify-center shrink-0">
            <ShieldCheck className="h-5 w-5 text-[#A87950]" />
          </div>
          <div>
            <Badge variant="amber">Stage 2 Authority Shell</Badge>
            <h2 className="font-serif text-xl font-bold text-[#40352B] mt-2">
              Department Coordinator Workspace
            </h2>
            <p className="text-sm text-[#817568] mt-1 max-w-2xl">
              Coordinator appointments are promoted by the College Dean in Stage 3, and department academic workflows
              activate in Stage 4.
            </p>
          </div>
        </div>
      </Card>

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
