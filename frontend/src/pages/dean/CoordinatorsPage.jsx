import { useState, useMemo } from 'react'
import { ShieldCheck, Plus, RefreshCw, Ban } from 'lucide-react'
import Button from '../../components/ui/Button'
import { Card } from '../../components/ui/index.jsx'
import DataTable from '../../components/ui/DataTable'
import Modal from '../../components/ui/Modal'
import ErrorState from '../../components/ui/ErrorState'
import Skeleton from '../../components/ui/Skeleton'
import { Select, Textarea } from '../../components/forms'
import { useToast } from '../../components/ui/useToast'
import { statusColor, formatDate } from '../../utils'
import { useFetch, useMutation } from '../../hooks'
import { coordinatorService, batchService, userService } from '../../services'

export default function CoordinatorsPage() {
  const toast = useToast()

  const [appointModal, setAppointModal] = useState(false)
  const [appointForm, setAppointForm] = useState({ batchId: '', teacherUserId: '' })
  const [appointErrors, setAppointErrors] = useState({})

  const [reassignModal, setReassignModal] = useState({ open: false, appointment: null })
  const [reassignForm, setReassignForm] = useState({ teacherUserId: '', reason: '' })
  const [reassignError, setReassignError] = useState('')

  const [revokeModal, setRevokeModal] = useState({ open: false, appointment: null })
  const [revokeReason, setRevokeReason] = useState('')

  const { data: appointmentsData, loading, error, errorStatus, refetch } = useFetch(
    () => coordinatorService.list().then(r => r.data)
  )
  const appointments = useMemo(
    () => (Array.isArray(appointmentsData) ? appointmentsData : []),
    [appointmentsData]
  )

  const { data: batchesData } = useFetch(() => batchService.getAll().then(r => r.data))
  const batches = useMemo(
    () => (Array.isArray(batchesData) ? batchesData : (batchesData?.content ?? [])),
    [batchesData]
  )

  const { data: teachersPage } = useFetch(
    () => userService.getAll({ role: 'TEACHER', page: 0, size: 200 }).then(r => r.data)
  )
  const activeTeachers = useMemo(
    () => (teachersPage?.content ?? []).filter(t => t.accountStatus === 'ACTIVE'),
    [teachersPage]
  )

  const activeByBatchId = useMemo(() => {
    const map = new Map()
    for (const a of appointments) {
      if (a.active) map.set(a.batchId, a)
    }
    return map
  }, [appointments])

  const { mutate: appointCoordinator, loading: appointing } = useMutation(
    (payload) => coordinatorService.appoint(payload)
  )
  const { mutate: reassignCoordinator, loading: reassigning } = useMutation(
    ({ batchId, payload }) => coordinatorService.reassign(batchId, payload)
  )
  const { mutate: revokeCoordinator, loading: revoking } = useMutation(
    ({ id, reason }) => coordinatorService.revoke(id, { reason })
  )

  const openAppoint = () => {
    const firstAvailableBatch = batches.find(b => !activeByBatchId.has(b.id)) || batches[0]
    setAppointForm({
      batchId: firstAvailableBatch ? String(firstAvailableBatch.id) : '',
      teacherUserId: activeTeachers[0] ? String(activeTeachers[0].id) : '',
    })
    setAppointErrors({})
    setAppointModal(true)
  }

  const handleAppointSubmit = async () => {
    const errs = {}
    if (!appointForm.batchId) errs.batchId = 'Select a batch'
    if (!appointForm.teacherUserId) errs.teacherUserId = 'Select an active teacher'
    setAppointErrors(errs)
    if (Object.keys(errs).length > 0) return

    try {
      await appointCoordinator({
        batchId: Number(appointForm.batchId),
        teacherUserId: Number(appointForm.teacherUserId),
      })
      toast('Batch Coordinator appointed successfully', 'success')
      setAppointModal(false)
      refetch()
    } catch (e) {
      toast(e?.response?.data?.message || 'Could not appoint coordinator', 'error')
    }
  }

  const openReassign = (appointment) => {
    const otherTeacher = activeTeachers.find(t => t.id !== appointment.teacherUserId)
    setReassignModal({ open: true, appointment })
    setReassignForm({
      teacherUserId: otherTeacher ? String(otherTeacher.id) : '',
      reason: '',
    })
    setReassignError('')
  }

  const handleReassignSubmit = async () => {
    if (!reassignForm.teacherUserId) {
      setReassignError('Select the incoming teacher')
      return
    }
    try {
      await reassignCoordinator({
        batchId: reassignModal.appointment.batchId,
        payload: {
          teacherUserId: Number(reassignForm.teacherUserId),
          reason: reassignForm.reason.trim() || undefined,
        },
      })
      toast('Batch Coordinator reassigned successfully', 'success')
      setReassignModal({ open: false, appointment: null })
      refetch()
    } catch (e) {
      toast(e?.response?.data?.message || 'Could not reassign coordinator', 'error')
    }
  }

  const handleRevokeSubmit = async () => {
    try {
      await revokeCoordinator({
        id: revokeModal.appointment.id,
        reason: revokeReason.trim() || undefined,
      })
      toast('Coordinator appointment revoked', 'info')
      setRevokeModal({ open: false, appointment: null })
      setRevokeReason('')
      refetch()
    } catch (e) {
      toast(e?.response?.data?.message || 'Could not revoke appointment', 'error')
    }
  }

  const selectedBatchOccupancy = appointForm.batchId
    ? activeByBatchId.get(Number(appointForm.batchId))
    : null

  const columns = [
    {
      key: 'batchName',
      label: 'Batch Scope',
      render: (val, row) => (
        <div>
          <p className="font-medium text-[#40352B]">{val} ({row.batchYear})</p>
          <p className="text-xs text-[#817568]">Batch #{row.batchId}</p>
        </div>
      ),
    },
    {
      key: 'teacherName',
      label: 'Teacher',
      render: (val, row) => (
        <div>
          <p className="font-medium text-[#40352B]">{val}</p>
          <p className="text-xs text-[#817568]">
            {row.teacherEmail} · {row.departmentName || '—'} ({row.employeeId || '—'})
          </p>
        </div>
      ),
    },
    {
      key: 'active',
      label: 'Status',
      render: (val, row) => (
        <div>
          <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${statusColor[val ? 'ACTIVE' : 'INACTIVE']}`}>
            {val ? 'ACTIVE' : 'REVOKED'}
          </span>
          {!val && row.revokeReason && (
            <p className="text-[11px] text-[#817568] mt-1 max-w-[200px] truncate" title={row.revokeReason}>
              {row.revokeReason}
            </p>
          )}
        </div>
      ),
    },
    {
      key: 'appointedAt',
      label: 'Appointed',
      render: (val, row) => (
        <div className="text-xs text-[#817568]">
          <p>{val ? formatDate(val) : '—'}</p>
          {row.appointedByName && <p>by {row.appointedByName}</p>}
        </div>
      ),
    },
    {
      key: 'actions',
      label: '',
      render: (_, row) => row.active ? (
        <div className="flex items-center gap-1.5 justify-end">
          <Button
            size="sm"
            variant="outline"
            onClick={(e) => { e.stopPropagation(); openReassign(row) }}
          >
            <RefreshCw className="h-3.5 w-3.5 mr-1" />
            Reassign
          </Button>
          <Button
            size="sm"
            variant="danger"
            onClick={(e) => {
              e.stopPropagation()
              setRevokeReason('')
              setRevokeModal({ open: true, appointment: row })
            }}
          >
            <Ban className="h-3.5 w-3.5 mr-1" />
            Revoke
          </Button>
        </div>
      ) : (
        <span className="text-xs text-[#817568]">
          {row.revokedAt ? `Revoked ${formatDate(row.revokedAt)}` : 'Historical'}
        </span>
      ),
    },
  ]

  return (
    <div className="space-y-5 animate-slide-up">
      <div className="flex items-center justify-between gap-3 flex-wrap">
        <p className="text-sm text-[#817568]">
          Each batch has at most one active Coordinator. A single active teacher may coordinate multiple batches across departments.
        </p>
        <Button onClick={openAppoint} disabled={batches.length === 0 || activeTeachers.length === 0}>
          <Plus className="h-4 w-4 mr-1.5" />
          Appoint Coordinator
        </Button>
      </div>

      {error ? (
        <ErrorState status={errorStatus} message={error} onRetry={refetch} />
      ) : (
        <Card>
          {loading ? (
            <div className="p-4 space-y-3">
              {Array(4).fill(0).map((_, i) => <Skeleton key={i} className="h-12 rounded-lg" />)}
            </div>
          ) : (
            <DataTable
              columns={columns}
              data={appointments}
              emptyIcon={ShieldCheck}
              emptyTitle="No Batch Coordinators appointed"
              emptyDescription="Appoint an active college teacher to coordinate a batch."
            />
          )}
        </Card>
      )}

      {/* Appoint Modal */}
      <Modal
        open={appointModal}
        onClose={() => setAppointModal(false)}
        title="Appoint Batch Coordinator"
        size="sm"
        footer={<>
          <Button variant="outline" onClick={() => setAppointModal(false)}>Cancel</Button>
          <Button loading={appointing} disabled={Boolean(selectedBatchOccupancy)} onClick={handleAppointSubmit}>
            Appoint Coordinator
          </Button>
        </>}
      >
        <div className="space-y-4">
          <Select
            label="Target Batch"
            value={appointForm.batchId}
            error={appointErrors.batchId}
            onChange={(e) => { setAppointForm(f => ({ ...f, batchId: e.target.value })); setAppointErrors({}) }}
          >
            <option value="">Select a batch...</option>
            {batches.map(b => {
              const occupied = activeByBatchId.get(b.id)
              return (
                <option key={b.id} value={b.id}>
                  {b.name} ({b.year}){occupied ? ` — Assigned to ${occupied.teacherName}` : ''}
                </option>
              )
            })}
          </Select>

          {selectedBatchOccupancy && (
            <div className="p-3 rounded-xl bg-amber-50 border border-amber-200 text-xs text-amber-800">
              This batch is currently coordinated by <strong>{selectedBatchOccupancy.teacherName}</strong>. Use <strong>Reassign</strong> on that row to replace them atomically.
            </div>
          )}

          <Select
            label="Active College Teacher"
            value={appointForm.teacherUserId}
            error={appointErrors.teacherUserId}
            onChange={(e) => { setAppointForm(f => ({ ...f, teacherUserId: e.target.value })); setAppointErrors({}) }}
          >
            <option value="">Select a teacher...</option>
            {activeTeachers.map(t => (
              <option key={t.id} value={t.id}>
                {t.name} ({t.departmentName || 'No Dept'} · {t.employeeId || t.email})
              </option>
            ))}
          </Select>
        </div>
      </Modal>

      {/* Reassign Modal */}
      <Modal
        open={reassignModal.open}
        onClose={() => setReassignModal({ open: false, appointment: null })}
        title={`Reassign Batch — ${reassignModal.appointment?.batchName || ''}`}
        size="sm"
        footer={<>
          <Button variant="outline" onClick={() => setReassignModal({ open: false, appointment: null })}>Cancel</Button>
          <Button loading={reassigning} onClick={handleReassignSubmit}>Reassign Coordinator</Button>
        </>}
      >
        <div className="space-y-4">
          <p className="text-xs text-[#817568]">
            Current Coordinator: <strong className="text-[#40352B]">{reassignModal.appointment?.teacherName}</strong>.
            Reassigning immediately revokes their token and activates the incoming teacher.
          </p>
          <Select
            label="Incoming Active Teacher"
            value={reassignForm.teacherUserId}
            error={reassignError}
            onChange={(e) => { setReassignForm(f => ({ ...f, teacherUserId: e.target.value })); setReassignError('') }}
          >
            <option value="">Select replacement teacher...</option>
            {activeTeachers
              .filter(t => t.id !== reassignModal.appointment?.teacherUserId)
              .map(t => (
                <option key={t.id} value={t.id}>
                  {t.name} ({t.departmentName || 'No Dept'} · {t.employeeId || t.email})
                </option>
              ))}
          </Select>
          <Textarea
            label="Reason (Optional)"
            placeholder="Reason for coordinator rotation..."
            value={reassignForm.reason}
            onChange={(e) => setReassignForm(f => ({ ...f, reason: e.target.value }))}
          />
        </div>
      </Modal>

      {/* Revoke Modal */}
      <Modal
        open={revokeModal.open}
        onClose={() => setRevokeModal({ open: false, appointment: null })}
        title="Revoke Coordinator Appointment"
        size="sm"
        footer={<>
          <Button variant="outline" onClick={() => setRevokeModal({ open: false, appointment: null })}>Cancel</Button>
          <Button variant="danger" loading={revoking} onClick={handleRevokeSubmit}>Revoke Access</Button>
        </>}
      >
        <div className="space-y-3">
          <p className="text-sm text-[#817568]">
            Revoke <strong className="text-[#40352B]">{revokeModal.appointment?.teacherName}</strong> as Coordinator for{' '}
            <strong className="text-[#40352B]">{revokeModal.appointment?.batchName}</strong>? Their active session tokens will be invalidated immediately.
          </p>
          <Textarea
            label="Reason (Optional)"
            placeholder="Optional note for audit trail..."
            value={revokeReason}
            onChange={(e) => setRevokeReason(e.target.value)}
          />
        </div>
      </Modal>
    </div>
  )
}
