import { useState } from 'react'
import { BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer } from 'recharts'
import { Card, CardHeader, CardBody, Avatar } from '../../components/ui/index.jsx'
import { Select } from '../../components/forms'
import ErrorState from '../../components/ui/ErrorState'
import { useFetch } from '../../hooks'
import { analyticsService, sectionService } from '../../services'
import Skeleton from '../../components/ui/Skeleton'

const CustomTooltip = ({ active, payload, label }) => {
  if (!active || !payload?.length) return null
  return (
    <div className="bg-[#FFFEFA] border border-[#E5DCCB] rounded-lg px-3 py-2 shadow-card text-xs">
      <p className="text-[#817568]">{label}</p>
      <p className="text-[#40352B] font-semibold">{payload[0].value}{payload[0].name === 'avg' ? '%' : ''}</p>
    </div>
  )
}

export default function PerformancePage() {
  const [selectedSection, setSelectedSection] = useState('')

  // GET /sections?page=0&size=100 → Page<SectionDTO> { id, name, batchId, teacherId, studentCount }
  const { data: sectionsPage } = useFetch(() =>
    sectionService.getAll({ page: 0, size: 100 }).then(r => r.data)
  )
  const sections = sectionsPage?.content ?? []

  // GET /analytics/teacher?sectionId=
  // Response: { assignmentCount, submissionCount, pendingGrade, avgScore, scoreDistribution[] }
  const { data: teacherStats, loading: statsLoading, error: statsError, errorStatus: statsErrorStatus, refetch: refetchStats } = useFetch(
    () => analyticsService.teacherStats(selectedSection ? { sectionId: selectedSection } : {}).then(r => r.data),
    [selectedSection]
  )

  // GET /analytics/sections/:sectionId → { sectionId, completionRate, topStudentIds[], scoreHistogram[], languageUsage[] }
  const { data: sectionStats, loading: sectionLoading, error: sectionError, errorStatus: sectionErrorStatus, refetch: refetchSection } = useFetch(
    () => selectedSection
      ? analyticsService.sectionPerformance(selectedSection).then(r => r.data)
      : Promise.resolve(null),
    [selectedSection]
  )

  // scoreHistogram: array of { bucket, count } from the API
  const histogramData = sectionStats?.scoreHistogram ?? []
  // languageUsage: array of { languageId, count }
  const languageData = sectionStats?.languageUsage ?? []
  const topStudents = sectionStats?.topStudentIds ?? []

  return (
    <div className="space-y-6 animate-slide-up">
      {/* Section Filter */}
      <div className="flex items-center gap-3">
        <Select value={selectedSection} onChange={e => setSelectedSection(e.target.value)} className="w-56">
          <option value="">All Sections</option>
          {/* SectionDTO: { id, name } */}
          {sections.map(s => <option key={s.id} value={s.id}>{s.name}</option>)}
        </Select>
      </div>

      {/* Teacher Stats Summary */}
      {statsError ? (
        <ErrorState status={statsErrorStatus} message={statsError} onRetry={refetchStats} />
      ) : (
        <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
          {['Assignments', 'Submissions', 'Pending Grade', 'Avg Score'].map((label, i) => {
            const vals = [teacherStats?.assignmentCount, teacherStats?.submissionCount, teacherStats?.pendingGrade, teacherStats?.avgScore != null ? `${Math.round(teacherStats.avgScore)}%` : '—']
            return (
              <div key={label} className="p-4 rounded-xl bg-[#FFFEFA] border border-[#E5DCCB] shadow-card">
                <p className="text-[11px] font-semibold uppercase tracking-wider text-[#817568] mb-1">{label}</p>
                {statsLoading ? <Skeleton className="h-7 w-16 rounded" /> :
                  <p className="text-2xl font-bold font-mono text-[#40352B]">{vals[i] ?? '—'}</p>
                }
              </div>
            )
          })}
        </div>
      )}

      {selectedSection && sectionError && (
        <ErrorState status={sectionErrorStatus} message={sectionError} onRetry={refetchSection} />
      )}

      <div className="grid grid-cols-1 xl:grid-cols-2 gap-6">
        {/* Score Histogram */}
        <Card>
          <CardHeader>
            <h3 className="font-serif text-base font-semibold text-[#40352B]">Score Distribution</h3>
            <p className="text-xs text-[#817568] mt-0.5">{selectedSection ? 'Selected section' : 'All sections'}</p>
          </CardHeader>
          <CardBody>
            {sectionLoading ? <Skeleton className="h-48 rounded-xl" /> :
              histogramData.length === 0 ? (
                <div className="h-48 flex items-center justify-center text-sm text-[#817568]">
                  {selectedSection ? 'No histogram data yet' : 'Select a section to see distribution'}
                </div>
              ) : (
                <ResponsiveContainer width="100%" height={220}>
                  <BarChart data={histogramData}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#E5DCCB" />
                    <XAxis dataKey="bucket" tick={{ fontSize: 11, fill: '#817568' }} axisLine={false} tickLine={false} />
                    <YAxis tick={{ fontSize: 11, fill: '#817568' }} axisLine={false} tickLine={false} />
                    <Tooltip content={<CustomTooltip />} />
                    <Bar dataKey="count" name="submissions" fill="#A87950" radius={[4, 4, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              )
            }
          </CardBody>
        </Card>

        {/* Language Usage */}
        <Card>
          <CardHeader>
            <h3 className="font-serif text-base font-semibold text-[#40352B]">Language Usage</h3>
          </CardHeader>
          <CardBody>
            {sectionLoading ? <Skeleton className="h-48 rounded-xl" /> :
              languageData.length === 0 ? (
                <div className="h-48 flex items-center justify-center text-sm text-[#817568]">
                  {selectedSection ? 'No data yet' : 'Select a section to see language breakdown'}
                </div>
              ) : (
                <ResponsiveContainer width="100%" height={220}>
                  <BarChart data={languageData} layout="vertical">
                    <CartesianGrid strokeDasharray="3 3" stroke="#E5DCCB" />
                    <XAxis type="number" tick={{ fontSize: 11, fill: '#817568' }} axisLine={false} tickLine={false} />
                    <YAxis type="category" dataKey="languageId" tick={{ fontSize: 11, fill: '#817568' }} axisLine={false} tickLine={false} width={60}
                      tickFormatter={id => `Lang #${id}`} />
                    <Tooltip content={<CustomTooltip />} />
                    <Bar dataKey="count" name="submissions" fill="#87947A" radius={[0, 4, 4, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              )
            }
          </CardBody>
        </Card>
      </div>

      {/* Top Students */}
      <Card>
        <CardHeader>
          <h3 className="font-serif text-base font-semibold text-[#40352B]">Top Performing Students</h3>
          <p className="text-xs text-[#817568] mt-0.5">
            {selectedSection ? `Section analytics — ${topStudents.length} top student IDs` : 'Select a section to see top students'}
          </p>
        </CardHeader>
        {sectionLoading ? (
          <div className="p-4 space-y-3">{Array(3).fill(0).map((_, i) => <Skeleton key={i} className="h-12 rounded-lg" />)}</div>
        ) : topStudents.length === 0 ? (
          <p className="px-5 py-8 text-sm text-center text-[#817568]">
            {selectedSection ? 'No student data yet' : 'Select a section above'}
          </p>
        ) : (
          <div className="divide-y divide-[#E5DCCB]/70">
            {/* topStudentIds: number[] — display IDs since backend gives IDs only */}
            {topStudents.map((studentId, i) => (
              <div key={studentId} className="flex items-center gap-4 px-5 py-4 hover:bg-[#F7F4EC] transition-colors">
                <div className={`w-8 h-8 rounded-full flex items-center justify-center font-bold text-sm font-mono ${i === 0 ? 'bg-amber-400 text-[#FFFEFA]' :
                    i === 1 ? 'bg-[#C9BEAD] text-[#40352B]' :
                      i === 2 ? 'bg-[#A87950] text-[#FFFEFA]' :
                        'bg-[#F1EBDD] text-[#817568]'
                  }`}>{i + 1}</div>
                <Avatar name={`Student ${studentId}`} size="sm" />
                <div className="flex-1">
                  <p className="text-sm font-medium text-[#40352B]">Student #{studentId}</p>
                </div>
              </div>
            ))}
          </div>
        )}
      </Card>
    </div>
  )
}
