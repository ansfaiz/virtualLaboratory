import { useState, useEffect, useCallback, useRef, useMemo } from 'react'
import { Plus, Pencil, Trash2, Layers, UsersRound, UserPlus, UserMinus, AlertCircle } from 'lucide-react'
import Button from '../../components/ui/Button'
import { Avatar, Badge, Card, EmptyState } from '../../components/ui/index.jsx'
import DataTable from '../../components/ui/DataTable'
import Modal from '../../components/ui/Modal'
import ErrorState from '../../components/ui/ErrorState'
import { Input, Select } from '../../components/forms'
import { useToast } from '../../components/ui/useToast'
import { formatDate } from '../../utils'
import { useFetch, useMutation } from '../../hooks'
import { batchService, sectionService, userService } from '../../services'
import Skeleton from '../../components/ui/Skeleton'

const BATCHES_PAGE_SIZE = 20

// ─── Batches Page ─────────────────────────────────────────────────────────────
export function BatchesPage() {
  const toast = useToast()
  const [modal, setModal]   = useState({ open: false, mode: 'create', item: null })
  const [form, setForm]     = useState({ name: '', year: new Date().getFullYear(), startDate: '' })
  const [fieldErrors, setFieldErrors] = useState({})
  const [page, setPage]     = useState(0)
  const [deleteId, setDeleteId] = useState(null)

  // GET /batches → List<BatchDTO> { id, name, year, startDate, sectionCount, studentCount, sectionIds[] }
  const { data: batches = [], loading, error, errorStatus, refetch } = useFetch(() => batchService.getAll().then(r => r.data))
  const batchList = Array.isArray(batches) ? batches : (batches?.content ?? [])
  const totalPages = Math.max(1, Math.ceil(batchList.length / BATCHES_PAGE_SIZE))
  const safePage = Math.min(page, totalPages - 1)
  const pagedBatches = batchList.slice(safePage * BATCHES_PAGE_SIZE, (safePage + 1) * BATCHES_PAGE_SIZE)

  const { mutate: createBatch, loading: creating } = useMutation(batchService.create)
  const { mutate: updateBatch, loading: updating } = useMutation((data) => batchService.update(modal.item?.id, data))
  const { mutate: deleteBatch, loading: deleting } = useMutation((id) => batchService.delete(id))

  const openCreate = () => {
    setForm({ name: '', year: new Date().getFullYear(), startDate: '' })
    setFieldErrors({})
    setModal({ open: true, mode: 'create', item: null })
  }
  const openEdit = (item) => {
    setForm({ name: item.name ?? '', year: item.year ?? new Date().getFullYear(), startDate: item.startDate ? item.startDate.split('T')[0] : '' })
    setFieldErrors({})
    setModal({ open: true, mode: 'edit', item })
  }

  const validateBatch = () => {
    const errs = {}
    if (!form.name || !form.name.trim()) errs.name = 'Batch name is required'
    const yearNum = Number(form.year)
    if (!form.year || !Number.isInteger(yearNum) || yearNum < 1900 || yearNum > 2100) {
      errs.year = 'Enter a valid 4-digit year'
    }
    if (modal.mode === 'create' && !form.startDate) {
      errs.startDate = 'Start date is required'
    }
    setFieldErrors(errs)
    return Object.keys(errs).length === 0
  }

  const handleSubmit = async () => {
    if (!validateBatch()) return
    try {
      if (modal.mode === 'create') {
        await createBatch({ name: form.name.trim(), year: Number(form.year), startDate: form.startDate })
        toast('Batch created', 'success')
      } else {
        await updateBatch({
          name: form.name.trim(),
          year: Number(form.year),
          ...(form.startDate ? { startDate: form.startDate } : {}),
        })
        toast('Batch updated', 'success')
      }
      setModal({ open: false, mode: 'create', item: null })
      refetch()
    } catch (e) { toast(e.message, 'error') }
  }

  const handleDelete = async (id) => {
    try {
      await deleteBatch(id)
      toast('Batch deleted', 'info')
      setDeleteId(null)
      refetch()
    } catch (e) { toast(e.message || 'Cannot delete: batch still has enrolled students', 'error') }
  }

  const columns = [
    { key: 'name',         label: 'Batch Name', sortable: true, render: val => <span className="font-semibold font-mono text-[#A87950]">{val}</span> },
    { key: 'year',         label: 'Year',       sortable: true },
    { key: 'studentCount', label: 'Students',   sortable: true, render: val => <span className="font-mono">{val ?? 0}</span> },
    { key: 'sectionCount', label: 'Sections',   sortable: true, render: val => <span className="font-mono">{val ?? 0}</span> },
    { key: 'startDate',    label: 'Start Date', render: val => val ? formatDate(val) : '—' },
    { key: 'actions', label: '',
      render: (_, row) => (
        <div className="flex gap-1 justify-end">
          <button type="button" aria-label={`Edit ${row.name}`} onClick={() => openEdit(row)} className="p-1.5 rounded-md hover:bg-[#F1EBDD] text-[#817568] hover:text-[#A87950] transition-colors"><Pencil className="h-3.5 w-3.5" /></button>
          <button type="button" aria-label={`Delete ${row.name}`} onClick={() => setDeleteId(row.id)} className="p-1.5 rounded-md hover:bg-rose-50 text-[#817568] hover:text-rose-500 transition-colors"><Trash2 className="h-3.5 w-3.5" /></button>
        </div>
      )
    },
  ]

  return (
    <div className="space-y-5 animate-slide-up">
      <div className="flex justify-end"><Button icon={Plus} onClick={openCreate}>New Batch</Button></div>
      {error ? (
        <ErrorState status={errorStatus} message={error} onRetry={refetch} />
      ) : (
        <Card>
          {loading ? <div className="p-4 space-y-3">{Array(4).fill(0).map((_, i) => <Skeleton key={i} className="h-12 rounded-lg" />)}</div>
            : <DataTable
                columns={columns}
                data={pagedBatches}
                emptyIcon={Layers}
                emptyTitle="No batches yet"
                pagination={{
                  page: safePage,
                  totalPages,
                  totalElements: batchList.length,
                  onPageChange: setPage,
                }}
              />
          }
        </Card>
      )}

      <Modal open={modal.open} onClose={() => setModal({ open: false, mode: 'create', item: null })}
        title={modal.mode === 'create' ? 'Create Batch' : 'Edit Batch'}
        footer={<>
          <Button variant="outline" onClick={() => setModal({ open: false, mode: 'create', item: null })}>Cancel</Button>
          <Button loading={creating || updating} onClick={handleSubmit}>{modal.mode === 'create' ? 'Create' : 'Save'}</Button>
        </>}
      >
        <div className="space-y-4">
          <Input
            label="Batch Name *"
            placeholder="2025-A"
            value={form.name}
            error={fieldErrors.name}
            onChange={e => { setForm(f => ({ ...f, name: e.target.value })); setFieldErrors(fe => ({ ...fe, name: undefined })) }}
          />
          <Input
            label="Year *"
            type="number"
            value={form.year}
            error={fieldErrors.year}
            onChange={e => { setForm(f => ({ ...f, year: e.target.value })); setFieldErrors(fe => ({ ...fe, year: undefined })) }}
          />
          <Input
            label={modal.mode === 'create' ? 'Start Date *' : 'Start Date'}
            type="date"
            value={form.startDate}
            error={fieldErrors.startDate}
            onChange={e => { setForm(f => ({ ...f, startDate: e.target.value })); setFieldErrors(fe => ({ ...fe, startDate: undefined })) }}
          />
        </div>
      </Modal>

      <Modal open={!!deleteId} onClose={() => setDeleteId(null)} title="Delete Batch" size="sm"
        footer={<>
          <Button variant="outline" onClick={() => setDeleteId(null)}>Cancel</Button>
          <Button variant="danger" loading={deleting} onClick={() => handleDelete(deleteId)}>Delete</Button>
        </>}
      >
        <p className="text-sm text-[#817568]">Delete this batch? This will fail if students are still enrolled.</p>
      </Modal>
    </div>
  )
}

