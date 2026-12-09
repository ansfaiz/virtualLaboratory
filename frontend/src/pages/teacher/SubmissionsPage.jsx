import { useState, useMemo } from 'react'
import { useSearchParams } from 'react-router-dom'
import Editor from '@monaco-editor/react'
import { Star, CheckCircle2, Clock, Code2 } from 'lucide-react'
import Button from '../../components/ui/Button'
import { Card, Avatar } from '../../components/ui/index.jsx'
import DataTable from '../../components/ui/DataTable'
import Modal from '../../components/ui/Modal'
import ErrorState from '../../components/ui/ErrorState'
import { SearchInput, Input, Textarea } from '../../components/forms'
import { useToast } from '../../components/ui/useToast'
import { statusColor, formatDateTime, monacoLanguageMap } from '../../utils'
import { useFetch, useMutation, useDebounce } from '../../hooks'
import { submissionService, assignmentService, languageService } from '../../services'
import { getSubmissionWithName, getLanguageName } from '../../utils/dataHelpers'
import Skeleton from '../../components/ui/Skeleton'

export default function SubmissionsPage() {
  const toast = useToast()
  const [searchParams, setSearchParams] = useSearchParams()
  const initialAssignmentId = searchParams.get('assignmentId') ?? ''

  const [search, setSearch]               = useState('')
  const [filterStatus, setFilterStatus]   = useState('ALL')
  const [filterAssignment, setFilterAssignment] = useState(initialAssignmentId)
  const [page, setPage]                   = useState(0)
  const [viewModal, setViewModal]         = useState({ open: false, submission: null })
  const [gradeModal, setGradeModal]       = useState({ open: false, submission: null })
  const [gradeForm, setGradeForm]         = useState({ score: '', feedback: '' })
  const debouncedSearch = useDebounce(search, 400)

  const { data: assnPage } = useFetch(() =>
    assignmentService.getAll({ page: 0, size: 100 }).then(r => r.data)
  )
  const assignments = useMemo(() => assnPage?.content ?? [], [assnPage])

  const { data: languages = [] } = useFetch(() =>
    languageService.getAll().then(r => r.data)
  )

  const assignmentById = useMemo(() => {
    const map = new Map()
    for (const a of assignments) map.set(a.id, a)
    return map
  }, [assignments])

  const assignmentTitle = (id) => assignmentById.get(Number(id))?.title ?? `Assignment #${id}`
  const resolveMaxScore = (sub) => {
    if (sub?.assignmentMaxScore != null) return sub.assignmentMaxScore
    return assignmentById.get(Number(sub?.assignmentId))?.maxScore ?? 100
  }
  const resolveLanguage = (sub) => {
    const assn = assignmentById.get(Number(sub?.assignmentId))
    if (!assn?.languageId) return null
    return languages.find(l => l.id === assn.languageId) ?? { id: assn.languageId, name: getLanguageName(assn.languageId) }
  }

  const params = {
    page, size: 30, sort: 'submitAt,desc',
    ...(filterStatus !== 'ALL' && { status: filterStatus }),
    ...(filterAssignment && { assignmentId: filterAssignment }),
  }
  const { data: subsPage, loading, error, errorStatus, refetch } = useFetch(
    () => submissionService.getAll(params).then(r => r.data),
    [page, filterStatus, filterAssignment]
  )

  const rawSubs = subsPage?.content ?? []
  const allSubs = rawSubs.map(s => {
    try { return getSubmissionWithName(s) } catch { return s }
  })

  const filtered = allSubs.filter(s => {
    const term = debouncedSearch.toLowerCase()
    if (!term) return true
    const name  = (s.studentName ?? `Student #${s.studentId}`).toLowerCase()
    const email = (s.studentEmail ?? '').toLowerCase()
    const title = assignmentTitle(s.assignmentId).toLowerCase()
    return name.includes(term) || email.includes(term) || title.includes(term) || String(s.studentId).includes(term)
  })

  const handleAssignmentFilterChange = (val) => {
    setFilterAssignment(val)
    setPage(0)
    const next = new URLSearchParams(searchParams)
    if (val) next.set('assignmentId', val)
    else next.delete('assignmentId')
    setSearchParams(next, { replace: true })
  }

  const openGrade = (sub) => {
    setGradeForm({ score: sub.marks ?? '', feedback: sub.feedback ?? '' })
    setGradeModal({ open: true, submission: sub })
  }

  const { mutate: gradeSubmission, loading: grading } = useMutation(
    ({ id, data }) => submissionService.grade(id, data)
  )

  const handleGrade = async () => {
    const maxScore = resolveMaxScore(gradeModal.submission)
    if (gradeForm.score === '' || gradeForm.score === null) {
      toast('Enter a score', 'error'); return
    }
    const numericScore = Number(gradeForm.score)
    if (Number.isNaN(numericScore) || numericScore < 0 || numericScore > maxScore) {
      toast(`Score must be between 0 and ${maxScore}`, 'error'); return
    }
    try {
      await gradeSubmission({
        id: gradeModal.submission.id,
        data: { score: numericScore, feedback: gradeForm.feedback || undefined }
      })
      toast('Submission graded!', 'success')
      setGradeModal({ open: false, submission: null })
      refetch()
    } catch (e) { toast(e.message, 'error') }
  }

  const columns = [
    { key: 'studentId', label: 'Student', sortable: true,
      render: (val, row) => (
        <div className="flex items-center gap-2.5">
          <Avatar name={row.studentName ?? `Student ${val}`} size="sm" />
          <div>
            <p className="font-medium text-[#40352B]">
              {row.studentName ?? `Student #${val}`}
            </p>
            {row.studentEmail && (
              <p className="text-xs text-[#817568] font-mono">{row.studentEmail}</p>
            )}
          </div>
        </div>
      )
    },
    { key: 'assignmentId', label: 'Assignment', sortable: true,
      render: (val) => <span className="text-sm text-[#40352B]">{assignmentTitle(val)}</span>
    },
    { key: 'submitAt', label: 'Submitted', sortable: true,
      render: val => <span className="text-xs text-[#817568]">{val ? formatDateTime(val) : '—'}</span>
    },
    { key: 'executionMs', label: 'Time',
      render: val => val != null
        ? <span className="code-chip">{val}ms</span>
        : <span className="text-[#817568]">—</span>
    },
    { key: 'status', label: 'Status',
      render: val => (
        <span className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-medium ${statusColor[val]}`}>
          {val === 'GRADED' ? <CheckCircle2 className="h-3 w-3" /> : <Clock className="h-3 w-3" />}
          {val}
        </span>
      )
    },
    { key: 'marks', label: 'Score',
      render: (val, row) => {
        const maxScore = resolveMaxScore(row)
        return val != null
          ? <span className={`font-mono font-semibold text-sm ${val / maxScore >= 0.8 ? 'text-sage-700' : val / maxScore >= 0.6 ? 'text-amber-600' : 'text-rose-600'}`}>{val}/{maxScore}</span>
          : <span className="text-[#817568] text-sm">—</span>
      }
    },
    { key: 'actions', label: '',
      render: (_, row) => (
        <div className="flex items-center gap-1.5 justify-end">
          <Button size="xs" variant="outline" icon={Code2} onClick={e => { e.stopPropagation(); setViewModal({ open: true, submission: row }) }}>
            View Code
          </Button>
          <Button size="xs" variant="outline" icon={Star} onClick={e => { e.stopPropagation(); openGrade(row) }}>
            {row.status === 'GRADED' ? 'Re-grade' : 'Grade'}
          </Button>
        </div>
      )
    },
  ]

  const viewSub = viewModal.submission
  const viewLang = viewSub ? resolveLanguage(viewSub) : null
  const gradeSub = gradeModal.submission
  const gradeLang = gradeSub ? resolveLanguage(gradeSub) : null
  const gradeMaxScore = gradeSub ? resolveMaxScore(gradeSub) : 100

  return (
    <div className="space-y-5 animate-slide-up">
      {error ? (
        <ErrorState status={errorStatus} message={error} onRetry={refetch} />
      ) : (
        <Card>
          <div className="p-4 flex flex-col sm:flex-row gap-3 flex-wrap">
            <SearchInput value={search} onChange={setSearch} placeholder="Search by student name, email, or assignment..." className="flex-1 min-w-48" />
            <select
              aria-label="Filter by assignment"
              value={filterAssignment}
              onChange={e => handleAssignmentFilterChange(e.target.value)}
              className="px-3 py-1.5 text-sm rounded-lg border border-[#E5DCCB] bg-[#FFFEFA] text-[#40352B] focus:outline-none focus:ring-2 focus:ring-[#A87950]/20"
            >
              <option value="">All Assignments</option>
              {assignments.map(a => <option key={a.id} value={a.id}>{a.title}</option>)}
            </select>
            <div className="flex gap-1.5 flex-wrap">
              {['ALL', 'SUBMITTED', 'GRADED'].map(s => (
                <button key={s} type="button" onClick={() => { setFilterStatus(s); setPage(0) }}
                  className={`px-3 py-1.5 rounded-lg text-xs font-medium transition-colors ${
                    filterStatus === s ? 'bg-[#A87950] text-[#FFFEFA]'
                    : 'bg-[#F1EBDD] border border-[#E5DCCB] text-[#40352B] hover:bg-[#E5DCCB]/70'
                  }`}>{s}</button>
              ))}
            </div>
          </div>
          {loading
            ? <div className="p-4 space-y-3">{Array(5).fill(0).map((_, i) => <Skeleton key={i} className="h-12 rounded-lg" />)}</div>
            : <DataTable
                columns={columns}
                data={filtered}
                emptyTitle="No submissions found"
                pagination={{
                  page: subsPage?.number ?? page,
                  totalPages: subsPage?.totalPages ?? 1,
                  totalElements: subsPage?.totalElements,
                  onPageChange: setPage,
                }}
              />
          }
        </Card>
      )}

      {/* Read-Only View Submission Code Modal */}
      <Modal
        open={viewModal.open}
        onClose={() => setViewModal({ open: false, submission: null })}
        title="Submitted Code"
        size="xl"
        footer={<>
          <Button variant="outline" onClick={() => setViewModal({ open: false, submission: null })}>Close</Button>
          {viewSub && (
            <Button icon={Star} onClick={() => { const s = viewSub; setViewModal({ open: false, submission: null }); openGrade(s) }}>
              {viewSub.status === 'GRADED' ? 'Re-grade' : 'Grade'}
            </Button>
          )}
        </>}
      >
        {viewSub && (
          <div className="space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3 p-4 rounded-xl bg-[#F1EBDD]/70 border border-[#E5DCCB]">
              <div className="flex items-center gap-3">
                <Avatar name={viewSub.studentName ?? `Student ${viewSub.studentId}`} size="md" />
                <div>
                  <p className="text-sm font-semibold text-[#40352B]">
                    {viewSub.studentName ?? `Student #${viewSub.studentId}`}
                  </p>
                  {viewSub.studentEmail && (
                    <p className="text-xs text-[#817568] font-mono">{viewSub.studentEmail}</p>
                  )}
                  <p className="text-xs text-[#817568] mt-0.5">{assignmentTitle(viewSub.assignmentId)}</p>
                </div>
              </div>
              <div className="flex flex-wrap items-center gap-2 text-xs">
                {viewLang && <span className="code-chip">{viewLang.icon ? `${viewLang.icon} ` : ''}{viewLang.name}</span>}
                <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full font-medium ${statusColor[viewSub.status]}`}>{viewSub.status}</span>
                {viewSub.executionMs != null && <span className="code-chip">{viewSub.executionMs}ms</span>}
                {viewSub.exitCode != null && <span className="code-chip">exit {viewSub.exitCode}</span>}
                {viewSub.submitAt && <span className="text-[#817568]">{formatDateTime(viewSub.submitAt)}</span>}
              </div>
            </div>

            <div className="rounded-xl border border-[#E5DCCB] overflow-hidden">
              <div className="px-3 py-2 bg-[#F1EBDD] border-b border-[#E5DCCB] flex items-center justify-between text-xs text-[#817568]">
                <span className="font-mono font-semibold text-[#40352B]">Source Code (Read-Only)</span>
                {viewSub.marks != null && (
                  <span className="font-mono font-semibold text-sage-700">
                    Score: {viewSub.marks}/{resolveMaxScore(viewSub)}
                  </span>
                )}
              </div>
              <div className="h-72 bg-[#FFFEFA]">
                <Editor
                  height="100%"
                  language={monacoLanguageMap[viewLang?.name?.toLowerCase()] || 'plaintext'}
                  value={viewSub.code ?? ''}
                  theme="vs"
                  options={{ readOnly: true, minimap: { enabled: false }, fontSize: 13, fontFamily: '"JetBrains Mono", monospace', scrollBeyondLastLine: false, wordWrap: 'on' }}
                />
              </div>
            </div>

            {(viewSub.stdout || viewSub.stderr) && (
              <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                {viewSub.stdout && (
                  <div>
                    <p className="text-xs font-semibold text-[#817568] mb-1">Standard Output</p>
                    <pre className="text-xs font-mono text-sage-700 bg-sage-50 border border-sage-200 rounded-lg p-3 max-h-36 overflow-auto whitespace-pre-wrap">
                      {viewSub.stdout}
                    </pre>
                  </div>
                )}
                {viewSub.stderr && (
                  <div>
                    <p className="text-xs font-semibold text-[#817568] mb-1">Standard Error</p>
                    <pre className="text-xs font-mono text-rose-700 bg-rose-50 border border-rose-200 rounded-lg p-3 max-h-36 overflow-auto whitespace-pre-wrap">
                      {viewSub.stderr}
                    </pre>
                  </div>
                )}
              </div>
            )}

            {viewSub.feedback && (
              <div className="p-3 rounded-lg bg-[#F7F4EC] border border-[#E5DCCB] text-xs text-[#40352B]">
                <span className="font-semibold">Feedback: </span>{viewSub.feedback}
              </div>
            )}
          </div>
        )}
      </Modal>

      {/* Grade Submission Modal */}
      <Modal open={gradeModal.open} onClose={() => setGradeModal({ open: false, submission: null })}
        title="Grade Submission"
        size="lg"
        footer={<>
          <Button variant="outline" onClick={() => setGradeModal({ open: false, submission: null })}>Cancel</Button>
          <Button loading={grading} onClick={handleGrade} icon={Star}>Submit Grade</Button>
        </>}
      >
        {gradeSub && (
          <div className="space-y-4">
            <div className="p-4 rounded-xl bg-[#F1EBDD]/70 border border-[#E5DCCB]">
              <div className="flex items-center justify-between gap-3 flex-wrap">
                <div className="flex items-center gap-3">
                  <Avatar name={gradeSub.studentName ?? `Student ${gradeSub.studentId}`} size="md" />
                  <div>
                    <p className="text-sm font-medium text-[#40352B]">
                      {gradeSub.studentName ?? `Student #${gradeSub.studentId}`}
                    </p>
                    {gradeSub.studentEmail && (
                      <p className="text-xs text-[#817568] font-mono">{gradeSub.studentEmail}</p>
                    )}
                    <p className="text-xs text-[#817568] mt-0.5">
                      {assignmentTitle(gradeSub.assignmentId)}
                      {gradeSub.executionMs != null && ` · ${gradeSub.executionMs}ms`}
                    </p>
                  </div>
                </div>
                {gradeLang && <span className="code-chip">{gradeLang.icon ? `${gradeLang.icon} ` : ''}{gradeLang.name}</span>}
              </div>
              {gradeSub.stdout && (
                <pre className="mt-3 text-xs font-mono text-sage-700 bg-sage-50 border border-sage-200 rounded p-2 max-h-24 overflow-auto whitespace-pre-wrap">
                  {gradeSub.stdout}
                </pre>
              )}
              {gradeSub.stderr && (
                <pre className="mt-2 text-xs font-mono text-rose-700 bg-rose-50 border border-rose-200 rounded p-2 max-h-24 overflow-auto whitespace-pre-wrap">
                  {gradeSub.stderr}
                </pre>
              )}
            </div>

            <div className="rounded-xl border border-[#E5DCCB] overflow-hidden">
              <div className="px-3 py-1.5 bg-[#F1EBDD] border-b border-[#E5DCCB] text-xs font-mono font-semibold text-[#40352B]">
                Submitted Code
              </div>
              <div className="h-52 bg-[#FFFEFA]">
                <Editor
                  height="100%"
                  language={monacoLanguageMap[gradeLang?.name?.toLowerCase()] || 'plaintext'}
                  value={gradeSub.code ?? ''}
                  theme="vs"
                  options={{ readOnly: true, minimap: { enabled: false }, fontSize: 12.5, fontFamily: '"JetBrains Mono", monospace', scrollBeyondLastLine: false, wordWrap: 'on' }}
                />
              </div>
            </div>

            <Input
              label={`Score (0 – ${gradeMaxScore})`}
              type="number"
              min="0"
              max={gradeMaxScore}
              placeholder={String(gradeMaxScore)}
              value={gradeForm.score}
              onChange={e => setGradeForm(f => ({ ...f, score: e.target.value }))}
            />
            <Textarea label="Feedback (optional)" rows={3} placeholder="Write feedback for the student..."
              value={gradeForm.feedback} onChange={e => setGradeForm(f => ({ ...f, feedback: e.target.value }))} />
          </div>
        )}
      </Modal>
    </div>
  )
}
