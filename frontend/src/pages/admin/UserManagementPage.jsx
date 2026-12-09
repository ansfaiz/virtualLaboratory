import { useState, useMemo } from 'react'
import { Plus, Pencil, Trash2, Users, Power } from 'lucide-react'
import Button from '../../components/ui/Button'
import { Avatar, Badge, Card } from '../../components/ui/index.jsx'
import DataTable from '../../components/ui/DataTable'
import Modal from '../../components/ui/Modal'
import ErrorState from '../../components/ui/ErrorState'
import { Input, Select, SearchInput } from '../../components/forms'
import { useToast } from '../../components/ui/useToast'
import { roleColor } from '../../utils'
import { useFetch, useMutation, useDebounce } from '../../hooks'
import { userService, batchService } from '../../services'
import { useAuth } from '../../context/useAuth'
import Skeleton from '../../components/ui/Skeleton'

const EMPTY_FORM = { name: '', email: '', password: '', role: 'STUDENT', batchId: '' }

export default function UserManagementPage() {
  const toast = useToast()
  const { user: currentUser } = useAuth()
  const [search, setSearch]         = useState('')
  const [filterRole, setFilterRole] = useState('ALL')
  const [page, setPage]             = useState(0)
  const [modal, setModal]           = useState({ open: false, mode: 'create', user: null })
  const [form, setForm]             = useState(EMPTY_FORM)
  const [fieldErrors, setFieldErrors] = useState({})
  const [deleteModal, setDeleteModal] = useState({ open: false, user: null })
  const [togglingId, setTogglingId]   = useState(null)
  const debouncedSearch = useDebounce(search, 400)

  // GET /users?role=&page=&size=20&sort=id,desc
  const params = { page, size: 20, sort: 'id,desc', ...(filterRole !== 'ALL' && { role: filterRole }) }
  const { data: usersPage, loading, error, errorStatus, refetch } = useFetch(
    () => userService.getAll(params).then(r => r.data),
    [page, filterRole]
  )

  // GET /batches → List<BatchDTO>
  const { data: batchesData } = useFetch(
    () => batchService.getAll().then(r => r.data)
  )
  const batches = useMemo(
    () => (Array.isArray(batchesData) ? batchesData : (batchesData?.content ?? [])),
    [batchesData]
  )
  const batchNameById = useMemo(() => {
    const map = new Map()
    for (const b of batches) map.set(b.id, b.name)
    return map
  }, [batches])

  const users = usersPage?.content ?? []
  const filtered = users.filter(u =>
    (u.name ?? '').toLowerCase().includes(debouncedSearch.toLowerCase()) ||
    (u.email ?? '').toLowerCase().includes(debouncedSearch.toLowerCase())
  )

  const { mutate: createAdminUser, loading: creating } = useMutation(userService.createAdmin)
  const { mutate: updateUser, loading: updating } = useMutation((data) => userService.update(modal.user?.id, data))
  const { mutate: deleteUser, loading: deleting } = useMutation((id) => userService.delete(id))
  const { mutate: updateStatus } = useMutation(({ id, active }) => userService.updateStatus(id, { active }))

  const openCreate = () => {
    setForm(EMPTY_FORM)
    setFieldErrors({})
    setModal({ open: true, mode: 'create', user: null })
  }
  const openEdit = (u) => {
    setForm({ name: u.name ?? '', email: u.email ?? '', password: '', role: u.role, batchId: u.batchId ?? '' })
    setFieldErrors({})
    setModal({ open: true, mode: 'edit', user: u })
  }

  const validateForm = () => {
    const errs = {}
    if (!form.name.trim()) errs.name = 'Full name is required'
    const email = form.email.trim()
    if (!email) errs.email = 'Email address is required'
    else if (!/^\S+@\S+\.\S+$/.test(email)) errs.email = 'Enter a valid email address'
    if (modal.mode === 'create') {
      if (!form.password) errs.password = 'Initial password is required'
      else if (form.password.length < 8) errs.password = 'Password must be at least 8 characters'
    }
    setFieldErrors(errs)
    return Object.keys(errs).length === 0
  }

  const handleSubmit = async () => {
    if (!validateForm()) return
    try {
      if (modal.mode === 'create') {
        await createAdminUser({
          name: form.name.trim(),
          email: form.email.trim(),
          password: form.password,
          role: form.role,
          ...(form.role === 'STUDENT' && form.batchId ? { batchId: Number(form.batchId) } : {}),
        })
        toast('User created successfully', 'success')
      } else {
        await updateUser({
          name: form.name.trim(),
          email: form.email.trim(),
          role: form.role,
          ...(form.role === 'STUDENT' && form.batchId ? { batchId: Number(form.batchId) } : {}),
        })
        toast('User updated successfully', 'success')
      }
      setModal({ open: false, mode: 'create', user: null })
      refetch()
    } catch (e) { toast(e.message, 'error') }
  }

  const handleToggleStatus = async (row) => {
    setTogglingId(row.id)
    try {
      await updateStatus({ id: row.id, active: row.active === false })
      toast(`User ${row.active === false ? 'activated' : 'deactivated'}`, 'success')
      refetch()
    } catch (e) {
      toast(e.message || 'Could not update status', 'error')
    } finally {
      setTogglingId(null)
    }
  }

  const handleDelete = async () => {
    try {
      await deleteUser(deleteModal.user.id)
      toast('User deleted', 'info')
      setDeleteModal({ open: false, user: null })
      refetch()
    } catch (e) { toast(e.message, 'error') }
  }

  const columns = [
    { key: 'name', label: 'User', sortable: true,
      render: (_, row) => (
        <div className="flex items-center gap-2.5">
          <Avatar name={row.name} size="sm" />
          <div>
            <p className="font-medium text-[#40352B]">{row.name}</p>
            <p className="text-xs text-[#817568]">{row.email}</p>
          </div>
        </div>
      )
    },
    { key: 'role', label: 'Role', sortable: true,
      render: (val) => <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${roleColor[val] || ''}`}>{val}</span>
    },
    { key: 'batchId', label: 'Batch',
      render: (val) => (
        <span className="text-sm text-[#817568]">
          {val != null ? (batchNameById.get(val) ?? `Batch #${val}`) : '—'}
        </span>
      )
    },
    { key: 'active', label: 'Status',
      render: (val) => (
        <Badge variant={val === false ? 'rose' : 'green'}>
          {val === false ? 'Inactive' : 'Active'}
        </Badge>
      )
    },
    { key: 'actions', label: '',
      render: (_, row) => {
        const isSelf = currentUser?.id != null && currentUser.id === row.id
        return (
          <div className="flex items-center gap-1 justify-end">
            <button
              type="button"
              disabled={isSelf || togglingId === row.id}
              title={isSelf ? 'Cannot deactivate your own account' : (row.active === false ? 'Activate user' : 'Deactivate user')}
              aria-label={row.active === false ? `Activate ${row.name}` : `Deactivate ${row.name}`}
              onClick={(e) => { e.stopPropagation(); handleToggleStatus(row) }}
              className="p-1.5 rounded-md hover:bg-[#F1EBDD] text-[#817568] hover:text-[#40352B] transition-colors disabled:opacity-40 disabled:cursor-not-allowed"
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
              disabled={isSelf}
              aria-label={`Delete ${row.name}`}
              onClick={(e) => { e.stopPropagation(); setDeleteModal({ open: true, user: row }) }}
              className="p-1.5 rounded-md hover:bg-rose-50 text-[#817568] hover:text-rose-500 transition-colors disabled:opacity-40 disabled:cursor-not-allowed"
            >
              <Trash2 className="h-3.5 w-3.5" />
            </button>
          </div>
        )
      }
    },
  ]

  return (
    <div className="space-y-5 animate-slide-up">
      <div className="flex items-center justify-between gap-3 flex-wrap">
        <p className="text-sm text-[#817568]">{usersPage?.totalElements ?? 0} total users</p>
        <Button icon={Plus} onClick={openCreate}>Add User</Button>
      </div>

      {error ? (
        <ErrorState status={errorStatus} message={error} onRetry={refetch} />
      ) : (
        <Card>
          <div className="p-4 flex flex-col sm:flex-row gap-3">
            <SearchInput value={search} onChange={setSearch} placeholder="Search by name or email..." className="flex-1" />
            <div className="flex flex-wrap gap-1.5">
              {['ALL', 'ADMIN', 'TEACHER', 'STUDENT'].map(r => (
                <button key={r} type="button" onClick={() => { setFilterRole(r); setPage(0) }}
                  className={`px-3 py-1.5 rounded-lg text-xs font-medium transition-colors ${
                    filterRole === r
                      ? 'bg-[#A87950] text-[#FFFEFA]'
                      : 'bg-[#F1EBDD] border border-[#E5DCCB] text-[#40352B] hover:bg-[#E5DCCB]/70'
                  }`}>{r}</button>
              ))}
            </div>
          </div>
          {loading
            ? <div className="p-4 space-y-3">{Array(5).fill(0).map((_, i) => <Skeleton key={i} className="h-12 rounded-lg" />)}</div>
            : <DataTable
                columns={columns}
                data={filtered}
                emptyIcon={Users}
                emptyTitle="No users found"
                emptyDescription="Try adjusting your search or filters"
                pagination={{
                  page: usersPage?.number ?? page,
                  totalPages: usersPage?.totalPages ?? 1,
                  totalElements: usersPage?.totalElements,
                  onPageChange: setPage,
                }}
              />
          }
        </Card>
      )}

      {/* Create / Edit Modal */}
      <Modal open={modal.open} onClose={() => setModal({ open: false, mode: 'create', user: null })}
        title={modal.mode === 'create' ? 'Add New User' : 'Edit User'}
        footer={<>
          <Button variant="outline" onClick={() => setModal({ open: false, mode: 'create', user: null })}>Cancel</Button>
          <Button loading={creating || updating} onClick={handleSubmit}>
            {modal.mode === 'create' ? 'Create User' : 'Save Changes'}
          </Button>
        </>}
      >
        <div className="space-y-4">
          <Input
            label="Full Name"
            placeholder="John Doe"
            value={form.name}
            error={fieldErrors.name}
            onChange={e => { setForm(f => ({ ...f, name: e.target.value })); setFieldErrors(fe => ({ ...fe, name: undefined })) }}
          />
          <Input
            label="Email Address"
            type="email"
            placeholder="user@university.edu"
            value={form.email}
            error={fieldErrors.email}
            onChange={e => { setForm(f => ({ ...f, email: e.target.value })); setFieldErrors(fe => ({ ...fe, email: undefined })) }}
          />
          {modal.mode === 'create' && (
            <Input
              label="Initial Password"
              type="password"
              placeholder="Min. 8 characters"
              value={form.password}
              error={fieldErrors.password}
              onChange={e => { setForm(f => ({ ...f, password: e.target.value })); setFieldErrors(fe => ({ ...fe, password: undefined })) }}
            />
          )}
          <Select label="Role" value={form.role} onChange={e => setForm(f => ({ ...f, role: e.target.value }))}>
            <option value="STUDENT">Student</option>
            <option value="TEACHER">Teacher</option>
            <option value="ADMIN">Admin</option>
          </Select>
          {form.role === 'STUDENT' && (
            <Select
              label="Batch (optional)"
              value={form.batchId}
              onChange={e => setForm(f => ({ ...f, batchId: e.target.value }))}
            >
              <option value="">— No batch —</option>
              {batches.map(b => (
                <option key={b.id} value={b.id}>{b.name} ({b.year})</option>
              ))}
            </Select>
          )}
        </div>
      </Modal>

      {/* Delete Confirm Modal */}
      <Modal open={deleteModal.open} onClose={() => setDeleteModal({ open: false, user: null })}
        title="Delete User" size="sm"
        footer={<>
          <Button variant="outline" onClick={() => setDeleteModal({ open: false, user: null })}>Cancel</Button>
          <Button variant="danger" loading={deleting} onClick={handleDelete}>Delete</Button>
        </>}
      >
        <p className="text-sm text-[#817568]">
          Are you sure you want to delete <strong className="text-[#40352B]">{deleteModal.user?.name}</strong>? This action cannot be undone.
        </p>
      </Modal>
    </div>
  )
}
