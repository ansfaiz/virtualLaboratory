import { useState, useMemo } from 'react'
import Editor from '@monaco-editor/react'
import { FileCode, CheckCircle2, Clock, Code2 } from 'lucide-react'
import { Card } from '../../components/ui/index.jsx'
import Button from '../../components/ui/Button'
import DataTable from '../../components/ui/DataTable'
import Modal from '../../components/ui/Modal'
import ErrorState from '../../components/ui/ErrorState'
import { statusColor, formatDateTime, monacoLanguageMap } from '../../utils'
import { useFetch } from '../../hooks'
import { submissionService, assignmentService, languageService } from '../../services'
import Skeleton from '../../components/ui/Skeleton'

export default function StudentSubmissionsPage() {
  const [viewModal, setViewModal] = useState({ open: false, submission: null })

  const { data: submissions = [], loading: subsLoading, error, errorStatus, refetch } = useFetch(() =>
    submissionService.getMine().then(r => r.data)
  )

  const { data: assignments = [] } = useFetch(() =>
    assignmentService.getForStudent().then(r => r.data)
  )

  const { data: languages = [] } = useFetch(() =>
    languageService.getAll().then(r => r.data)
  )

  const assignmentById = useMemo(() => {
    const map = new Map()
    for (const a of assignments) map.set(a.id, a)
    return map
  }, [assignments])

  const titleFor = (assignmentId) =>
    assignmentById.get(assignmentId)?.title ?? `Assignment #${assignmentId}`

  const resolveLanguage = (sub) => {
    const assn = assignmentById.get(sub?.assignmentId)
    if (!assn?.languageId) return null
    return languages.find(l => l.id === assn.languageId) ?? null
  }

  const columns = [
    { key: 'assignmentId', label: 'Assignment', sortable: true,
      render: val => <span className="font-medium text-[#40352B]">{titleFor(val)}</span>
    },
    { key: 'submitAt', label: 'Submitted', sortable: true,
      render: val => val ? formatDateTime(val) : '—'
    },
    { key: 'executionMs', label: 'Exec Time',
      render: val => val != null
        ? <span className="code-chip">{val}ms</span>
        : <span className="text-[#817568] text-xs">—</span>
    },
    { key: 'exitCode', label: 'Exit',
      render: val => val != null
        ? <span className={`code-chip ${val === 0 ? 'text-sage-700' : 'text-rose-600'}`}>{val}</span>
        : <span className="text-[#817568] text-xs">—</span>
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
        const max = row.assignmentMaxScore ?? assignmentById.get(row.assignmentId)?.maxScore ?? 100
        return val != null
          ? <span className={`font-mono font-bold text-sm ${val / max >= 0.9 ? 'text-sage-700' : val / max >= 0.7 ? 'text-amber-600' : 'text-rose-600'}`}>{val}/{max}</span>
          : <span className="text-[#817568] text-sm">Pending</span>
      }
    },
    { key: 'feedback', label: 'Feedback',
      render: val => val
        ? <span className="text-xs text-[#817568] italic truncate max-w-xs block">&quot;{val}&quot;</span>
        : <span className="text-xs text-[#817568]">—</span>
    },
    { key: 'actions', label: '',
      render: (_, row) => (
        <div className="flex justify-end">
          <Button size="xs" variant="outline" icon={Code2} onClick={e => { e.stopPropagation(); setViewModal({ open: true, submission: row }) }}>
            View Code
          </Button>
        </div>
      )
    },
  ]

  const viewSub = viewModal.submission
  const viewLang = viewSub ? resolveLanguage(viewSub) : null
  const viewMax = viewSub ? (viewSub.assignmentMaxScore ?? assignmentById.get(viewSub.assignmentId)?.maxScore ?? 100) : 100

  return (
    <div className="animate-slide-up">
      {error ? (
        <ErrorState status={errorStatus} message={error} onRetry={refetch} />
      ) : (
        <Card>
          {subsLoading
            ? <div className="p-4 space-y-3">{Array(5).fill(0).map((_, i) => <Skeleton key={i} className="h-12 rounded-lg" />)}</div>
            : <DataTable
                columns={columns}
                data={submissions}
                emptyIcon={FileCode}
                emptyTitle="No submissions yet"
                emptyDescription="Submit your first assignment to see it here"
              />
          }
        </Card>
      )}

      <Modal
        open={viewModal.open}
        onClose={() => setViewModal({ open: false, submission: null })}
        title={viewSub ? titleFor(viewSub.assignmentId) : 'Submitted Code'}
        size="xl"
        footer={<Button variant="outline" onClick={() => setViewModal({ open: false, submission: null })}>Close</Button>}
      >
        {viewSub && (
          <div className="space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2 p-3.5 rounded-xl bg-[#F1EBDD]/70 border border-[#E5DCCB] text-xs">
              <div className="flex flex-wrap items-center gap-2">
                {viewLang && <span className="code-chip">{viewLang.icon ? `${viewLang.icon} ` : ''}{viewLang.name}</span>}
                <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full font-medium ${statusColor[viewSub.status]}`}>{viewSub.status}</span>
                {viewSub.executionMs != null && <span className="code-chip">{viewSub.executionMs}ms</span>}
                {viewSub.exitCode != null && <span className="code-chip">exit {viewSub.exitCode}</span>}
              </div>
              <div className="flex items-center gap-3 text-[#817568]">
                {viewSub.marks != null && (
                  <span className="font-mono font-semibold text-sage-700">
                    Score: {viewSub.marks}/{viewMax}
                  </span>
                )}
                {viewSub.submitAt && <span>{formatDateTime(viewSub.submitAt)}</span>}
              </div>
            </div>

            <div className="rounded-xl border border-[#E5DCCB] overflow-hidden">
              <div className="px-3 py-1.5 bg-[#F1EBDD] border-b border-[#E5DCCB] text-xs font-mono font-semibold text-[#40352B]">
                Submitted Code (Read-Only)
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
                <span className="font-semibold">Teacher Feedback: </span>{viewSub.feedback}
              </div>
            )}
          </div>
        )}
      </Modal>
    </div>
  )
}
