import { useState, useRef } from 'react'
import { useParams, Link, useNavigate } from 'react-router-dom'
import Editor from '@monaco-editor/react'
import {
  Play, Send, ChevronLeft, ChevronDown, ChevronRight,
  Terminal, BookOpen, CheckCircle2, AlertCircle, Loader2, RefreshCw, Clock, Lock
} from 'lucide-react'
import Button from '../../components/ui/Button'
import ErrorState from '../../components/ui/ErrorState'
import { useToast } from '../../components/ui/useToast'
import { useFetch, useMutation } from '../../hooks'
import { assignmentService, submissionService, languageService } from '../../services'
import Skeleton from '../../components/ui/Skeleton'
import { monacoLanguageMap, formatDateTime } from '../../utils'

const CONSOLE_PLACEHOLDER = `// Console output will appear here after running your code.\n// Click "Run Code" to execute against sample input.`

const CONSOLE_STATUS_MAP = {
  COMPLETED:         { state: 'success',           label: 'Completed' },
  COMPILATION_ERROR: { state: 'compilation_error', label: 'Compilation Error' },
  RUNTIME_ERROR:     { state: 'runtime_error',     label: 'Runtime Error' },
  TIMEOUT:           { state: 'timeout',           label: 'Timed Out' },
  PROVIDER_ERROR:    { state: 'provider_error',    label: 'Execution Service Unavailable' },
}

