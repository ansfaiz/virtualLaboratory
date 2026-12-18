import { useState, useMemo } from 'react'
import { Building2, Plus, Pencil, Power, Trash2 } from 'lucide-react'
import Button from '../../components/ui/Button'
import { Card } from '../../components/ui/index.jsx'
import DataTable from '../../components/ui/DataTable'
import Modal from '../../components/ui/Modal'
import ErrorState from '../../components/ui/ErrorState'
import Skeleton from '../../components/ui/Skeleton'
import { Input, SearchInput } from '../../components/forms'
import { useToast } from '../../components/ui/useToast'
import { statusColor } from '../../utils'
import { useFetch, useMutation } from '../../hooks'
import { departmentService } from '../../services'

export default function DepartmentsPage() {
  const toast = useToast()
  const [search, setSearch] = useState('')
  const [formModal, setFormModal] = useState({ open: false, dept: null })
  const [form, setForm] = useState({ name: '', code: '' })
  const [fieldErrors, setFieldErrors] = useState({})
  const [deleteModal, setDeleteModal] = useState({ open: false, dept: null })
  const [togglingId, setTogglingId] = useState(null)

  const { data: departmentsData, loading, error, errorStatus, refetch } = useFetch(
    () => departmentService.list().then(r => r.data)
  )
  const departments = useMemo(
    () => (Array.isArray(departmentsData) ? departmentsData : []),
    [departmentsData]
  )

  const filtered = departments.filter(d =>
    (d.name ?? '').toLowerCase().includes(search.toLowerCase()) ||
    (d.code ?? '').toLowerCase().includes(search.toLowerCase())
  )

  const { mutate: saveDepartment, loading: saving } = useMutation((payload) =>
    formModal.dept
      ? departmentService.update(formModal.dept.id, payload)
      : departmentService.create(payload)
  )
  const { mutate: updateStatus } = useMutation(({ id, active }) =>
    departmentService.updateStatus(id, active)
  )
  const { mutate: deleteDepartment, loading: deleting } = useMutation((id) =>
    departmentService.delete(id)
  )

  const openCreate = () => {
    setForm({ name: '', code: '' })
    setFieldErrors({})
    setFormModal({ open: true, dept: null })
  }

  const openEdit = (dept) => {
    setForm({ name: dept.name ?? '', code: dept.code ?? '' })
    setFieldErrors({})
    setFormModal({ open: true, dept })
  }

  const handleSave = async () => {
    const errs = {}
    if (!form.name.trim()) errs.name = 'Department name is required'
    if (!form.code.trim()) errs.code = 'Department code is required'
    setFieldErrors(errs)
    if (Object.keys(errs).length > 0) return

    try {
      await saveDepartment({
        name: form.name.trim(),
        code: form.code.trim().toUpperCase(),
      })
      toast(formModal.dept ? 'Department updated' : 'Department created', 'success')
      setFormModal({ open: false, dept: null })
      refetch()
    } catch (e) {
      toast(e?.response?.data?.message || 'Could not save department', 'error')
    }
  }

  const handleToggleStatus = async (dept) => {
    setTogglingId(dept.id)
    try {
      const nextActive = !dept.active
      await updateStatus({ id: dept.id, active: nextActive })
      toast(`Department ${nextActive ? 'activated' : 'deactivated'}`, 'success')
      refetch()
    } catch (e) {
      toast(e?.response?.data?.message || 'Could not update department status', 'error')
    } finally {
      setTogglingId(null)
    }
  }

  const handleDelete = async () => {
    try {
      await deleteDepartment(deleteModal.dept.id)
      toast('Department deleted', 'info')
      setDeleteModal({ open: false, dept: null })
      refetch()
    } catch (e) {
      toast(
        e?.response?.data?.message || 'Referenced departments cannot be deleted; deactivate instead',
        'error'
      )
    }
  }

  const columns = [
    {
      key: 'name',
      label: 'Department',
      sortable: true,
      render: (val, row) => (
        <div>
          <p className="font-medium text-[#40352B]">{val}</p>
          <p className="text-xs font-mono text-[#A87950]">{row.code}</p>
        </div>
      ),
    },
    {
      key: 'studentCount',
      label: 'Students',
      render: (val) => <span className="text-sm text-[#40352B]">{val ?? 0}</span>,
    },
    {
      key: 'teacherCount',
      label: 'Teachers',
      render: (val) => <span className="text-sm text-[#40352B]">{val ?? 0}</span>,
    },
    {
      key: 'active',
      label: 'Status',
      render: (val) => {
        const status = val ? 'ACTIVE' : 'INACTIVE'
        return (
          <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${statusColor[status]}`}>
            {status}
          </span>
        )
      },
    },
    {
      key: 'actions',
      label: '',
      render: (_, row) => {
        const hasRefs = (row.studentCount ?? 0) > 0 || (row.teacherCount ?? 0) > 0
        return (
          <div className="flex items-center gap-1 justify-end">
            <button
              type="button"
              disabled={togglingId === row.id}
              title={row.active ? 'Deactivate department' : 'Activate department'}
              aria-label={row.active ? `Deactivate ${row.name}` : `Activate ${row.name}`}
              onClick={(e) => { e.stopPropagation(); handleToggleStatus(row) }}
              className="p-1.5 rounded-md hover:bg-[#F1EBDD] text-[#817568] hover:text-[#40352B] transition-colors disabled:opacity-40"
            >
              <Power className="h-3.5 w-3.5" />
            </button>
            <button
              type="button"
              aria-label={`Edit ${row.name}`}
              onClick={(e) => { e.stopPropagation(); openEdit(row) }}
              className="p-1.5 rounded-md hover:bg-[#F1EBDD] text-[#817568] hover:text-[#A87950] transition-colors"
            >
              <Pencil className="h-3.5 w-3.5" />
            </button>
            <button
              type="button"
              title={hasRefs ? 'Referenced departments must be deactivated instead of deleted' : 'Delete department'}
              aria-label={`Delete ${row.name}`}
              onClick={(e) => { e.stopPropagation(); setDeleteModal({ open: true, dept: row }) }}
              className="p-1.5 rounded-md hover:bg-rose-50 text-[#817568] hover:text-rose-500 transition-colors"
            >
              <Trash2 className="h-3.5 w-3.5" />
            </button>
          </div>
        )
      },
    },
  ]

  return (
    <div className="space-y-5 animate-slide-up">
      <div className="flex items-center justify-between gap-3 flex-wrap">
        <p className="text-sm text-[#817568]">
          Active departments appear in public Student &amp; Teacher registration. Deactivate departments with existing records instead of deleting them.
        </p>
        <Button onClick={openCreate}>
          <Plus className="h-4 w-4 mr-1.5" />
          New Department
        </Button>
      </div>

      {error ? (
        <ErrorState status={errorStatus} message={error} onRetry={refetch} />
      ) : (
        <Card>
          <div className="p-4">
            <SearchInput
              value={search}
              onChange={setSearch}
              placeholder="Filter departments by name or code..."
            />
          </div>
          {loading ? (
            <div className="p-4 space-y-3">
              {Array(4).fill(0).map((_, i) => <Skeleton key={i} className="h-12 rounded-lg" />)}
            </div>
          ) : (
            <DataTable
              columns={columns}
              data={filtered}
              emptyIcon={Building2}
              emptyTitle="No departments created yet"
              emptyDescription="Create your first department (e.g., Computer Science — CSE) to enable public registration."
            />
          )}
        </Card>
      )}

      {/* Create / Edit Modal */}
      <Modal
        open={formModal.open}
        onClose={() => setFormModal({ open: false, dept: null })}
        title={formModal.dept ? 'Edit Department' : 'Create Department'}
        size="sm"
        footer={<>
          <Button variant="outline" onClick={() => setFormModal({ open: false, dept: null })}>Cancel</Button>
          <Button loading={saving} onClick={handleSave}>Save Department</Button>
        </>}
      >
        <div className="space-y-4">
          <Input
            label="Department Name"
            placeholder="e.g., Computer Science & Engineering"
            value={form.name}
            error={fieldErrors.name}
            onChange={(e) => { setForm(f => ({ ...f, name: e.target.value })); setFieldErrors(fe => ({ ...fe, name: '' })) }}
          />
          <Input
            label="Department Code"
            placeholder="e.g., CSE"
            value={form.code}
            error={fieldErrors.code}
            onChange={(e) => { setForm(f => ({ ...f, code: e.target.value.toUpperCase() })); setFieldErrors(fe => ({ ...fe, code: '' })) }}
            hint="Short uppercase code unique within your college."
          />
        </div>
      </Modal>

      {/* Delete Modal */}
      <Modal
        open={deleteModal.open}
        onClose={() => setDeleteModal({ open: false, dept: null })}
        title="Delete Department"
        size="sm"
        footer={<>
          <Button variant="outline" onClick={() => setDeleteModal({ open: false, dept: null })}>Cancel</Button>
          <Button variant="danger" loading={deleting} onClick={handleDelete}>Delete</Button>
        </>}
      >
        <p className="text-sm text-[#817568]">
          Delete <strong className="text-[#40352B]">{deleteModal.dept?.name}</strong> ({deleteModal.dept?.code})?
          If students or teachers belong to this department, deletion will be blocked and you should deactivate it instead.
        </p>
      </Modal>
    </div>
  )
}
