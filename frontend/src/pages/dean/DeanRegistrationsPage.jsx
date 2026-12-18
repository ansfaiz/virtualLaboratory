import { useState, useMemo } from 'react'
import { UserCheck, CheckCircle2, XCircle, Trash2, Layers, Briefcase, GraduationCap } from 'lucide-react'
import Button from '../../components/ui/Button'
import { Avatar, Card } from '../../components/ui/index.jsx'
import DataTable from '../../components/ui/DataTable'
import Modal from '../../components/ui/Modal'
import ErrorState from '../../components/ui/ErrorState'
import Skeleton from '../../components/ui/Skeleton'
import { Input, Select, SearchInput, Textarea } from '../../components/forms'
import { useToast } from '../../components/ui/useToast'
import { roleColor, statusColor, formatDate } from '../../utils'
import { useFetch, useMutation, useDebounce } from '../../hooks'
import { deanRegistrationService, departmentService, batchService } from '../../services'

const STATUS_TABS = [
  { key: 'PENDING_APPROVAL', label: 'Pending' },
  { key: 'ACTIVE', label: 'Active' },
  { key: 'REJECTED', label: 'Rejected' },
  { key: 'INACTIVE', label: 'Inactive' },
]

export default function DeanRegistrationsPage() {
  const toast = useToast()

  const [statusTab, setStatusTab] = useState('PENDING_APPROVAL')
  const [roleFilter, setRoleFilter] = useState('ALL')
  const [departmentId, setDepartmentId] = useState('')
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  const debouncedSearch = useDebounce(search, 350)

  // Approve modal state
  const [approveModal, setApproveModal] = useState({ open: false, user: null })
  const [batchMode, setBatchMode] = useState('existing') // 'existing' | 'create'
  const [existingBatchId, setExistingBatchId] = useState('')
  const [newBatch, setNewBatch] = useState({
    name: '',
    year: String(new Date().getFullYear()),
    startDate: new Date().toISOString().slice(0, 10),
  })
  const [approveErrors, setApproveErrors] = useState({})

  // Reject modal state
  const [rejectModal, setRejectModal] = useState({ open: false, user: null })
  const [rejectReason, setRejectReason] = useState('')
  const [rejectError, setRejectError] = useState('')

  // Purge modal state
  const [purgeModal, setPurgeModal] = useState({ open: false, user: null })

  const params = {
    status: statusTab,
    page,
    size: 20,
    ...(roleFilter !== 'ALL' && { role: roleFilter }),
    ...(departmentId && { departmentId: Number(departmentId) }),
    ...(debouncedSearch.trim() && { q: debouncedSearch.trim() }),
  }

  const { data: registrationsPage, loading, error, errorStatus, refetch } = useFetch(
    () => deanRegistrationService.list(params).then(r => r.data),
    [statusTab, roleFilter, departmentId, debouncedSearch, page]
  )

  const { data: departmentsData } = useFetch(
    () => departmentService.list().then(r => r.data)
  )
  const departments = useMemo(
    () => (Array.isArray(departmentsData) ? departmentsData : []),
    [departmentsData]
  )

  const { data: batchesData, refetch: refetchBatches } = useFetch(
    () => batchService.getAll().then(r => r.data)
  )
  const batches = useMemo(
    () => (Array.isArray(batchesData) ? batchesData : (batchesData?.content ?? [])),
    [batchesData]
  )
  const batchNameById = useMemo(() => {
    const map = new Map()
    for (const b of batches) map.set(b.id, `${b.name} (${b.year})`)
    return map
  }, [batches])

  const { mutate: approveUser, loading: approving } = useMutation(
    ({ userId, payload }) => deanRegistrationService.approve(userId, payload)
  )
  const { mutate: rejectUser, loading: rejecting } = useMutation(
    ({ userId, reason }) => deanRegistrationService.reject(userId, { reason })
  )
  const { mutate: purgeUser, loading: purging } = useMutation(
    (userId) => deanRegistrationService.purge(userId)
  )

  const openApprove = (user) => {
    setApproveModal({ open: true, user })
    setApproveErrors({})
    if (batches.length > 0) {
      setBatchMode('existing')
      setExistingBatchId(String(batches[0].id))
    } else {
      setBatchMode('create')
      setExistingBatchId('')
    }
    setNewBatch({
      name: '',
      year: String(new Date().getFullYear()),
      startDate: new Date().toISOString().slice(0, 10),
    })
  }

  const handleApproveSubmit = async () => {
    const target = approveModal.user
    if (!target) return

    let payload = {}
    if (target.role === 'STUDENT') {
      const errs = {}
      if (batchMode === 'existing') {
        if (!existingBatchId) errs.existingBatchId = 'Select an existing batch'
        else payload = { existingBatchId: Number(existingBatchId) }
      } else {
        if (!newBatch.name.trim()) errs.batchName = 'Batch name is required'
        const yearNum = Number(newBatch.year)
        if (!newBatch.year || Number.isNaN(yearNum) || yearNum < 2000) errs.batchYear = 'Enter a valid year'
        if (!newBatch.startDate) errs.batchStartDate = 'Start date is required'
        if (Object.keys(errs).length === 0) {
          payload = {
            createBatch: {
              name: newBatch.name.trim(),
              year: yearNum,
              startDate: newBatch.startDate,
            },
          }
        }
      }
      setApproveErrors(errs)
      if (Object.keys(errs).length > 0) return
    }

    try {
      await approveUser({ userId: target.id, payload })
      toast(`${target.name} approved and activated`, 'success')
      setApproveModal({ open: false, user: null })
      refetch()
      if (batchMode === 'create' && target.role === 'STUDENT') {
        refetchBatches()
      }
    } catch (e) {
      toast(e?.response?.data?.message || 'Could not approve registration', 'error')
    }
  }

  const openReject = (user) => {
    setRejectModal({ open: true, user })
    setRejectReason('')
    setRejectError('')
  }

  const handleRejectSubmit = async () => {
    const trimmed = rejectReason.trim()
    if (!trimmed) {
      setRejectError('Rejection reason is required')
      return
    }
    try {
      await rejectUser({ userId: rejectModal.user.id, reason: trimmed })
      toast(`Rejected ${rejectModal.user.name}'s registration`, 'info')
      setRejectModal({ open: false, user: null })
      refetch()
    } catch (e) {
      toast(e?.response?.data?.message || 'Could not reject registration', 'error')
    }
  }

  const handlePurgeSubmit = async () => {
    try {
      await purgeUser(purgeModal.user.id)
      toast(`Purged rejected stub for ${purgeModal.user.email}`, 'info')
      setPurgeModal({ open: false, user: null })
      refetch()
    } catch (e) {
      toast(e?.response?.data?.message || 'Cannot purge rejected user with history', 'error')
    }
  }

  const rows = registrationsPage?.content ?? []

  const columns = [
    {
      key: 'name',
      label: 'Applicant',
      render: (_, row) => (
        <div className="flex items-center gap-2.5">
          <Avatar name={row.name} size="sm" />
          <div className="min-w-0">
            <p className="font-medium text-[#40352B] truncate">{row.name}</p>
            <p className="text-xs text-[#817568] truncate">{row.email}</p>
          </div>
        </div>
      ),
    },
    {
      key: 'role',
      label: 'Role',
      render: (val) => (
        <span className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-medium ${roleColor[val] || ''}`}>
          {val === 'STUDENT' ? <GraduationCap className="h-3 w-3" /> : <Briefcase className="h-3 w-3" />}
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
          <p className="text-[#817568] font-mono">
            {row.role === 'STUDENT'
              ? `Roll: ${row.rollNumber || '—'}`
              : `Emp: ${row.employeeId || '—'}${row.designation ? ` · ${row.designation}` : ''}`}
          </p>
        </div>
      ),
    },
    {
      key: 'batchId',
      label: 'Batch',
      render: (val, row) => {
        if (row.role === 'TEACHER') {
          return <span className="text-xs text-[#817568]">N/A (Teacher)</span>
        }
        return (
          <span className="text-xs text-[#40352B]">
            {val != null ? (batchNameById.get(val) ?? `Batch #${val}`) : 'Unassigned'}
          </span>
        )
      },
    },
    {
      key: 'accountStatus',
      label: 'Status',
      render: (val, row) => (
        <div>
          <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${statusColor[val] || ''}`}>
            {val}
          </span>
          {row.rejectionReason && val === 'REJECTED' && (
            <p className="text-[11px] text-rose-600 mt-1 max-w-[200px] truncate" title={row.rejectionReason}>
              {row.rejectionReason}
            </p>
          )}
          {row.reviewedAt && (
            <p className="text-[10px] text-[#817568] mt-0.5">
              Reviewed {formatDate(row.reviewedAt)}
            </p>
          )}
        </div>
      ),
    },
    {
      key: 'actions',
      label: '',
      render: (_, row) => (
        <div className="flex items-center gap-1.5 justify-end">
          {(row.accountStatus === 'PENDING_APPROVAL' || row.accountStatus === 'REJECTED') && (
            <Button
              size="sm"
              variant="primary"
              onClick={(e) => { e.stopPropagation(); openApprove(row) }}
            >
              <CheckCircle2 className="h-3.5 w-3.5 mr-1" />
              {row.accountStatus === 'REJECTED' ? 'Re-approve' : 'Approve'}
            </Button>
          )}
          {row.accountStatus === 'PENDING_APPROVAL' && (
            <Button
              size="sm"
              variant="outline"
              onClick={(e) => { e.stopPropagation(); openReject(row) }}
            >
              <XCircle className="h-3.5 w-3.5 mr-1 text-rose-500" />
              Reject
            </Button>
          )}
          {row.accountStatus === 'REJECTED' && (
            <Button
              size="sm"
              variant="danger"
              onClick={(e) => { e.stopPropagation(); setPurgeModal({ open: true, user: row }) }}
            >
              <Trash2 className="h-3.5 w-3.5 mr-1" />
              Purge
            </Button>
          )}
        </div>
      ),
    },
  ]

  return (
    <div className="space-y-5 animate-slide-up">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <p className="text-sm text-[#817568]">
            Review self-registered Students and Teachers in your college. Students receive an academic batch upon approval.
          </p>
        </div>
        <div className="flex flex-wrap gap-1.5">
          {STATUS_TABS.map(tab => (
            <button
              key={tab.key}
              type="button"
              onClick={() => { setStatusTab(tab.key); setPage(0) }}
              className={`px-3.5 py-1.5 rounded-lg text-xs font-semibold transition-colors ${
                statusTab === tab.key
                  ? 'bg-[#A87950] text-[#FFFEFA] shadow-paper'
                  : 'bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] hover:bg-[#F1EBDD]'
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>
      </div>

      {error ? (
        <ErrorState status={errorStatus} message={error} onRetry={refetch} />
      ) : (
        <Card>
          <div className="p-4 flex flex-col md:flex-row gap-3">
            <SearchInput
              value={search}
              onChange={(val) => { setSearch(val); setPage(0) }}
              placeholder="Search by name, email, roll number, or employee ID..."
              className="flex-1"
            />
            <div className="flex flex-wrap gap-2 items-center">
              <Select
                value={departmentId}
                onChange={(e) => { setDepartmentId(e.target.value); setPage(0) }}
                wrapperClassName="min-w-[190px]"
              >
                <option value="">All Departments</option>
                {departments.map(d => (
                  <option key={d.id} value={d.id}>{d.name} ({d.code})</option>
                ))}
              </Select>
              {['ALL', 'STUDENT', 'TEACHER'].map(r => (
                <button
                  key={r}
                  type="button"
                  onClick={() => { setRoleFilter(r); setPage(0) }}
                  className={`px-3 py-2 rounded-lg text-xs font-medium transition-colors ${
                    roleFilter === r
                      ? 'bg-[#40352B] text-[#FFFEFA]'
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
              data={rows}
              emptyIcon={UserCheck}
              emptyTitle={`No ${statusTab.toLowerCase().replace('_', ' ')} registrations`}
              emptyDescription="New registrations matching your filters will appear here"
              pagination={{
                page: registrationsPage?.number ?? page,
                totalPages: registrationsPage?.totalPages ?? 1,
                totalElements: registrationsPage?.totalElements,
                onPageChange: setPage,
              }}
            />
          )}
        </Card>
      )}

      {/* Approve Modal */}
      <Modal
        open={approveModal.open}
        onClose={() => setApproveModal({ open: false, user: null })}
        title={
          approveModal.user?.role === 'STUDENT'
            ? `Approve Student & Assign Batch`
            : `Approve Teacher Account`
        }
        footer={<>
          <Button variant="outline" onClick={() => setApproveModal({ open: false, user: null })}>Cancel</Button>
          <Button loading={approving} onClick={handleApproveSubmit}>Confirm Approval</Button>
        </>}
      >
        {approveModal.user && (
          <div className="space-y-4">
            <div className="p-3.5 rounded-xl bg-[#F7F4EC] border border-[#E5DCCB] text-sm">
              <p className="font-semibold text-[#40352B]">{approveModal.user.name}</p>
              <p className="text-xs text-[#817568]">{approveModal.user.email}</p>
              <p className="text-xs text-[#6F6255] mt-1">
                Department: <strong>{approveModal.user.departmentName}</strong> ·{' '}
                {approveModal.user.role === 'STUDENT'
                  ? `Roll No: ${approveModal.user.rollNumber}`
                  : `Employee ID: ${approveModal.user.employeeId}`}
              </p>
            </div>

            {approveModal.user.role === 'STUDENT' ? (
              <div className="space-y-3">
                <div className="grid grid-cols-2 gap-2 p-1 bg-[#F7F4EC] border border-[#E5DCCB] rounded-xl">
                  <button
                    type="button"
                    disabled={batches.length === 0}
                    onClick={() => { setBatchMode('existing'); setApproveErrors({}) }}
                    className={`py-2 px-3 rounded-lg text-xs font-semibold transition-all disabled:opacity-50 ${
                      batchMode === 'existing'
                        ? 'bg-[#FFFEFA] text-[#40352B] shadow-paper border border-[#E5DCCB]'
                        : 'text-[#817568]'
                    }`}
                  >
                    Existing Batch ({batches.length})
                  </button>
                  <button
                    type="button"
                    onClick={() => { setBatchMode('create'); setApproveErrors({}) }}
                    className={`py-2 px-3 rounded-lg text-xs font-semibold transition-all ${
                      batchMode === 'create'
                        ? 'bg-[#FFFEFA] text-[#40352B] shadow-paper border border-[#E5DCCB]'
                        : 'text-[#817568]'
                    }`}
                  >
                    Create New Batch
                  </button>
                </div>

                {batchMode === 'existing' ? (
                  <Select
                    label="Assign to Batch"
                    value={existingBatchId}
                    error={approveErrors.existingBatchId}
                    onChange={(e) => { setExistingBatchId(e.target.value); setApproveErrors({}) }}
                  >
                    <option value="">Select a batch...</option>
                    {batches.map(b => (
                      <option key={b.id} value={b.id}>{b.name} ({b.year})</option>
                    ))}
                  </Select>
                ) : (
                  <div className="space-y-3 p-3.5 rounded-xl bg-[#F7F4EC]/70 border border-[#E5DCCB]">
                    <div className="flex items-center gap-1.5 text-xs font-semibold text-[#40352B]">
                      <Layers className="h-3.5 w-3.5 text-[#A87950]" />
                      New Batch Details
                    </div>
                    <Input
                      label="Batch Name"
                      placeholder="e.g., Batch 2026-A"
                      value={newBatch.name}
                      error={approveErrors.batchName}
                      onChange={(e) => setNewBatch(b => ({ ...b, name: e.target.value }))}
                    />
                    <div className="grid grid-cols-2 gap-3">
                      <Input
                        label="Academic Year"
                        type="number"
                        value={newBatch.year}
                        error={approveErrors.batchYear}
                        onChange={(e) => setNewBatch(b => ({ ...b, year: e.target.value }))}
                      />
                      <Input
                        label="Start Date"
                        type="date"
                        value={newBatch.startDate}
                        error={approveErrors.batchStartDate}
                        onChange={(e) => setNewBatch(b => ({ ...b, startDate: e.target.value }))}
                      />
                    </div>
                  </div>
                )}
              </div>
            ) : (
              <p className="text-xs text-[#6F6255] p-3 rounded-xl bg-[#F7F4EC] border border-[#E5DCCB]">
                Approving this teacher activates their portal immediately. Teachers are not assigned to a batch at registration; you can appoint them as a Batch Coordinator later under <strong>Coordinators</strong>.
              </p>
            )}
          </div>
        )}
      </Modal>

      {/* Reject Modal */}
      <Modal
        open={rejectModal.open}
        onClose={() => setRejectModal({ open: false, user: null })}
        title={`Reject Registration — ${rejectModal.user?.name || ''}`}
        size="sm"
        footer={<>
          <Button variant="outline" onClick={() => setRejectModal({ open: false, user: null })}>Cancel</Button>
          <Button variant="danger" loading={rejecting} onClick={handleRejectSubmit}>Reject Request</Button>
        </>}
      >
        <div className="space-y-3">
          <Textarea
            label="Rejection Reason"
            placeholder="Explain why this registration is being rejected (visible to the applicant on sign-in)..."
            value={rejectReason}
            error={rejectError}
            onChange={(e) => { setRejectReason(e.target.value); setRejectError('') }}
          />
          <p className="text-xs text-[#817568]">
            The email reservation remains held to prevent repeat spam until you purge this rejected stub.
          </p>
        </div>
      </Modal>

      {/* Purge Stub Modal */}
      <Modal
        open={purgeModal.open}
        onClose={() => setPurgeModal({ open: false, user: null })}
        title="Purge Rejected Stub"
        size="sm"
        footer={<>
          <Button variant="outline" onClick={() => setPurgeModal({ open: false, user: null })}>Cancel</Button>
          <Button variant="danger" loading={purging} onClick={handlePurgeSubmit}>Purge Permanently</Button>
        </>}
      >
        <p className="text-sm text-[#817568]">
          Permanently delete the rejected registration stub for{' '}
          <strong className="text-[#40352B]">{purgeModal.user?.email}</strong>? This releases their email reservation so they may register again. Accounts with historical records cannot be purged.
        </p>
      </Modal>
    </div>
  )
}
