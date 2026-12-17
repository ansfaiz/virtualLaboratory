import { useState } from 'react'
import { Building2, Check, X, Eye, ShieldAlert, RefreshCw, UserCog } from 'lucide-react'
import Button from '../../components/ui/Button'
import { Card, Badge } from '../../components/ui/index.jsx'
import DataTable from '../../components/ui/DataTable'
import Modal from '../../components/ui/Modal'
import ErrorState from '../../components/ui/ErrorState'
import Skeleton from '../../components/ui/Skeleton'
import { Input } from '../../components/forms'
import { useToast } from '../../components/ui/useToast'
import { useFetch } from '../../hooks'
import { collegeService } from '../../services'
import { formatDateTime, statusColor } from '../../utils'

export default function CollegesReviewPage() {
  const toast = useToast()
  const [tab, setTab] = useState('PENDING') // 'PENDING' | 'ALL_REQUESTS' | 'COLLEGES'
  const [page, setPage] = useState(0)

  const [detailModal, setDetailModal] = useState({ open: false, req: null })
  const [rejectModal, setRejectModal] = useState({ open: false, req: null, reason: '', submitting: false })
  const [suspendModal, setSuspendModal] = useState({ open: false, college: null, reason: '', submitting: false })
  const [deanModal, setDeanModal] = useState({
    open: false,
    college: null,
    appointments: [],
    loading: false,
    fullName: '',
    email: '',
    password: '',
    designation: 'Dean',
    submitting: false,
  })
  const [busyId, setBusyId] = useState(null)

  const isCollegesTab = tab === 'COLLEGES'
  const {
    data: pageData,
    loading,
    error,
    errorStatus,
    refetch,
  } = useFetch(
    () => {
      if (isCollegesTab) {
        return collegeService.listColleges({ page, size: 20, sort: 'id,desc' }).then(r => r.data)
      }
      const params = { page, size: 20, sort: 'id,desc' }
      if (tab === 'PENDING') params.status = 'PENDING'
      return collegeService.listRequests(params).then(r => r.data)
    },
    [tab, page]
  )

  const rows = pageData?.content ?? []

  const handleApprove = async (req) => {
    setBusyId(req.id)
    try {
      await collegeService.approveRequest(req.id)
      toast(`Approved ${req.collegeName} and established Dean account`, 'success')
      refetch()
    } catch (e) {
      toast(e?.response?.data?.message || 'Approval failed', 'error')
    } finally {
      setBusyId(null)
    }
  }

  const handleReject = async () => {
    const reason = rejectModal.reason.trim()
    if (!reason) {
      toast('Rejection reason is required', 'error')
      return
    }
    setRejectModal(m => ({ ...m, submitting: true }))
    try {
      await collegeService.rejectRequest(rejectModal.req.id, { rejectionReason: reason })
      toast('College request rejected', 'info')
      setRejectModal({ open: false, req: null, reason: '', submitting: false })
      refetch()
    } catch (e) {
      toast(e?.response?.data?.message || 'Rejection failed', 'error')
      setRejectModal(m => ({ ...m, submitting: false }))
    }
  }

  const handleSuspend = async () => {
    const reason = suspendModal.reason.trim()
    if (!reason) {
      toast('Suspension reason is required', 'error')
      return
    }
    setSuspendModal(m => ({ ...m, submitting: true }))
    try {
      await collegeService.suspendCollege(suspendModal.college.id, { suspensionReason: reason })
      toast(`${suspendModal.college.name} suspended`, 'info')
      setSuspendModal({ open: false, college: null, reason: '', submitting: false })
      refetch()
    } catch (e) {
      toast(e?.response?.data?.message || 'Suspension failed', 'error')
      setSuspendModal(m => ({ ...m, submitting: false }))
    }
  }

  const handleActivateCollege = async (college) => {
    setBusyId(college.id)
    try {
      await collegeService.activateCollege(college.id)
      toast(`${college.name} reactivated`, 'success')
      refetch()
    } catch (e) {
      toast(e?.response?.data?.message || 'Reactivation failed', 'error')
    } finally {
      setBusyId(null)
    }
  }

  const openDeanManager = async (college) => {
    setDeanModal({
      open: true,
      college,
      appointments: [],
      loading: true,
      fullName: '',
      email: '',
      password: '',
      designation: 'Dean',
      submitting: false,
    })
    try {
      const res = await collegeService.listDeanAppointments(college.id)
      setDeanModal(m => ({ ...m, appointments: res.data || [], loading: false }))
    } catch (e) {
      toast(e?.response?.data?.message || 'Failed to load Dean appointments', 'error')
      setDeanModal(m => ({ ...m, loading: false }))
    }
  }

  const handleRevokeActiveDean = async () => {
    if (!deanModal.college) return
    setDeanModal(m => ({ ...m, submitting: true }))
    try {
      await collegeService.revokeDean(deanModal.college.id)
      toast('Active Dean appointment revoked', 'info')
      const res = await collegeService.listDeanAppointments(deanModal.college.id)
      setDeanModal(m => ({ ...m, appointments: res.data || [], submitting: false }))
      refetch()
    } catch (e) {
      toast(e?.response?.data?.message || 'Failed to revoke Dean appointment', 'error')
      setDeanModal(m => ({ ...m, submitting: false }))
    }
  }

  const handleTransferDean = async () => {
    if (!deanModal.fullName.trim() || !deanModal.email.trim() || deanModal.password.length < 8) {
      toast('Name, valid email, and 8+ char password are required for replacement Dean', 'error')
      return
    }
    setDeanModal(m => ({ ...m, submitting: true }))
    try {
      await collegeService.transferDean(deanModal.college.id, {
        fullName: deanModal.fullName.trim(),
        email: deanModal.email.trim(),
        password: deanModal.password,
        designation: deanModal.designation.trim() || 'Dean',
      })
      toast('Replacement Dean appointed', 'success')
      const res = await collegeService.listDeanAppointments(deanModal.college.id)
      setDeanModal(m => ({
        ...m,
        appointments: res.data || [],
        fullName: '',
        email: '',
        password: '',
        submitting: false,
      }))
      refetch()
    } catch (e) {
      toast(e?.response?.data?.message || 'Dean transfer failed', 'error')
      setDeanModal(m => ({ ...m, submitting: false }))
    }
  }

  const requestColumns = [
    {
      key: 'collegeName',
      label: 'College',
      render: (_, row) => (
        <div>
          <p className="font-semibold text-[#40352B]">{row.collegeName}</p>
          <p className="text-xs font-mono text-[#A87950]">{row.collegeCode} · {row.officialEmail}</p>
        </div>
      ),
    },
    {
      key: 'applicantName',
      label: 'Applicant (Initial Dean)',
      render: (_, row) => (
        <div>
          <p className="text-sm font-medium text-[#40352B]">{row.applicantName}</p>
          <p className="text-xs text-[#817568]">{row.applicantEmail}</p>
        </div>
      ),
    },
    {
      key: 'status',
      label: 'Status',
      render: (val) => (
        <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${statusColor[val] || ''}`}>
          {val}
        </span>
      ),
    },
    {
      key: 'createdAt',
      label: 'Submitted',
      render: (val) => <span className="text-xs text-[#817568]">{val ? formatDateTime(val) : '—'}</span>,
    },
    {
      key: 'actions',
      label: '',
      render: (_, row) => (
        <div className="flex items-center justify-end gap-1.5">
          <button
            type="button"
            aria-label={`View ${row.collegeName}`}
            onClick={() => setDetailModal({ open: true, req: row })}
            className="p-1.5 rounded-md hover:bg-[#F1EBDD] text-[#817568] hover:text-[#40352B]"
          >
            <Eye className="h-4 w-4" />
          </button>
          {row.status === 'PENDING' && (
            <>
              <Button
                size="sm"
                loading={busyId === row.id}
                onClick={() => handleApprove(row)}
                icon={Check}
              >
                Approve
              </Button>
              <Button
                size="sm"
                variant="outline"
                onClick={() => setRejectModal({ open: true, req: row, reason: '', submitting: false })}
                icon={X}
              >
                Reject
              </Button>
            </>
          )}
        </div>
      ),
    },
  ]

  const collegeColumns = [
    {
      key: 'name',
      label: 'College',
      render: (_, row) => (
        <div>
          <p className="font-semibold text-[#40352B]">{row.name}</p>
          <p className="text-xs font-mono text-[#A87950]">{row.code} · {row.officialEmail}</p>
        </div>
      ),
    },
    {
      key: 'activeDean',
      label: 'Active Dean',
      render: (val) => val ? (
        <div>
          <p className="text-sm font-medium text-[#40352B]">{val.deanName}</p>
          <p className="text-xs text-[#817568]">{val.deanEmail}</p>
        </div>
      ) : (
        <span className="text-xs text-rose-600 font-medium">No active Dean</span>
      ),
    },
    {
      key: 'status',
      label: 'Status',
      render: (val) => (
        <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${statusColor[val] || ''}`}>
          {val}
        </span>
      ),
    },
    {
      key: 'actions',
      label: '',
      render: (_, row) => (
        <div className="flex items-center justify-end gap-1.5">
          <Button size="sm" variant="outline" icon={UserCog} onClick={() => openDeanManager(row)}>
            Dean
          </Button>
          {row.status === 'ACTIVE' ? (
            <Button
              size="sm"
              variant="danger"
              icon={ShieldAlert}
              onClick={() => setSuspendModal({ open: true, college: row, reason: '', submitting: false })}
            >
              Suspend
            </Button>
          ) : (
            <Button
              size="sm"
              loading={busyId === row.id}
              icon={RefreshCw}
              onClick={() => handleActivateCollege(row)}
            >
              Reactivate
            </Button>
          )}
        </div>
      ),
    },
  ]

  return (
    <div className="space-y-5 animate-slide-up">
      <div className="flex flex-wrap gap-2">
        {[
          { key: 'PENDING', label: 'Pending Requests' },
          { key: 'ALL_REQUESTS', label: 'All Requests' },
          { key: 'COLLEGES', label: 'Colleges Directory' },
        ].map(t => (
          <button
            key={t.key}
            type="button"
            onClick={() => { setTab(t.key); setPage(0) }}
            className={`px-4 py-2 rounded-xl text-sm font-medium transition-colors ${
              tab === t.key
                ? 'bg-[#A87950] text-[#FFFEFA] shadow-paper'
                : 'bg-[#FFFEFA] border border-[#E5DCCB] text-[#40352B] hover:bg-[#F1EBDD]'
            }`}
          >
            {t.label}
          </button>
        ))}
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
              columns={isCollegesTab ? collegeColumns : requestColumns}
              data={rows}
              emptyIcon={Building2}
              emptyTitle={isCollegesTab ? 'No colleges yet' : 'No registration requests'}
              emptyDescription={isCollegesTab ? 'Approved colleges will appear here.' : 'Submitted college applications will appear here.'}
              pagination={{
                page: pageData?.number ?? page,
                totalPages: pageData?.totalPages ?? 1,
                totalElements: pageData?.totalElements,
                onPageChange: setPage,
              }}
            />
          )}
        </Card>
      )}

      {/* Request Details Modal */}
      <Modal
        open={detailModal.open}
        onClose={() => setDetailModal({ open: false, req: null })}
        title="College Registration Request Details"
        footer={<Button variant="outline" onClick={() => setDetailModal({ open: false, req: null })}>Close</Button>}
      >
        {detailModal.req && (
          <div className="space-y-3 text-sm">
            <div className="grid grid-cols-2 gap-3">
              <div><p className="text-xs text-[#817568]">College Name</p><p className="font-semibold text-[#40352B]">{detailModal.req.collegeName}</p></div>
              <div><p className="text-xs text-[#817568]">Code</p><p className="font-mono text-[#A87950]">{detailModal.req.collegeCode}</p></div>
              <div><p className="text-xs text-[#817568]">Official Email</p><p className="text-[#40352B]">{detailModal.req.officialEmail}</p></div>
              <div><p className="text-xs text-[#817568]">Website</p><p className="text-[#40352B]">{detailModal.req.websiteUrl || '—'}</p></div>
              <div className="col-span-2"><p className="text-xs text-[#817568]">Address</p><p className="text-[#40352B]">{detailModal.req.address || '—'}</p></div>
              <div><p className="text-xs text-[#817568]">Applicant Name</p><p className="font-medium text-[#40352B]">{detailModal.req.applicantName}</p></div>
              <div><p className="text-xs text-[#817568]">Applicant Email</p><p className="text-[#40352B]">{detailModal.req.applicantEmail}</p></div>
              <div><p className="text-xs text-[#817568]">Designation</p><p className="text-[#40352B]">{detailModal.req.applicantDesignation || '—'}</p></div>
              <div><p className="text-xs text-[#817568]">Phone</p><p className="text-[#40352B]">{detailModal.req.applicantPhone || '—'}</p></div>
            </div>
            {detailModal.req.rejectionReason && (
              <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-xs">
                <strong>Rejection Reason:</strong> {detailModal.req.rejectionReason}
              </div>
            )}
          </div>
        )}
      </Modal>

      {/* Reject Modal */}
      <Modal
        open={rejectModal.open}
        onClose={() => setRejectModal({ open: false, req: null, reason: '', submitting: false })}
        title={`Reject ${rejectModal.req?.collegeName || 'Request'}`}
        footer={<>
          <Button variant="outline" onClick={() => setRejectModal({ open: false, req: null, reason: '', submitting: false })}>Cancel</Button>
          <Button variant="danger" loading={rejectModal.submitting} onClick={handleReject}>Reject Request</Button>
        </>}
      >
        <div className="space-y-3">
          <p className="text-xs text-[#817568]">
            Rejecting releases the applicant&apos;s email reservation so they may re-apply later.
          </p>
          <Input
            label="Rejection Reason *"
            value={rejectModal.reason}
            onChange={e => setRejectModal(m => ({ ...m, reason: e.target.value }))}
            placeholder="Reason for rejecting this college request"
          />
        </div>
      </Modal>

      {/* Suspend Modal */}
      <Modal
        open={suspendModal.open}
        onClose={() => setSuspendModal({ open: false, college: null, reason: '', submitting: false })}
        title={`Suspend ${suspendModal.college?.name || 'College'}`}
        footer={<>
          <Button variant="outline" onClick={() => setSuspendModal({ open: false, college: null, reason: '', submitting: false })}>Cancel</Button>
          <Button variant="danger" loading={suspendModal.submitting} onClick={handleSuspend}>Suspend College</Button>
        </>}
      >
        <div className="space-y-3">
          <p className="text-xs text-[#817568]">
            Suspending a college immediately invalidates all college users&apos; active sessions and blocks sign-in.
          </p>
          <Input
            label="Suspension Reason *"
            value={suspendModal.reason}
            onChange={e => setSuspendModal(m => ({ ...m, reason: e.target.value }))}
            placeholder="Reason for suspending this college"
          />
        </div>
      </Modal>

      {/* Dean Appointment & Transfer Modal */}
      <Modal
        open={deanModal.open}
        onClose={() => setDeanModal(m => ({ ...m, open: false }))}
        title={`Dean Appointments — ${deanModal.college?.name || ''}`}
        footer={<Button variant="outline" onClick={() => setDeanModal(m => ({ ...m, open: false }))}>Close</Button>}
      >
        <div className="space-y-5">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-[#817568] mb-2">
              Appointment History
            </p>
            {deanModal.loading ? (
              <Skeleton className="h-16 rounded-xl" />
            ) : (
              <div className="space-y-2 max-h-44 overflow-y-auto">
                {deanModal.appointments.map(da => (
                  <div key={da.id} className="p-3 rounded-xl bg-[#F7F4EC] border border-[#E5DCCB] flex items-center justify-between gap-2">
                    <div>
                      <p className="text-sm font-medium text-[#40352B]">{da.deanName} ({da.designation || 'Dean'})</p>
                      <p className="text-xs text-[#817568]">{da.deanEmail}</p>
                    </div>
                    <div className="flex items-center gap-2">
                      <Badge variant={da.active ? 'green' : 'default'}>{da.active ? 'ACTIVE' : 'REVOKED'}</Badge>
                      {da.active && (
                        <Button size="sm" variant="danger" loading={deanModal.submitting} onClick={handleRevokeActiveDean}>
                          Revoke
                        </Button>
                      )}
                    </div>
                  </div>
                ))}
                {deanModal.appointments.length === 0 && (
                  <p className="text-xs text-[#817568]">No appointment records found.</p>
                )}
              </div>
            )}
          </div>

          <div className="border-t border-[#E5DCCB] pt-4 space-y-3">
            <p className="text-xs font-semibold uppercase tracking-wider text-[#A87950]">
              Appoint / Transfer Active Dean
            </p>
            <Input
              label="New Dean Full Name"
              value={deanModal.fullName}
              onChange={e => setDeanModal(m => ({ ...m, fullName: e.target.value }))}
              placeholder="Dr. Vikram Mehta"
            />
            <Input
              label="New Dean Email"
              type="email"
              value={deanModal.email}
              onChange={e => setDeanModal(m => ({ ...m, email: e.target.value }))}
              placeholder="vikram@college.edu"
            />
            <div className="grid grid-cols-2 gap-3">
              <Input
                label="Initial Password"
                type="password"
                value={deanModal.password}
                onChange={e => setDeanModal(m => ({ ...m, password: e.target.value }))}
                placeholder="Min. 8 chars"
              />
              <Input
                label="Designation"
                value={deanModal.designation}
                onChange={e => setDeanModal(m => ({ ...m, designation: e.target.value }))}
                placeholder="Dean"
              />
            </div>
            <Button loading={deanModal.submitting} onClick={handleTransferDean}>
              Appoint Replacement Dean
            </Button>
          </div>
        </div>
      </Modal>
    </div>
  )
}
