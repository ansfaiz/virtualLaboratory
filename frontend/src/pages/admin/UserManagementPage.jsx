import { useState } from 'react'
import { Plus, Pencil, Trash2, Users } from 'lucide-react'
import Button from '../../components/ui/Button'
import { Avatar, Card } from '../../components/ui/index.jsx'
import DataTable from '../../components/ui/DataTable'
import Modal from '../../components/ui/Modal'
import { Input, Select, SearchInput } from '../../components/forms'
import { useToast } from '../../components/ui/useToast'
import { roleColor } from '../../utils'
import { useFetch, useMutation, useDebounce } from '../../hooks'
import { userService } from '../../services'
import Skeleton from '../../components/ui/Skeleton'

const EMPTY_FORM = { name: '', email: '', password: '', role: 'STUDENT', batchId: '' }

export default function UserManagementPage() {
  const toast = useToast()
  const [search, setSearch]       = useState('')
  const [filterRole, setFilterRole] = useState('ALL')
  const [page, setPage]           = useState(0)
  const [modal, setModal]         = useState({ open: false, mode: 'create', user: null })
  const [form, setForm]           = useState(EMPTY_FORM)
  const [deleteModal, setDeleteModal] = useState({ open: false, user: null })
  const debouncedSearch = useDebounce(search, 400)

  // GET /users?role=&page=&size=20&sort=id,desc
  const params = { page, size: 20, sort: 'id,desc', ...(filterRole !== 'ALL' && { role: filterRole }) }
  const { data: usersPage, loading, refetch } = useFetch(
    () => userService.getAll(params).then(r => r.data),
    [page, filterRole]
  )
  const users = usersPage?.content ?? []
  const filtered = users.filter(u =>
    u.name.toLowerCase().includes(debouncedSearch.toLowerCase()) ||
    u.email.toLowerCase().includes(debouncedSearch.toLowerCase())
  )

  const { mutate: createUser, loading: creatingUser } = useMutation(userService.create)
  const { mutate: createAdminUser, loading: creatingAdmin } = useMutation(userService.createAdmin)
  const creating = creatingUser || creatingAdmin
  const { mutate: updateUser, loading: updating } = useMutation((data) => userService.update(modal.user?.id, data))
  const { mutate: deleteUser, loading: deleting } = useMutation((id) => userService.delete(id))

  const openCreate = () => { setForm(EMPTY_FORM); setModal({ open: true, mode: 'create', user: null }) }
  const openEdit   = (user) => {
    setForm({ name: user.name, email: user.email, password: '', role: user.role, batchId: user.batchId ?? '' })
    setModal({ open: true, mode: 'edit', user })
  }

  const handleSubmit = async () => {
    if (!form.name || !form.email) return
    try {
      if (modal.mode === 'create') {
        if (form.role === 'TEACHER' || form.role === 'ADMIN') {
          // POST /users/admin → UserDTO
          await createAdminUser({ name: form.name, email: form.email, password: form.password, role: form.role })
        } else {
          // POST /users → UserDTO
          await createUser({ name: form.name, email: form.email, password: form.password, role: form.role, ...(form.batchId && { batchId: Number(form.batchId) }) })
        }
        toast('User created successfully', 'success')
      } else {
        // PUT /users/:id → UserDTO
        await updateUser({ name: form.name, email: form.email, role: form.role, ...(form.batchId && { batchId: Number(form.batchId) }) })
        toast('User updated successfully', 'success')
      }
      setModal({ open: false, mode: 'create', user: null })
      refetch()
    } catch (e) { toast(e.message, 'error') }
  }

  const handleDelete = async () => {
    try {
      // DELETE /users/:id → 204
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
      render: (val) => <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${roleColor[val]}`}>{val}</span>
    },
    { key: 'batchId', label: 'Batch', render: (val) => <span className="text-sm text-[#817568]">{val ?? '—'}</span> },
    { key: 'actions', label: '',
      render: (_, row) => (
        <div className="flex items-center gap-1 justify-end">
          <button onClick={(e) => { e.stopPropagation(); openEdit(row) }}
            className="p-1.5 rounded-md hover:bg-[#F1EBDD] text-[#817568] hover:text-[#A87950] transition-colors">
            <Pencil className="h-3.5 w-3.5" />
          </button>
          <button onClick={(e) => { e.stopPropagation(); setDeleteModal({ open: true, user: row }) }}
            className="p-1.5 rounded-md hover:bg-rose-50 text-[#817568] hover:text-rose-500 transition-colors">
            <Trash2 className="h-3.5 w-3.5" />
          </button>
        </div>
      )
    },
  ]

  return (
    <div className="space-y-5 animate-slide-up">
      <div className="flex items-center justify-between gap-3 flex-wrap">
        <p className="text-sm text-[#817568]">{usersPage?.totalElements ?? 0} total users</p>
        <Button icon={Plus} onClick={openCreate}>Add User</Button>
      </div>

      <Card>
        <div className="p-4 flex flex-col sm:flex-row gap-3">
          <SearchInput value={search} onChange={setSearch} placeholder="Search by name or email..." className="flex-1" />
          <div className="flex flex-wrap gap-1.5">
            {['ALL', 'ADMIN', 'TEACHER', 'STUDENT', 'Coordinator', 'Deen'].map(r => (
              <button key={r} onClick={() => { setFilterRole(r); setPage(0) }}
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
          : <DataTable columns={columns} data={filtered} emptyIcon={Users} emptyTitle="No users found" emptyDescription="Try adjusting your search or filters" />
        }
      </Card>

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
          <Input label="Full Name" placeholder="John Doe" value={form.name} onChange={e => setForm(f => ({ ...f, name: e.target.value }))} />
          <Input label="Email Address" type="email" placeholder="user@university.edu" value={form.email} onChange={e => setForm(f => ({ ...f, email: e.target.value }))} />
          {modal.mode === 'create' && (
            <Input label="Initial Password" type="password" placeholder="••••••••" value={form.password} onChange={e => setForm(f => ({ ...f, password: e.target.value }))} />
          )}
          <Select label="Role" value={form.role} onChange={e => setForm(f => ({ ...f, role: e.target.value }))}>
            <option value="STUDENT">Student</option>
            <option value="TEACHER">Teacher</option>
            <option value="ADMIN">Admin</option>
            <option value="Coordinator">Coordinator</option>
            <option value="Deen">Deen</option>
          </Select>
          {form.role === 'STUDENT' && (
            <Input label="Batch ID (optional)" type="number" placeholder="e.g. 1" value={form.batchId} onChange={e => setForm(f => ({ ...f, batchId: e.target.value }))} />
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