// ─── Helpers ──────────────────────────────────────────────────────────────────
function getApiErrorMessage(err, fallback = 'Something went wrong') {
  return err?.response?.data?.message || err?.response?.data?.error || err?.message || fallback
}

async function fetchAllPages(fetchPage) {
  const firstRes = await fetchPage(0)
  const firstPage = firstRes?.data
  if (Array.isArray(firstPage)) return firstPage
  const items = [...(firstPage?.content ?? [])]
  const totalPages = firstPage?.totalPages ?? 1
  if (totalPages > 1) {
    const rest = await Promise.all(
      Array.from({ length: totalPages - 1 }, (_, i) => fetchPage(i + 1))
    )
    for (const res of rest) {
      items.push(...(res?.data?.content ?? []))
    }
  }
  return items
}

// ─── Manage Students Modal ────────────────────────────────────────────────────
function ManageStudentsModal({ section, batch, onClose, onEnrollmentChanged }) {
  const toast = useToast()
  const [roster, setRoster] = useState([])
  const [batchStudents, setBatchStudents] = useState([])
  const [otherSectionByStudentId, setOtherSectionByStudentId] = useState(() => new Map())
  const [selectedStudentId, setSelectedStudentId] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const [enrolling, setEnrolling] = useState(false)
  const [removingId, setRemovingId] = useState(null)
  const requestSeqRef = useRef(0)

  const loadEnrollmentData = useCallback(async () => {
    if (!section) return
    const reqId = ++requestSeqRef.current
    setLoading(true)
    setError(null)
    try {
      const [rosterRes, batchUsers, allSections] = await Promise.all([
        sectionService.getStudents(section.id),
        section.batchId != null
          ? fetchAllPages((page) => userService.getAll({ role: 'STUDENT', batchId: section.batchId, page, size: 200 }))
          : Promise.resolve([]),
        fetchAllPages((page) => sectionService.getAll({ page, size: 200 })),
      ])

      const otherSections = allSections.filter(s => s.id !== section.id && (s.studentCount ?? 0) > 0)
      const otherRosters = await Promise.all(
        otherSections.map(s =>
          sectionService.getStudents(s.id).then(res => ({
            section: s,
            students: Array.isArray(res.data) ? res.data : [],
          }))
        )
      )

      if (requestSeqRef.current !== reqId) return

      const otherMap = new Map()
      for (const { section: otherSec, students } of otherRosters) {
        for (const student of students) {
          otherMap.set(student.id, { id: otherSec.id, name: otherSec.name })
        }
      }

      const rosterList = Array.isArray(rosterRes.data) ? rosterRes.data : []
      const sameBatchStudents = batchUsers.filter(
        u => u.role === 'STUDENT' && u.batchId === section.batchId
      )

      setRoster(rosterList)
      setBatchStudents(sameBatchStudents)
      setOtherSectionByStudentId(otherMap)
      setSelectedStudentId('')
    } catch (err) {
      if (requestSeqRef.current !== reqId) return
      const message = getApiErrorMessage(err, 'Failed to load student roster')
      setError(message)
      toast(message, 'error')
    } finally {
      if (requestSeqRef.current === reqId) {
        setLoading(false)
      }
    }
  }, [section, toast])

  useEffect(() => {
    if (section) {
      loadEnrollmentData()
    } else {
      requestSeqRef.current += 1
      setRoster([])
      setBatchStudents([])
      setOtherSectionByStudentId(new Map())
      setSelectedStudentId('')
      setError(null)
      setLoading(false)
      setEnrolling(false)
      setRemovingId(null)
    }
  }, [section, loadEnrollmentData])

  const enrolledIds = new Set(roster.map(s => s.id))
  const eligibleStudents = batchStudents.filter(
    s => !enrolledIds.has(s.id) && !otherSectionByStudentId.has(s.id)
  )
  const assignedElsewhereStudents = batchStudents.filter(
    s => !enrolledIds.has(s.id) && otherSectionByStudentId.has(s.id)
  )

  const isMutating = enrolling || removingId !== null

  const handleEnroll = async () => {
    if (!section || !selectedStudentId || isMutating) return
    const studentId = Number(selectedStudentId)
    const student = batchStudents.find(s => s.id === studentId)

    if (!student || student.role !== 'STUDENT' || student.batchId !== section.batchId) {
      toast('Only students belonging to this section’s batch can be enrolled.', 'error')
      return
    }
    if (enrolledIds.has(studentId)) {
      toast('Student is already enrolled in this section.', 'error')
      return
    }
    const existingSection = otherSectionByStudentId.get(studentId)
    if (existingSection) {
      toast(
        `${student.name} is already assigned to ${existingSection.name}. Remove them from that section first.`,
        'error'
      )
      return
    }

    setEnrolling(true)
    try {
      await sectionService.enrollStudent(section.id, studentId)
      toast(`${student.name} enrolled in ${section.name}`, 'success')
      await loadEnrollmentData()
      onEnrollmentChanged()
    } catch (err) {
      toast(getApiErrorMessage(err, 'Failed to enroll student'), 'error')
    } finally {
      setEnrolling(false)
    }
  }

  const handleRemove = async (student) => {
    if (!section || !student || isMutating) return
    setRemovingId(student.id)
    try {
      await sectionService.removeStudent(section.id, student.id)
      toast(`${student.name} removed from ${section.name}`, 'info')
      await loadEnrollmentData()
      onEnrollmentChanged()
    } catch (err) {
      toast(getApiErrorMessage(err, 'Failed to remove student'), 'error')
    } finally {
      setRemovingId(null)
    }
  }

  const batchLabel = batch
    ? `${batch.name} (${batch.year})`
    : section?.batchId != null
      ? `Batch #${section.batchId}`
      : 'No batch assigned'

  return (
    <Modal
      open={!!section}
      onClose={() => { if (!isMutating) onClose() }}
      title={`Manage Students — ${section?.name ?? ''}`}
      size="lg"
      footer={
        <Button variant="outline" disabled={isMutating} onClick={onClose}>
          Close
        </Button>
      }
    >
      <div className="space-y-5">
        {/* Section & Batch summary */}
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#E5DCCB] bg-[#F1EBDD]/70 px-4 py-3">
          <div className="space-y-0.5">
            <p className="text-xs font-medium uppercase tracking-wider text-[#817568]">
              Section
            </p>
            <p className="font-mono font-semibold text-[#A87950]">
              {section?.name}
            </p>
          </div>
          <div className="space-y-0.5">
            <p className="text-xs font-medium uppercase tracking-wider text-[#817568]">
              Associated Batch
            </p>
            <p className="text-sm font-medium text-[#40352B]">
              {batchLabel}
            </p>
          </div>
          <Badge variant="blue">
            {roster.length} {roster.length === 1 ? 'student' : 'students'} enrolled
          </Badge>
        </div>

        {/* Enroll Student */}
        <div className="rounded-xl border border-[#E5DCCB] p-4 space-y-3 bg-[#FFFEFA]">
          <div className="flex flex-col sm:flex-row sm:items-end gap-3">
            <Select
              label="Enroll Eligible Student"
              wrapperClassName="flex-1"
              value={selectedStudentId}
              disabled={loading || isMutating || section?.batchId == null}
              onChange={e => setSelectedStudentId(e.target.value)}
            >
              <option value="">
                {loading
                  ? 'Loading eligible students...'
                  : eligibleStudents.length > 0
                    ? '— Select student from this batch —'
                    : '— No eligible students available —'}
              </option>
              {eligibleStudents.map(student => (
                <option key={student.id} value={student.id}>
                  {student.name} ({student.email})
                </option>
              ))}
              {assignedElsewhereStudents.map(student => {
                const otherSec = otherSectionByStudentId.get(student.id)
                return (
                  <option key={student.id} value={student.id} disabled>
                    {student.name} ({student.email}) — Enrolled in {otherSec?.name ?? 'another section'}
                  </option>
                )
              })}
            </Select>
            <Button
              icon={UserPlus}
              loading={enrolling}
              disabled={!selectedStudentId || loading || isMutating || section?.batchId == null}
              onClick={handleEnroll}
            >
              Enroll Student
            </Button>
          </div>

          {section?.batchId == null && (
            <p className="text-xs text-amber-600">
              This section does not have an associated batch. Assign a batch before enrolling students.
            </p>
          )}

          {!loading && section?.batchId != null && eligibleStudents.length === 0 && assignedElsewhereStudents.length === 0 && (
            <p className="text-xs text-[#817568]">
              No unassigned students found in this batch.
            </p>
          )}

          {!loading && assignedElsewhereStudents.length > 0 && (
            <div className="flex items-start gap-2 rounded-lg bg-amber-50 border border-amber-200 px-3 py-2 text-xs text-amber-800">
              <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
              <p>
                {assignedElsewhereStudents.length}{' '}
                {assignedElsewhereStudents.length === 1 ? 'student in this batch is' : 'students in this batch are'}{' '}
                already assigned to another section. Each student can only belong to one section at a time — remove them from their current section before enrolling them here.
              </p>
            </div>
          )}
        </div>

        {/* Enrolled Roster */}
        <div className="space-y-2.5">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-semibold text-[#40352B]">
              Currently Enrolled Students
            </h3>
            {loading && roster.length > 0 && (
              <span className="text-xs text-[#817568]">Refreshing...</span>
            )}
          </div>

          {loading && roster.length === 0 ? (
            <div className="space-y-2">
              {Array(3).fill(0).map((_, i) => (
                <Skeleton key={i} className="h-14 rounded-xl" />
              ))}
            </div>
          ) : error ? (
            <div className="rounded-xl border border-rose-200 bg-rose-50 p-4 flex items-center justify-between gap-3">
              <p className="text-sm text-rose-700">{error}</p>
              <Button variant="outline" size="xs" onClick={loadEnrollmentData}>
                Retry
              </Button>
            </div>
          ) : roster.length === 0 ? (
            <div className="rounded-xl border border-[#E5DCCB]">
              <EmptyState
                icon={UsersRound}
                title="No students enrolled yet"
                description="Select an eligible student from this batch above to enroll them."
              />
            </div>
          ) : (
            <div className="divide-y divide-[#E5DCCB]/70 rounded-xl border border-[#E5DCCB] max-h-72 overflow-y-auto bg-[#FFFEFA]">
              {roster.map(student => (
                <div
                  key={student.id}
                  className="flex items-center justify-between gap-3 px-4 py-3 hover:bg-[#F7F4EC] transition-colors"
                >
                  <div className="flex items-center gap-3 min-w-0">
                    <Avatar name={student.name} size="sm" />
                    <div className="min-w-0">
                      <div className="flex items-center gap-2">
                        <p className="text-sm font-medium text-[#40352B] truncate">
                          {student.name}
                        </p>
                        {student.active === false && (
                          <Badge variant="default">Inactive</Badge>
                        )}
                      </div>
                      <p className="text-xs text-[#817568] truncate">
                        {student.email}
                      </p>
                    </div>
                  </div>
                  <Button
                    variant="outline"
                    size="xs"
                    icon={UserMinus}
                    loading={removingId === student.id}
                    disabled={isMutating || loading}
                    onClick={() => handleRemove(student)}
                    className="shrink-0 text-rose-600 hover:bg-rose-50 border-rose-200"
                  >
                    Remove
                  </Button>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </Modal>
  )
}

// ─── Sections Page ────────────────────────────────────────────────────────────
export function SectionsPage() {
  const toast = useToast()
  const [page, setPage]     = useState(0)
  const [modal, setModal]   = useState({ open: false, mode: 'create', item: null })
  const [form, setForm]     = useState({ name: '', batchId: '', teacherId: '' })
  const [fieldErrors, setFieldErrors] = useState({})
  const [deleteId, setDeleteId] = useState(null)
  const [manageSection, setManageSection] = useState(null)

  // GET /sections → Page<SectionDTO> { id, name, batchId, teacherId, studentCount, students[] }
  const { data: sectionsPage, loading, error, errorStatus, refetch } = useFetch(
    () => sectionService.getAll({ page, size: 20 }).then(r => r.data),
    [page]
  )
  const sections = sectionsPage?.content ?? []

  // GET /batches for the batch selector & name resolution
  const { data: batchesData = [] } = useFetch(() => batchService.getAll().then(r => r.data))
  const batches = useMemo(
    () => (Array.isArray(batchesData) ? batchesData : (batchesData?.content ?? [])),
    [batchesData]
  )
  // GET /users?role=TEACHER for the teacher selector & name resolution
  const { data: teachersPage } = useFetch(() => userService.getAll({ role: 'TEACHER', size: 200 }).then(r => r.data))
  const teachers = useMemo(() => teachersPage?.content ?? [], [teachersPage])

  const batchNameById = useMemo(() => {
    const map = new Map()
    for (const b of batches) map.set(b.id, b.name)
    return map
  }, [batches])

  const teacherNameById = useMemo(() => {
    const map = new Map()
    for (const t of teachers) map.set(t.id, t.name)
    return map
  }, [teachers])

  const { mutate: createSection, loading: creating } = useMutation(sectionService.create)
  const { mutate: updateSection, loading: updating } = useMutation((data) => sectionService.update(modal.item?.id, data))
  const { mutate: deleteSection, loading: deleting } = useMutation((id) => sectionService.delete(id))

  const openCreate = () => {
    setForm({ name: '', batchId: batches[0]?.id ?? '', teacherId: '' })
    setFieldErrors({})
    setModal({ open: true, mode: 'create', item: null })
  }
  const openEdit = (item) => {
    setForm({ name: item.name ?? '', batchId: item.batchId ?? '', teacherId: item.teacherId ?? '' })
    setFieldErrors({})
    setModal({ open: true, mode: 'edit', item })
  }

  const validateSection = () => {
    const errs = {}
    if (!form.name || !form.name.trim()) errs.name = 'Section name is required'
    if (modal.mode === 'create' && !form.batchId) errs.batchId = 'Select a batch'
    if (!form.teacherId) errs.teacherId = 'Select a teacher'
    setFieldErrors(errs)
    return Object.keys(errs).length === 0
  }

  const handleSubmit = async () => {
    if (!validateSection()) return
    try {
      if (modal.mode === 'create') {
        await createSection({ name: form.name.trim(), batchId: Number(form.batchId), teacherId: Number(form.teacherId) })
        toast('Section created', 'success')
      } else {
        await updateSection({ name: form.name.trim(), teacherId: Number(form.teacherId) })
        toast('Section updated', 'success')
      }
      setModal({ open: false, mode: 'create', item: null })
      refetch()
    } catch (e) { toast(e.message, 'error') }
  }

  const handleDelete = async (id) => {
    try {
      await deleteSection(id)
      toast('Section deleted', 'info')
      setDeleteId(null)
      refetch()
    } catch (e) { toast(e.message, 'error') }
  }

  const columns = [
    { key: 'name',         label: 'Section',  sortable: true, render: val => <span className="font-semibold font-mono text-[#A87950]">{val}</span> },
    { key: 'batchId',      label: 'Batch',    render: val => <span className="text-sm text-[#40352B]">{val != null ? (batchNameById.get(val) ?? `#${val}`) : '—'}</span> },
    { key: 'teacherId',    label: 'Teacher',  render: val => <span className="text-sm text-[#40352B]">{val != null ? (teacherNameById.get(val) ?? `#${val}`) : '—'}</span> },
    { key: 'studentCount', label: 'Students', render: val => <span className="font-mono">{val ?? 0}</span> },
    { key: 'actions', label: '',
      render: (_, row) => (
        <div className="flex items-center gap-1 justify-end">
          <Button
            variant="outline"
            size="xs"
            icon={UserPlus}
            onClick={() => setManageSection(row)}
          >
            Manage Students
          </Button>
          <button type="button" aria-label={`Edit ${row.name}`} onClick={() => openEdit(row)} className="p-1.5 rounded-md hover:bg-[#F1EBDD] text-[#817568] hover:text-[#A87950] transition-colors"><Pencil className="h-3.5 w-3.5" /></button>
          <button type="button" aria-label={`Delete ${row.name}`} onClick={() => setDeleteId(row.id)} className="p-1.5 rounded-md hover:bg-rose-50 text-[#817568] hover:text-rose-500 transition-colors"><Trash2 className="h-3.5 w-3.5" /></button>
        </div>
      )
    },
  ]

  const managedBatch = manageSection ? batches.find(b => b.id === manageSection.batchId) : null

  return (
    <div className="space-y-5 animate-slide-up">
      <div className="flex justify-end"><Button icon={Plus} onClick={openCreate}>New Section</Button></div>
      {error ? (
        <ErrorState status={errorStatus} message={error} onRetry={refetch} />
      ) : (
        <Card>
          {loading ? <div className="p-4 space-y-3">{Array(3).fill(0).map((_, i) => <Skeleton key={i} className="h-12 rounded-lg" />)}</div>
            : <DataTable
                columns={columns}
                data={sections}
                emptyIcon={UsersRound}
                emptyTitle="No sections yet"
                pagination={{
                  page: sectionsPage?.number ?? page,
                  totalPages: sectionsPage?.totalPages ?? 1,
                  totalElements: sectionsPage?.totalElements,
                  onPageChange: setPage,
                }}
              />
          }
        </Card>
      )}

      <Modal open={modal.open} onClose={() => setModal({ open: false, mode: 'create', item: null })}
        title={modal.mode === 'create' ? 'Create Section' : 'Edit Section'}
        footer={<>
          <Button variant="outline" onClick={() => setModal({ open: false, mode: 'create', item: null })}>Cancel</Button>
          <Button loading={creating || updating} onClick={handleSubmit}>{modal.mode === 'create' ? 'Create' : 'Save'}</Button>
        </>}
      >
        <div className="space-y-4">
          <Input
            label="Section Name *"
            placeholder="CS301-A"
            value={form.name}
            error={fieldErrors.name}
            onChange={e => { setForm(f => ({ ...f, name: e.target.value })); setFieldErrors(fe => ({ ...fe, name: undefined })) }}
          />
          <Select
            label="Batch *"
            value={form.batchId}
            disabled={modal.mode === 'edit'}
            error={fieldErrors.batchId}
            onChange={e => { setForm(f => ({ ...f, batchId: e.target.value })); setFieldErrors(fe => ({ ...fe, batchId: undefined })) }}
          >
            <option value="">— Select batch —</option>
            {batches.map(b => <option key={b.id} value={b.id}>{b.name}</option>)}
          </Select>
          <Select
            label="Assign Teacher *"
            value={form.teacherId}
            error={fieldErrors.teacherId}
            onChange={e => { setForm(f => ({ ...f, teacherId: e.target.value })); setFieldErrors(fe => ({ ...fe, teacherId: undefined })) }}
          >
            <option value="">— Select teacher —</option>
            {teachers.map(t => <option key={t.id} value={t.id}>{t.name}</option>)}
          </Select>
        </div>
      </Modal>

      <Modal open={!!deleteId} onClose={() => setDeleteId(null)} title="Delete Section" size="sm"
        footer={<>
          <Button variant="outline" onClick={() => setDeleteId(null)}>Cancel</Button>
          <Button variant="danger" loading={deleting} onClick={() => handleDelete(deleteId)}>Delete</Button>
        </>}
      >
        <p className="text-sm text-[#817568]">Delete this section? Students will be unenrolled but their accounts are kept.</p>
      </Modal>

      <ManageStudentsModal
        section={manageSection}
        batch={managedBatch}
        onClose={() => setManageSection(null)}
        onEnrollmentChanged={refetch}
      />
    </div>
  )
}
