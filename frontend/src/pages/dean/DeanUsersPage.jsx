import { useState, useMemo } from 'react'
import { Pencil, Trash2, Users, Power, KeyRound } from 'lucide-react'
import Button from '../../components/ui/Button'
import { Avatar, Card } from '../../components/ui/index.jsx'
import DataTable from '../../components/ui/DataTable'
import Modal from '../../components/ui/Modal'
import ErrorState from '../../components/ui/ErrorState'
import { Input, SearchInput } from '../../components/forms'
import { useToast } from '../../components/ui/useToast'
import { roleColor, statusColor } from '../../utils'
import { useFetch, useMutation, useDebounce } from '../../hooks'
import { userService, batchService } from '../../services'
import { useAuth } from '../../context/useAuth'
import Skeleton from '../../components/ui/Skeleton'

export default function DeanUsersPage() {
  const toast = useToast()
  const { user: currentUser } = useAuth()
  const [search, setSearch]         = useState('')
  const [filterRole, setFilterRole] = useState('ALL')
  const [page, setPage]             = useState(0)
  const [editModal, setEditModal]   = useState({ open: false, user: null })
  const [editForm, setEditForm]     = useState({ name: '', email: '' })
  const [fieldErrors, setFieldErrors] = useState({})
  const [pwModal, setPwModal]       = useState({ open: false, user: null, newPassword: '', confirm: '' })
  const [deleteModal, setDeleteModal] = useState({ open: false, user: null })
  const [togglingId, setTogglingId]   = useState(null)
  const debouncedSearch = useDebounce(search, 400)

  const params = { page, size: 20, sort: 'id,desc', ...(filterRole !== 'ALL' && { role: filterRole }) }
  const { data: usersPage, loading, error, errorStatus, refetch } = useFetch(
    () => userService.getAll(params).then(r => r.data),
    [page, filterRole]
  )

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

  const { mutate: updateUser, loading: updating } = useMutation((data) => userService.update(editModal.user?.id, data))
  const { mutate: resetPassword, loading: resettingPw } = useMutation((data) => userService.resetPassword(pwModal.user?.id, data))
  const { mutate: deleteUser, loading: deleting } = useMutation((id) => userService.delete(id))
  const { mutate: updateStatus } = useMutation(({ id, active }) => userService.updateStatus(id, { active }))

  const openEdit = (u) => {
    setEditForm({ name: u.name ?? '', email: u.email ?? '' })
    setFieldErrors({})
    setEditModal({ open: true, user: u })
  }

  const openResetPw = (u) => {
    setPwModal({ open: true, user: u, newPassword: '', confirm: '' })
  }

  const handleEditSubmit = async () => {
    const errs = {}
    if (!editForm.name.trim()) errs.name = 'Full name is required'
    const email = editForm.email.trim()
    if (!email) errs.email = 'Email address is required'
    else if (!/^\S+@\S+\.\S+$/.test(email)) errs.email = 'Enter a valid email address'
    setFieldErrors(errs)
    if (Object.keys(errs).length > 0) return

    try {
      await updateUser({ name: editForm.name.trim(), email })
      toast('User updated successfully', 'success')
      setEditModal({ open: false, user: null })
      refetch()
    } catch (e) {
      toast(e?.response?.data?.message || e.message || 'Update failed', 'error')
    }
  }

  const handleResetPassword = async () => {
    if (!pwModal.newPassword || pwModal.newPassword.length < 8) {
      toast('Password must be at least 8 characters', 'error')
      return
    }
    if (pwModal.newPassword !== pwModal.confirm) {
      toast('Passwords do not match', 'error')
      return
    }
    try {
      await resetPassword({ newPassword: pwModal.newPassword })
      toast('User password reset successfully', 'success')
      setPwModal({ open: false, user: null, newPassword: '', confirm: '' })
    } catch (e) {
      toast(e?.response?.data?.message || e.message || 'Password reset failed', 'error')
    }
  }

  const handleToggleStatus = async (row) => {
    setTogglingId(row.id)
    try {
      const nextActive = row.accountStatus !== 'ACTIVE'
      await updateStatus({ id: row.id, active: nextActive })
      toast(`User ${nextActive ? 'activated' : 'deactivated'}`, 'success')
      refetch()
    } catch (e) {
      toast(e?.response?.data?.message || e.message || 'Could not update status', 'error')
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
    } catch (e) {
      toast(e?.response?.data?.message || e.message || 'Cannot delete user with historical records', 'error')
    }
  }

  const columns = [
    {
      key: 'name',
      label: 'User',
      sortable: true,
      render: (_, row) => (
        <div className="flex items-center gap-2.5">
          <Avatar name={row.name} size="sm" />
          <div>
            <p className="font-medium text-[#40352B]">{row.name}</p>
            <p className="text-xs text-[#817568]">{row.email}</p>
          </div>
        </div>
      ),
    },
    {
      key: 'role',
      label: 'Role',
      sortable: true,
      render: (val) => (
        <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${roleColor[val] || ''}`}>
          {val}
        </span>
      ),
    },
    {
      key: 'departmentName',
      label: 'Department & ID',
      render: (_, row) => (
        <div className="text-xs">
          <p className="font-medium text-[#40352B]">{row.departmentName || '—'}</p>
          {(row.rollNumber || row.employeeId) && (
            <p className="text-[#817568] font-mono">
              {row.rollNumber ? `Roll: ${row.rollNumber}` : `Emp: ${row.employeeId}`}
            </p>
          )}
        </div>
      ),
    },
    {
      key: 'batchId',
      label: 'Batch / Coordinator Scope',
      render: (val, row) => {
        const coordBatches = Array.isArray(row.coordinatorBatchIds) ? row.coordinatorBatchIds : []
        if (coordBatches.length > 0) {
          return (
            <div className="flex flex-wrap gap-1">
              {coordBatches.map(bId => (
                <span
                  key={bId}
                  className={`inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-medium ${roleColor.COORDINATOR}`}
                >
                  Coord: {batchNameById.get(bId) ?? `#${bId}`}
                </span>
              ))}
            </div>
          )
        }
        return (
          <span className="text-sm text-[#817568]">
            {val != null ? (batchNameById.get(val) ?? `Batch #${val}`) : '—'}
          </span>
        )
      },
    },
    {
      key: 'accountStatus',
      label: 'Status',
      render: (val, row) => {
        const status = val || (row.active ? 'ACTIVE' : 'INACTIVE')
        return (
          <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${statusColor[status] || ''}`}>
            {status}
          </span>
        )
      },
    },
    {
      key: 'actions',
      label: '',
      render: (_, row) => {
        const isSelf = currentUser?.id != null && currentUser.id === row.id
        const isDeanRow = row.role === 'DEAN'
        const disabled = isSelf || isDeanRow
        return (
          <div className="flex items-center gap-1 justify-end">
            <button
              type="button"
              disabled={disabled || togglingId === row.id}
              title={isDeanRow ? 'Dean accounts are managed by Global Admin' : (row.active ? 'Deactivate user' : 'Activate user')}
              aria-label={row.active ? `Deactivate ${row.name}` : `Activate ${row.name}`}
              onClick={(e) => { e.stopPropagation(); handleToggleStatus(row) }}
              className="p-1.5 rounded-md hover:bg-[#F1EBDD] text-[#817568] hover:text-[#40352B] transition-colors disabled:opacity-40 disabled:cursor-not-allowed"
            >
              <Power className="h-3.5 w-3.5" />
            </button>
            <button
              type="button"
              disabled={disabled}
              aria-label={`Edit ${row.name}`}
              onClick={(e) => { e.stopPropagation(); openEdit(row) }}
              className="p-1.5 rounded-md hover:bg-[#F1EBDD] text-[#817568] hover:text-[#A87950] transition-colors disabled:opacity-40 disabled:cursor-not-allowed"
            >
              <Pencil className="h-3.5 w-3.5" />
            </button>
            <button
              type="button"
              disabled={disabled}
              aria-label={`Reset password for ${row.name}`}
              onClick={(e) => { e.stopPropagation(); openResetPw(row) }}
              className="p-1.5 rounded-md hover:bg-[#F1EBDD] text-[#817568] hover:text-[#40352B] transition-colors disabled:opacity-40 disabled:cursor-not-allowed"
            >
              <KeyRound className="h-3.5 w-3.5" />
            </button>
            <button
              type="button"
              disabled={disabled}
              aria-label={`Delete ${row.name}`}
              onClick={(e) => { e.stopPropagation(); setDeleteModal({ open: true, user: row }) }}
              className="p-1.5 rounded-md hover:bg-rose-50 text-[#817568] hover:text-rose-500 transition-colors disabled:opacity-40 disabled:cursor-not-allowed"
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
          {usersPage?.totalElements ?? 0} users in your college directory
        </p>
      </div>

      {error ? (
        <ErrorState status={errorStatus} message={error} onRetry={refetch} />
      ) : (
        <Card>
          <div className="p-4 flex flex-col sm:flex-row gap-3">
            <SearchInput value={search} onChange={setSearch} placeholder="Search by name or email..." className="flex-1" />
            <div className="flex flex-wrap gap-1.5">
              {['ALL', 'DEAN', 'TEACHER', 'STUDENT'].map(r => (
                <button
                  key={r}
                  type="button"
                  onClick={() => { setFilterRole(r); setPage(0) }}
                  className={`px-3 py-1.5 rounded-lg text-xs font-medium transition-colors ${
                    filterRole === r
                      ? 'bg-[#A87950] text-[#FFFEFA]'
                      : 'bg-[#F1EBDD] border border-[#E5DCCB] text-[#40352B] hover:bg-[#E5DCCB]/70'
                  }`}
                >
                  {r}
                </button>
              ))}
            </div>
          </div>
          {loading ? (
            <div className="p-4 space-y-3">
              {Array(5).fill(0).map((_, i) => <Skeleton key={i} className="h-12 rounded-lg" />)}
            </div>
          ) : (
            <DataTable
              columns={columns}
              data={filtered}
              emptyIcon={Users}
              emptyTitle="No college users found"
              emptyDescription="Try adjusting your search or role filters"
              pagination={{
                page: usersPage?.number ?? page,
                totalPages: usersPage?.totalPages ?? 1,
                totalElements: usersPage?.totalElements,
                onPageChange: setPage,
              }}
            />
          )}
        </Card>
      )}

      {/* Edit Name / Email Modal */}
      <Modal
        open={editModal.open}
        onClose={() => setEditModal({ open: false, user: null })}
        title="Edit College User"
        footer={<>
          <Button variant="outline" onClick={() => setEditModal({ open: false, user: null })}>Cancel</Button>
          <Button loading={updating} onClick={handleEditSubmit}>Save Changes</Button>
        </>}
      >
        <div className="space-y-4">
          <Input
            label="Full Name"
            value={editForm.name}
            error={fieldErrors.name}
            onChange={e => { setEditForm(f => ({ ...f, name: e.target.value })); setFieldErrors(fe => ({ ...fe, name: undefined })) }}
          />
          <Input
            label="Email Address"
            type="email"
            value={editForm.email}
            error={fieldErrors.email}
            onChange={e => { setEditForm(f => ({ ...f, email: e.target.value })); setFieldErrors(fe => ({ ...fe, email: undefined })) }}
          />
        </div>
      </Modal>

      {/* Reset Password Modal */}
      <Modal
        open={pwModal.open}
        onClose={() => setPwModal({ open: false, user: null, newPassword: '', confirm: '' })}
        title={`Reset Password — ${pwModal.user?.name || ''}`}
        footer={<>
          <Button variant="outline" onClick={() => setPwModal({ open: false, user: null, newPassword: '', confirm: '' })}>Cancel</Button>
          <Button loading={resettingPw} onClick={handleResetPassword}>Reset Password</Button>
        </>}
      >
        <div className="space-y-4">
          <Input
            label="New Password"
            type="password"
            placeholder="Min. 8 characters"
            value={pwModal.newPassword}
            onChange={e => setPwModal(m => ({ ...m, newPassword: e.target.value }))}
          />
          <Input
            label="Confirm Password"
            type="password"
            placeholder="Re-enter new password"
            value={pwModal.confirm}
            onChange={e => setPwModal(m => ({ ...m, confirm: e.target.value }))}
          />
        </div>
      </Modal>

      {/* Delete Confirm Modal */}
      <Modal
        open={deleteModal.open}
        onClose={() => setDeleteModal({ open: false, user: null })}
        title="Delete User"
        size="sm"
        footer={<>
          <Button variant="outline" onClick={() => setDeleteModal({ open: false, user: null })}>Cancel</Button>
          <Button variant="danger" loading={deleting} onClick={handleDelete}>Delete</Button>
        </>}
      >
        <p className="text-sm text-[#817568]">
          Delete <strong className="text-[#40352B]">{deleteModal.user?.name}</strong>? Accounts with existing
          submissions, assignments, or sections cannot be deleted and should be deactivated instead.
        </p>
      </Modal>
    </div>
  )
}
