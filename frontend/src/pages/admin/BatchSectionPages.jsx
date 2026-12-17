import { useState } from 'react'
import { Plus, Pencil, Trash2, Layers } from 'lucide-react'
import Button from '../../components/ui/Button'
import { Card } from '../../components/ui/index.jsx'
import DataTable from '../../components/ui/DataTable'
import Modal from '../../components/ui/Modal'
import ErrorState from '../../components/ui/ErrorState'
import { Input } from '../../components/forms'
import { useToast } from '../../components/ui/useToast'
import { formatDate } from '../../utils'
import { useFetch, useMutation } from '../../hooks'
import { batchService } from '../../services'
import Skeleton from '../../components/ui/Skeleton'

const BATCHES_PAGE_SIZE = 20

// ─── Dean College-Scoped Batches Page ─────────────────────────────────────────
export function BatchesPage() {
  const toast = useToast()
  const [modal, setModal]   = useState({ open: false, mode: 'create', item: null })
  const [form, setForm]     = useState({ name: '', year: new Date().getFullYear(), startDate: '' })
  const [fieldErrors, setFieldErrors] = useState({})
  const [page, setPage]     = useState(0)
  const [deleteId, setDeleteId] = useState(null)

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
    } catch (e) {
      toast(e?.response?.data?.message || e.message || 'Operation failed', 'error')
    }
  }

  const handleDelete = async (id) => {
    try {
      await deleteBatch(id)
      toast('Batch deleted', 'info')
      setDeleteId(null)
      refetch()
    } catch (e) {
      toast(e?.response?.data?.message || e.message || 'Cannot delete: batch has enrolled students or sections', 'error')
    }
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
        <p className="text-sm text-[#817568]">Delete this batch? This will fail if students or sections exist.</p>
      </Modal>
    </div>
  )
}
