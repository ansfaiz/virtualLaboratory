import { useState, useEffect } from 'react'
import { Eye, Send, ChevronLeft, Save } from 'lucide-react'
import Button from '../../components/ui/Button'
import { Card, CardHeader, CardBody } from '../../components/ui/index.jsx'
import ErrorState from '../../components/ui/ErrorState'
import { Input, Textarea, Select } from '../../components/forms'
import { useToast } from '../../components/ui/useToast'
import { useFetch, useMutation } from '../../hooks'
import { languageService, sectionService, assignmentService } from '../../services'
import Skeleton from '../../components/ui/Skeleton'
import { useNavigate, useParams, Link } from 'react-router-dom'

const EMPTY_FORM = {
  title: '', description: '', languageId: '', maxScore: 100,
  dueDate: '', sectionIds: [], starterCode: '',
}

function toLocalDatetimeInputValue(isoString) {
  if (!isoString) return ''
  const date = new Date(isoString)
  if (Number.isNaN(date.getTime())) return ''
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function fromLocalDatetimeInputValue(localVal) {
  if (!localVal) return undefined
  const date = new Date(localVal)
  return Number.isNaN(date.getTime()) ? undefined : date.toISOString()
}

export default function CreateAssignmentPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const toast = useToast()
  const isEdit = !!id

  const [form, setForm] = useState(EMPTY_FORM)
  const [activeTab, setActiveTab] = useState('details')

  const { data: languages = [], error: langError } = useFetch(
    () => languageService.getAll().then(r => r.data)
  )

  const { data: sectionsPage, error: sectError } = useFetch(
    () => sectionService.getAll({ page: 0, size: 100 }).then(r => r.data)
  )
  const sections = sectionsPage?.content ?? []

  const { data: existing, loading: loadingExisting, error: existingError, errorStatus: existingErrorStatus, refetch: refetchExisting } = useFetch(
    () => isEdit ? assignmentService.getById(id).then(r => r.data) : Promise.resolve(null),
    [id]
  )

  const isPublishedEdit = isEdit && existing?.status === 'PUBLISHED'

  useEffect(() => {
    if (existing) {
      setForm({
        title: existing.title ?? '',
        description: existing.description ?? '',
        languageId: existing.languageId ?? '',
        maxScore: existing.maxScore ?? 100,
        dueDate: toLocalDatetimeInputValue(existing.dueDate),
        sectionIds: existing.sectionIds ?? [],
        starterCode: existing.starterCode ?? '',
      })
    }
  }, [existing])

  const set = (key, val) => setForm(f => ({ ...f, [key]: val }))

  const toggleSection = (sId) => {
    if (isPublishedEdit) return
    const n = Number(sId)
    set('sectionIds', form.sectionIds.includes(n)
      ? form.sectionIds.filter(x => x !== n)
      : [...form.sectionIds, n]
    )
  }

  const buildPayload = () => {
    const dueDateIso = fromLocalDatetimeInputValue(form.dueDate)
    if (isPublishedEdit) {
      return {
        title: form.title.trim(),
        description: form.description.trim(),
        starterCode: form.starterCode ?? '',
        dueDate: dueDateIso,
        maxScore: Number(form.maxScore),
      }
    }
    return {
      title: form.title.trim(),
      description: form.description.trim(),
      starterCode: form.starterCode || undefined,
      languageId: form.languageId ? Number(form.languageId) : undefined,
      sectionIds: form.sectionIds,
      dueDate: dueDateIso,
      maxScore: Number(form.maxScore),
    }
  }

  const { mutate: createAssignment, loading: creating } = useMutation(assignmentService.create)
  const { mutate: updateAssignment, loading: updating } = useMutation(
    (data) => assignmentService.update(id, data)
  )
  const { mutate: publishAssignment, loading: publishing } = useMutation(
    () => assignmentService.publish(id)
  )

  const handleSave = async () => {
    if (!form.title.trim() || !form.description.trim()) {
      toast('Title and description are required', 'error'); return
    }
    if (!isEdit && (!form.languageId || form.sectionIds.length === 0 || !form.dueDate)) {
      toast('Language, at least one section, and due date are required', 'error'); return
    }
    try {
      if (isEdit) {
        await updateAssignment(buildPayload())
        toast(isPublishedEdit ? 'Changes saved' : 'Draft saved', 'success')
        if (isPublishedEdit) navigate('/teacher/assignments')
      } else {
        const created = await createAssignment(buildPayload())
        toast('Assignment saved as draft', 'success')
        navigate(`/teacher/assignments/${created.id}/edit`, { replace: true })
      }
    } catch (e) { toast(e.message || 'Failed to save', 'error') }
  }

  const handlePublish = async () => {
    if (!form.title.trim() || !form.description.trim()) {
      toast('Title and description are required', 'error'); return
    }
    if (!form.languageId || form.sectionIds.length === 0 || !form.dueDate) {
      toast('Language, at least one section, and due date are required before publishing', 'error'); return
    }
    try {
      if (!isEdit) {
        const created = await createAssignment(buildPayload())
        await assignmentService.publish(created.id)
      } else {
        await updateAssignment(buildPayload())
        await publishAssignment()
      }
      toast('Assignment published!', 'success')
      navigate('/teacher/assignments')
    } catch (e) { toast(e.message || 'Failed to publish', 'error') }
  }

  const tabs = ['details', 'code', 'sections']

  if (isEdit && loadingExisting) {
    return (
      <div className="max-w-4xl mx-auto space-y-4 pt-4">
        {Array(4).fill(0).map((_, i) => <Skeleton key={i} className="h-12 rounded-xl" />)}
      </div>
    )
  }

  if (isEdit && existingError) {
    return (
      <div className="max-w-4xl mx-auto pt-4">
        <ErrorState status={existingErrorStatus} message={existingError} onRetry={refetchExisting} />
      </div>
    )
  }

  return (
    <div className="max-w-4xl mx-auto animate-slide-up">
      {/* Header */}
      <div className="flex items-center justify-between mb-6 gap-4 flex-wrap">
        <div className="flex items-center gap-3">
          <Link to="/teacher/assignments"
            aria-label="Back to assignments"
            className="p-1.5 rounded-lg hover:bg-[#F1EBDD] text-[#817568] hover:text-[#40352B] transition-colors">
            <ChevronLeft className="h-5 w-5" />
          </Link>
          <p className="text-sm text-[#817568]">
            {isEdit ? `Editing assignment #${id}` : 'Create a new coding assignment'}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Button
            variant={isPublishedEdit ? 'primary' : 'outline'}
            onClick={handleSave}
            icon={isPublishedEdit ? Save : Eye}
            loading={creating || updating}
            disabled={publishing}
          >
            {isPublishedEdit ? 'Save Changes' : 'Save Draft'}
          </Button>
          {!isPublishedEdit && (
            <Button onClick={handlePublish} loading={publishing}
              icon={Send} disabled={creating || updating}>
              Publish
            </Button>
          )}
        </div>
      </div>

      {/* Tabs */}
      <div className="flex gap-1 bg-[#F1EBDD] border border-[#E5DCCB] p-1 rounded-xl mb-6 w-fit">
        {tabs.map(t => (
          <button key={t} type="button" onClick={() => setActiveTab(t)}
            className={`px-4 py-1.5 rounded-lg text-sm font-medium transition-all capitalize ${activeTab === t
                ? 'bg-[#FFFEFA] text-[#40352B] shadow-paper'
                : 'text-[#817568] hover:text-[#40352B]'
              }`}>
            {t === 'code' ? 'Starter Code' : t === 'sections' ? `Sections (${form.sectionIds.length})` : t}
          </button>
        ))}
      </div>

      {/* ── Details Tab ── */}
      {activeTab === 'details' && (
        <Card>
          <CardBody className="space-y-5">
            <Input label="Assignment Title *"
              placeholder="e.g. Implement a Binary Search Tree"
              value={form.title}
              onChange={e => set('title', e.target.value)} />
            <Textarea label="Problem Description *"
              placeholder="Describe the problem, constraints, and examples..."
              rows={6} value={form.description}
              onChange={e => set('description', e.target.value)} />
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <Select
                label="Programming Language"
                value={form.languageId}
                disabled={isPublishedEdit}
                hint={isPublishedEdit ? 'Language cannot be changed after publishing.' : undefined}
                onChange={e => set('languageId', e.target.value)}
              >
                <option value="">— Select language —</option>
                {langError && <option disabled>Failed to load languages</option>}
                {languages.filter(l => l.active !== false).map(l => (
                  <option key={l.id} value={l.id}>
                    {l.icon ? `${l.icon} ` : ''}{l.name} {l.version ? `(${l.version})` : ''}
                  </option>
                ))}
              </Select>
              <Input label="Max Score" type="number" min="1" max="1000"
                value={form.maxScore}
                onChange={e => set('maxScore', e.target.value)} />
            </div>
            <Input label="Due Date & Time" type="datetime-local"
              value={form.dueDate}
              onChange={e => set('dueDate', e.target.value)} />
          </CardBody>
        </Card>
      )}

      {/* ── Starter Code Tab ── */}
      {activeTab === 'code' && (
        <Card>
          <CardHeader>
            <h3 className="font-medium text-[#40352B]">Starter Code</h3>
            <p className="text-xs text-[#817568] mt-0.5">
              This code will be pre-filled in the student&apos;s editor
            </p>
          </CardHeader>
          <CardBody>
            <Textarea
              label="Starter Code Template"
              placeholder={`# Write starter code for students\ndef solution():\n    pass`}
              rows={16} value={form.starterCode}
              onChange={e => set('starterCode', e.target.value)}
              className="font-mono text-sm" />
          </CardBody>
        </Card>
      )}

      {/* ── Sections Tab ── */}
      {activeTab === 'sections' && (
        <Card>
          <CardHeader>
            <h3 className="font-medium text-[#40352B]">Assign to Sections</h3>
            <p className="text-xs text-[#817568] mt-0.5">
              {isPublishedEdit
                ? 'Assigned sections are locked once an assignment is published.'
                : 'Students in selected sections will see this assignment'}
            </p>
          </CardHeader>
          <CardBody>
            {sectError ? (
              <p className="text-sm text-rose-500 text-center py-4">
                Failed to load sections. Make sure you&apos;re logged in.
              </p>
            ) : sections.length === 0 ? (
              <p className="text-sm text-[#817568] text-center py-4">
                No sections available yet
              </p>
            ) : (
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                {sections.map(s => {
                  const selected = form.sectionIds.includes(s.id)
                  return (
                    <button key={s.id} type="button" disabled={isPublishedEdit} onClick={() => toggleSection(s.id)}
                      className={`flex items-center gap-3 p-4 rounded-xl border-2 transition-all text-left disabled:opacity-60 disabled:cursor-not-allowed ${selected
                          ? 'border-[#A87950] bg-walnut-50'
                          : 'border-[#E5DCCB] bg-[#FFFEFA] hover:border-walnut-300'
                        }`}>
                      <div className={`w-4 h-4 rounded flex items-center justify-center border ${selected ? 'bg-[#A87950] border-[#A87950]' : 'border-[#C9BEAD]'
                        }`}>
                        {selected && (
                          <svg className="w-3 h-3 text-[#FFFEFA]" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={3} d="M5 13l4 4L19 7" />
                          </svg>
                        )}
                      </div>
                      <div>
                        <p className="font-medium text-sm text-[#40352B]">{s.name}</p>
                        <p className="text-xs text-[#817568]">{s.studentCount ?? 0} students</p>
                      </div>
                    </button>
                  )
                })}
              </div>
            )}
          </CardBody>
        </Card>
      )}
    </div>
  )
}