export default function CodingEnvironmentPage() {
  const { id }     = useParams()
  const navigate   = useNavigate()
  const toast      = useToast()
  const editorRef  = useRef(null)

  const [code, setCode]               = useState('')
  const [selectedLangId, setSelectedLangId] = useState(null)
  const [output, setOutput]           = useState('')
  const [stderr, setStderr]           = useState('')
  const [diagnostics, setDiagnostics] = useState('')
  const [executionMs, setExecutionMs] = useState(null)
  const [memoryKb, setMemoryKb]       = useState(null)
  const [consoleState, setConsoleState] = useState('idle') // idle | running | success | executed | compilation_error | runtime_error | timeout | provider_error | error
  const [consoleOpen, setConsoleOpen] = useState(true)
  const [descOpen, setDescOpen]       = useState(true)
  const [customInput, setCustomInput] = useState('')
  const [activeConsoleTab, setActiveConsoleTab] = useState('output')

  // Load assignment and student's own existing submission (if any) together
  const { data: envData, loading: loadingAssignment, error: assignmentError, errorStatus: assignmentErrorStatus, refetch: refetchAssignment } = useFetch(async () => {
    const [assnRes, subsRes] = await Promise.all([
      assignmentService.getById(id),
      assignmentService.getSubmissions(id).catch(() => ({ data: [] })),
    ])
    const a = assnRes.data
    const subs = Array.isArray(subsRes.data) ? subsRes.data : []
    const existingSubmission = subs[0] ?? null
    setCode(existingSubmission?.code ?? a.starterCode ?? '')
    setSelectedLangId(a.languageId)
    return { assignment: a, existingSubmission }
  }, [id])

  const assignment = envData?.assignment ?? null
  const existingSubmission = envData?.existingSubmission ?? null

  const { data: languages = [] } = useFetch(() =>
    languageService.getAll().then(r => r.data)
  )
  const activeLangs = languages.filter(l => l.active)
  const currentLang = languages.find(l => l.id === selectedLangId)

  const isGraded = existingSubmission?.status === 'GRADED'
  const isOverdue = Boolean(assignment?.dueDate && new Date() > new Date(assignment.dueDate))
  const isReadOnly = isGraded || isOverdue

  const handleLangChange = (langId) => {
    if (isReadOnly) return
    setSelectedLangId(Number(langId))
    setOutput('')
    setStderr('')
    setDiagnostics('')
    setExecutionMs(null)
    setMemoryKb(null)
    setConsoleState('idle')
  }

  const resetCode = () => {
    if (isReadOnly) return
    setCode(assignment?.starterCode ?? '')
    toast('Code reset to starter template', 'info')
  }

  const handleRun = async () => {
    if (!code.trim()) { toast('Write some code first', 'error'); return }
    if (!selectedLangId) { toast('Select a language first', 'error'); return }
    setConsoleState('running')
    setConsoleOpen(true)
    setActiveConsoleTab('output')
    setOutput('')
    setStderr('')
    setDiagnostics('')
    setExecutionMs(null)
    setMemoryKb(null)
    try {
      const res = await submissionService.runCode({
        code,
        languageId: selectedLangId,
        stdin: customInput || undefined,
      })
      const result = res?.data ?? res
      const nextStdout = result.stdout ?? ''
      const nextStderr = result.stderr ?? ''
      setOutput(nextStdout)
      setStderr(nextStderr)
      setDiagnostics(result.diagnostics ?? '')
      setExecutionMs(result.executionMs ?? null)
      setMemoryKb(result.memoryKb ?? null)

      if (result.status && CONSOLE_STATUS_MAP[result.status]) {
        if (result.status === 'COMPLETED' && (result.exitCode === null || result.exitCode === undefined) && !nextStderr.trim()) {
          setConsoleState('executed')
        } else {
          setConsoleState(CONSOLE_STATUS_MAP[result.status].state)
        }
      } else {
        const hasKnownExitCode = result.exitCode !== null && result.exitCode !== undefined
        if (hasKnownExitCode) {
          setConsoleState(result.exitCode === 0 ? 'success' : 'error')
        } else if (nextStderr.trim()) {
          setConsoleState('error')
        } else {
          setConsoleState('executed')
        }
      }
    } catch (err) {
      const httpStatus = err?.response?.status
      const msg = err?.response?.data?.message || err?.message || 'Execution failed'
      if (httpStatus === 503) {
        setStderr(msg || 'Execution service is currently unavailable.')
        setConsoleState('provider_error')
      } else if (msg.toLowerCase().includes('timeout') || msg.toLowerCase().includes('timed out')) {
        setStderr(msg)
        setConsoleState('timeout')
      } else {
        setStderr(msg)
        setConsoleState('error')
      }
    }
  }

  const { mutate: submitCode, loading: submitting } = useMutation(submissionService.submit)

  const handleSubmit = async () => {
    if (isReadOnly) return
    if (!code.trim()) { toast('Write some code first', 'error'); return }
    try {
      await submitCode({ assignmentId: Number(id), code, languageId: selectedLangId })
      toast('Solution submitted!', 'success')
      navigate('/student/assignments')
    } catch (e) { toast(e.message, 'error') }
  }

  if (loadingAssignment) {
    return (
      <div className="h-[calc(100vh-64px)] flex flex-col -m-6">
        <div className="p-4 space-y-3">
          <Skeleton className="h-10 rounded-lg" />
          <Skeleton className="h-full rounded-lg" style={{ minHeight: 400 }} />
        </div>
      </div>
    )
  }

  if (assignmentError) {
    return (
      <div className="max-w-xl mx-auto mt-10">
        <ErrorState
          status={assignmentErrorStatus}
          message={assignmentError}
          onRetry={refetchAssignment}
          action={<Link to="/student/assignments"><Button variant="outline" size="sm">Back to Assignments</Button></Link>}
        />
      </div>
    )
  }

  if (!assignment) {
    return (
      <ErrorState
        status={404}
        message="Assignment not found."
        action={<Link to="/student/assignments"><Button variant="outline" size="sm">Go Back</Button></Link>}
      />
    )
  }

  return (
    <div className="h-[calc(100vh-64px)] flex flex-col -m-4 sm:-m-6 overflow-hidden">
      {/* Top Bar */}
      <div className="flex flex-wrap items-center gap-2.5 sm:gap-3 px-4 py-3 bg-[#FFFEFA] border-b border-[#E5DCCB] shrink-0">
        <Link to="/student/assignments" aria-label="Back to assignments" className="text-[#817568] hover:text-[#40352B]">
          <ChevronLeft className="h-5 w-5" />
        </Link>
        <div className="flex-1 min-w-0">
          <h2 className="font-serif text-sm sm:text-base font-semibold text-[#40352B] truncate">{assignment.title}</h2>
        </div>

        <select
          aria-label="Programming language"
          value={selectedLangId ?? ''}
          disabled={isReadOnly}
          onChange={e => handleLangChange(e.target.value)}
          className="px-3 py-1.5 text-sm rounded-lg border border-[#E5DCCB] bg-[#F7F4EC] text-[#40352B] focus:outline-none focus:ring-2 focus:ring-[#A87950]/20 font-mono disabled:opacity-60"
        >
          {activeLangs.map(l => (
            <option key={l.id} value={l.id}>{l.icon} {l.name}</option>
          ))}
        </select>

        <button
          type="button"
          onClick={resetCode}
          disabled={isReadOnly}
          aria-label="Reset to starter code"
          className="p-1.5 rounded-md hover:bg-[#F1EBDD] text-[#817568] hover:text-[#40352B] transition-colors disabled:opacity-40 disabled:cursor-not-allowed"
          title="Reset to starter code"
        >
          <RefreshCw className="h-4 w-4" />
        </button>

        <Button variant="outline" icon={Play} size="sm" onClick={handleRun} loading={consoleState === 'running'}>
          Run Code
        </Button>
        <Button icon={isReadOnly ? Lock : Send} size="sm" loading={submitting} disabled={isReadOnly} onClick={handleSubmit}>
          {isGraded ? 'Graded (Locked)' : isOverdue ? 'Past Due' : existingSubmission ? 'Resubmit' : 'Submit'}
        </Button>
      </div>

      {/* Submission / Lock Status Banner */}
      {(existingSubmission || isOverdue) && (
        <div className={`px-4 py-2 text-xs border-b flex flex-wrap items-center justify-between gap-2 shrink-0 ${
          isGraded
            ? 'bg-sage-50 border-sage-200 text-sage-800'
            : isOverdue
              ? 'bg-rose-50 border-rose-200 text-rose-800'
              : 'bg-walnut-50 border-walnut-200 text-[#40352B]'
        }`}>
          <div className="flex items-center gap-2">
            {isReadOnly ? <Lock className="h-3.5 w-3.5 shrink-0" /> : <CheckCircle2 className="h-3.5 w-3.5 shrink-0 text-[#A87950]" />}
            <span>
              {isGraded
                ? `Graded: ${existingSubmission.marks}/${assignment.maxScore ?? 100}${existingSubmission.feedback ? ` — "${existingSubmission.feedback}"` : ''}. Read-only.`
                : isOverdue
                  ? 'Due date has passed. Submission is locked (read-only).'
                  : `Submitted on ${formatDateTime(existingSubmission.submitAt)}. You can still update and resubmit until the deadline.`}
            </span>
          </div>
          {assignment.dueDate && (
            <span className="font-mono text-[11px] opacity-80">Due {formatDateTime(assignment.dueDate)}</span>
          )}
        </div>
      )}

      {/* Main Layout */}
      <div className="flex-1 flex flex-col md:flex-row overflow-hidden">
        {/* Left — Problem */}
        <div className={`flex flex-col bg-[#FFFEFA] border-b md:border-b-0 md:border-r border-[#E5DCCB] transition-all duration-200 ${descOpen ? 'h-48 md:h-auto md:w-80 xl:w-96' : 'h-10 md:h-auto md:w-10'}`}>
          <button type="button" onClick={() => setDescOpen(!descOpen)}
            aria-label={descOpen ? 'Collapse problem panel' : 'Expand problem panel'}
            className="flex items-center gap-2 px-3 py-2.5 border-b border-[#E5DCCB] hover:bg-[#F7F4EC] transition-colors text-sm text-[#40352B] shrink-0">
            <BookOpen className="h-4 w-4 shrink-0 text-[#A87950]" />
            {descOpen && <span className="font-medium">Problem</span>}
            <ChevronRight className={`h-3.5 w-3.5 ml-auto shrink-0 transition-transform ${descOpen ? 'rotate-180' : ''}`} />
          </button>
          {descOpen && (
            <div className="flex-1 overflow-y-auto p-4">
              <div className="flex items-center gap-3 mb-4 flex-wrap">
                <span className="text-xs text-[#817568]">Max:</span>
                <span className="code-chip font-semibold">{assignment.maxScore} pts</span>
                {currentLang && <span className="code-chip">{currentLang.icon} {currentLang.name}</span>}
              </div>
              <div className="prose-sm text-sm text-[#40352B] leading-relaxed whitespace-pre-wrap">
                {assignment.description}
              </div>
            </div>
          )}
        </div>

        {/* Center — Editor + Console */}
        <div className="flex-1 flex flex-col overflow-hidden min-w-0 bg-[#FFFEFA]">
          <div className="flex-1" style={{ minHeight: 0 }}>
            <Editor
              height="100%"
              language={monacoLanguageMap[currentLang?.name?.toLowerCase()] || 'plaintext'}
              value={code}
              onChange={val => { if (!isReadOnly) setCode(val || '') }}
              theme="vs"
              options={{
                readOnly: isReadOnly,
                fontSize: 14,
                fontFamily: '"JetBrains Mono", monospace',
                fontLigatures: true,
                minimap: { enabled: false },
                scrollBeyondLastLine: false,
                padding: { top: 16 },
                lineNumbers: 'on',
                renderLineHighlight: 'all',
                tabSize: 4,
                automaticLayout: true,
                scrollbar: { verticalScrollbarSize: 6 },
                wordWrap: 'on',
                bracketPairColorization: { enabled: true },
              }}
              onMount={editor => { editorRef.current = editor }}
            />
          </div>

          {/* Console */}
          <div className={`border-t border-[#E5DCCB] bg-[#F7F4EC] flex flex-col transition-all duration-200 ${consoleOpen ? 'h-52' : 'h-10'}`}>
            <div className="flex items-center gap-3 px-4 py-2 border-b border-[#E5DCCB] bg-[#F1EBDD] shrink-0">
              <button type="button" onClick={() => setConsoleOpen(!consoleOpen)}
                aria-label={consoleOpen ? 'Collapse console' : 'Expand console'}
                className="flex items-center gap-2 text-[#40352B] hover:text-[#A87950] transition-colors">
                <Terminal className="h-4 w-4 text-[#A87950]" />
                <span className="text-xs font-medium font-mono">Console</span>
                <ChevronDown className={`h-3.5 w-3.5 transition-transform ${consoleOpen ? '' : '-rotate-90'}`} />
              </button>

              {consoleOpen && (
                <>
                  <div className="flex gap-1 ml-2">
                    {['output', 'input'].map(t => (
                      <button key={t} type="button" onClick={() => setActiveConsoleTab(t)}
                        className={`px-3 py-0.5 rounded text-xs font-medium capitalize transition-colors ${
                          activeConsoleTab === t ? 'bg-[#FFFEFA] text-[#40352B] border border-[#E5DCCB] shadow-paper' : 'text-[#817568] hover:text-[#40352B]'
                        }`}>{t}</button>
                    ))}
                  </div>
                  <div className="ml-auto flex items-center gap-2.5">
                    {executionMs != null && consoleState !== 'running' && (
                      <span className="text-[11px] font-mono text-[#817568]">{executionMs}ms</span>
                    )}
                    {memoryKb != null && consoleState !== 'running' && (
                      <span className="text-[11px] font-mono text-[#817568]">{memoryKb} KB</span>
                    )}
                    {consoleState === 'running'  && <div className="flex items-center gap-1.5 text-amber-600 text-xs"><Loader2 className="h-3 w-3 animate-spin" /><span>Running...</span></div>}
                    {consoleState === 'success'  && <div className="flex items-center gap-1.5 text-sage-700 text-xs"><CheckCircle2 className="h-3 w-3" /><span>Completed</span></div>}
                    {consoleState === 'executed' && <div className="flex items-center gap-1.5 text-[#40352B] text-xs"><Terminal className="h-3 w-3 text-[#A87950]" /><span>Executed (exit code n/a)</span></div>}
                    {consoleState === 'compilation_error' && <div className="flex items-center gap-1.5 text-rose-600 text-xs"><AlertCircle className="h-3 w-3" /><span>Compilation Error</span></div>}
                    {consoleState === 'runtime_error'     && <div className="flex items-center gap-1.5 text-rose-600 text-xs"><AlertCircle className="h-3 w-3" /><span>Runtime Error</span></div>}
                    {consoleState === 'timeout'           && <div className="flex items-center gap-1.5 text-amber-700 text-xs"><Clock className="h-3 w-3" /><span>Timed Out</span></div>}
                    {consoleState === 'provider_error'    && <div className="flex items-center gap-1.5 text-amber-700 text-xs"><AlertCircle className="h-3 w-3" /><span>Execution Unavailable (503)</span></div>}
                    {consoleState === 'error'             && <div className="flex items-center gap-1.5 text-rose-600 text-xs"><AlertCircle className="h-3 w-3" /><span>Error</span></div>}
                  </div>
                </>
              )}
            </div>

            {consoleOpen && (
              <div className="flex-1 overflow-auto p-4 bg-[#FFFEFA]">
                {activeConsoleTab === 'output' ? (
                  <div>
                    {output && (
                      <pre className={`font-mono text-xs leading-relaxed whitespace-pre-wrap mb-2 ${consoleState === 'success' ? 'text-sage-700' : 'text-[#40352B]'}`}>{output}</pre>
                    )}
                    {stderr && (
                      <pre className="font-mono text-xs leading-relaxed whitespace-pre-wrap text-rose-600 mb-2">{stderr}</pre>
                    )}
                    {diagnostics && (
                      <pre className="font-mono text-xs leading-relaxed whitespace-pre-wrap text-amber-700 bg-amber-50 border border-amber-200 rounded p-2">{diagnostics}</pre>
                    )}
                    {!output && !stderr && !diagnostics && (
                      <pre className="font-mono text-xs leading-relaxed whitespace-pre-wrap text-[#817568]">
                        {consoleState === 'success' || consoleState === 'executed'
                          ? '// Program finished with no output.'
                          : CONSOLE_PLACEHOLDER}
                      </pre>
                    )}
                  </div>
                ) : (
                  <div className="space-y-2">
                    <p className="text-xs text-[#817568] font-mono">Custom stdin (optional) — sent as POST /submissions/run stdin:</p>
                    <textarea value={customInput} onChange={e => setCustomInput(e.target.value)}
                      placeholder={"5 6\n0 1\n0 2\n..."}
                      className="w-full h-24 bg-[#F7F4EC] border border-[#E5DCCB] rounded-lg p-3 font-mono text-xs text-[#40352B] placeholder-[#817568]/70 focus:outline-none focus:ring-2 focus:ring-[#A87950]/20 focus:border-[#A87950] resize-none" />
                  </div>
                )}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  )
}
