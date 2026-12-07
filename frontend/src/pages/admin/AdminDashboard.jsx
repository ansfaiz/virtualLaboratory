import { useState, useEffect, useCallback, useMemo } from 'react'
import { Link } from 'react-router-dom'
import {
  Users, Layers, UsersRound, BookOpen, ClipboardList,
  Activity, ArrowRight, UserCheck, AlertCircle, UserMinus,
} from 'lucide-react'
import { StatCard, Card, CardHeader, Avatar, Badge } from '../../components/ui/index.jsx'
import Button from '../../components/ui/Button'
import Modal from '../../components/ui/Modal'
import { Select } from '../../components/forms'
import { useToast } from '../../components/ui/useToast'
import { formatDate } from '../../utils'
import { useFetch } from '../../hooks'
import { useAuth } from '../../context/useAuth'
import { analyticsService, userService, batchService, sectionService } from '../../services'
import Skeleton from '../../components/ui/Skeleton'

// Static preview items preserved from original dashboard (not backed by a live activity API)
const recentActivity = [
  { text: 'New student enrolled in Batch 2025-A', time: '2 minutes ago', type: 'success' },
  { text: 'Assignment "Binary Search Tree" published', time: '14 minutes ago', type: 'info' },
  { text: 'Python runtime updated to 3.12', time: '1 hour ago', type: 'info' },
  { text: 'Section CS301-B created by Dr. Priya Singh', time: '3 hours ago', type: 'default' },
  { text: 'Teacher account created: Dr. Kapoor', time: '1 day ago', type: 'default' },
  { text: 'Submission graded: Merge Sort — 82/100', time: '1 day ago', type: 'success' },
]

function getApiErrorMessage(err, fallback = 'Operation failed') {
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

export default function AdminDashboard() {
  const { user } = useAuth()
  const toast = useToast()
  const isAdmin = user?.role === 'ADMIN'

  // Compact segmented filter for Recent Users: 'STUDENT' | 'TEACHER'
  const [recentTab, setRecentTab] = useState('STUDENT')

  // GET /analytics/admin → { totalUsers, totalTeachers, totalStudents, totalBatches, totalSections, totalLanguages, totalSubmissions }
  const { data: stats, loading: statsLoading, refetch: refetchStats } = useFetch(
    () => analyticsService.adminStats().then(r => r.data)
  )

  // GET /users?page=0&size=5&sort=id,desc&role=STUDENT|TEACHER → Page<UserDTO>
  const { data: usersPage, loading: usersLoading, refetch: refetchUsers } = useFetch(
    () => userService.getAll({ page: 0, size: 5, sort: 'id,desc', role: recentTab }).then(r => r.data),
    [recentTab]
  )
  const recentUsers = usersPage?.content ?? []

  // Reference data for row status labels and compact assignment popups
  const [batches, setBatches] = useState([])
  const [sections, setSections] = useState([])
  const [allTeachers, setAllTeachers] = useState([])
  const [sectionByStudentId, setSectionByStudentId] = useState(() => new Map())
  const [refLoading, setRefLoading] = useState(false)

  const loadPlacementRefs = useCallback(async () => {
    if (!isAdmin) return
    setRefLoading(true)
    try {
      const [batchesRes, allSections, teachersList] = await Promise.all([
        batchService.getAll(),
        fetchAllPages((page) => sectionService.getAll({ page, size: 200 })),
        fetchAllPages((page) => userService.getAll({ role: 'TEACHER', page, size: 200 })),
      ])

      const batchList = Array.isArray(batchesRes?.data)
        ? batchesRes.data
        : (batchesRes?.data?.content ?? [])

      const sectionsToCheck = allSections.filter(s => s.studentCount == null || s.studentCount > 0)
      const rosters = await Promise.all(
        sectionsToCheck.map(sec =>
          sectionService.getStudents(sec.id)
            .then(res => ({ section: sec, students: Array.isArray(res.data) ? res.data : [] }))
            .catch(() => ({ section: sec, students: [] }))
        )
      )

      const studentSecMap = new Map()
      for (const { section, students: enrolled } of rosters) {
        for (const st of enrolled) {
          studentSecMap.set(st.id, section)
        }
      }

      setBatches(batchList)
      setSections(allSections)
      setAllTeachers(teachersList)
      setSectionByStudentId(studentSecMap)
    } catch {
      // Non-fatal on initial mount; modal surfaces actionable errors on open/submit
    } finally {
      setRefLoading(false)
    }
  }, [isAdmin])

  useEffect(() => {
    loadPlacementRefs()
  }, [loadPlacementRefs])

  const batchById = useMemo(() => {
    const map = new Map()
    for (const b of batches) map.set(b.id, b)
    return map
  }, [batches])

  const teacherById = useMemo(() => {
    const map = new Map()
    for (const t of allTeachers) map.set(t.id, t)
    return map
  }, [allTeachers])

  const sectionsByTeacherId = useMemo(() => {
    const map = new Map()
    for (const sec of sections) {
      if (sec.teacherId == null) continue
      const list = map.get(sec.teacherId) || []
      list.push(sec)
      map.set(sec.teacherId, list)
    }
    return map
  }, [sections])

  const refreshAll = useCallback(async () => {
    refetchStats()
    refetchUsers()
    await loadPlacementRefs()
  }, [refetchStats, refetchUsers, loadPlacementRefs])

  // ─── Student Assignment Modal State ────────────────────────────────────────
  const [studentModal, setStudentModal] = useState({
    open: false,
    student: null,
    batchId: '',
    sectionId: '',
    confirmAction: null, // null | 'move-section' | 'remove-section' | 'update-batch-remove'
    error: '',
    submitting: false,
  })

  const openStudentAssign = (student) => {
    setStudentModal({
      open: true,
      student,
      batchId: student.batchId != null ? String(student.batchId) : '',
      sectionId: '',
      confirmAction: null,
      error: '',
      submitting: false,
    })
  }

  const closeStudentModal = () => {
    if (studentModal.submitting) return
    setStudentModal(m => ({ ...m, open: false, student: null, confirmAction: null, error: '' }))
  }

  const studentCurrentSection = studentModal.student
    ? (sectionByStudentId.get(studentModal.student.id) || null)
    : null
  const studentCurrentBatch = studentModal.student?.batchId != null
    ? (batchById.get(studentModal.student.batchId) || null)
    : null

  const studentBatchSections = useMemo(() => {
    if (!studentModal.batchId) return []
    return sections.filter(s => s.batchId === Number(studentModal.batchId))
  }, [sections, studentModal.batchId])

  const targetStudentSection = useMemo(
    () => studentBatchSections.find(s => s.id === Number(studentModal.sectionId)) || null,
    [studentBatchSections, studentModal.sectionId]
  )

  const studentAlreadyInTarget = Boolean(
    studentModal.student &&
    targetStudentSection &&
    studentCurrentSection?.id === targetStudentSection.id &&
    studentModal.student.batchId === Number(studentModal.batchId)
  )

  const runStudentPlacement = async () => {
    const student = studentModal.student
    const targetBatchIdNum = Number(studentModal.batchId)
    const targetSec = targetStudentSection
    if (!student || !targetBatchIdNum || !targetSec || studentModal.submitting) return

    setStudentModal(m => ({ ...m, submitting: true, error: '' }))
    const targetBatch = batchById.get(targetBatchIdNum)
    const targetBatchLabel = targetBatch ? targetBatch.name : `Batch #${targetBatchIdNum}`
    const needsRemove = Boolean(studentCurrentSection && studentCurrentSection.id !== targetSec.id)
    const needsBatchUpdate = student.batchId !== targetBatchIdNum
    const needsEnroll = !studentCurrentSection || studentCurrentSection.id !== targetSec.id

    let removedOld = false
    let updatedBatch = false

    try {
      if (needsRemove) {
        await sectionService.removeStudent(studentCurrentSection.id, student.id)
        removedOld = true
      }
      if (needsBatchUpdate) {
        await userService.update(student.id, {
          name: student.name,
          email: student.email,
          role: student.role,
          batchId: targetBatchIdNum,
        })
        updatedBatch = true
      }
      if (needsEnroll) {
        await sectionService.enrollStudent(targetSec.id, student.id)
      }

      toast(`${student.name} assigned to ${targetBatchLabel} · ${targetSec.name}`, 'success')
      setStudentModal(m => ({ ...m, open: false, student: null, confirmAction: null, submitting: false }))
      await refreshAll()
    } catch (err) {
      const reason = getApiErrorMessage(err, 'Assignment failed')
      const completed = []
      if (removedOld) completed.push(`removed from ${studentCurrentSection.name}`)
      if (updatedBatch) completed.push(`batch updated to ${targetBatchLabel}`)
      const msg = completed.length > 0
        ? `Partial update: ${student.name} was ${completed.join(' and ')}, but the remaining step failed (${reason}).`
        : reason
      setStudentModal(m => ({ ...m, submitting: false, confirmAction: null, error: msg }))
      await refreshAll()
    }
  }

  const runStudentBatchOnly = async () => {
    const student = studentModal.student
    const targetBatchIdNum = Number(studentModal.batchId)
    if (!student || !targetBatchIdNum || studentModal.submitting) return

    setStudentModal(m => ({ ...m, submitting: true, error: '' }))
    const targetBatch = batchById.get(targetBatchIdNum)
    const targetBatchLabel = targetBatch ? targetBatch.name : `Batch #${targetBatchIdNum}`
    let removedOld = false

    try {
      if (studentCurrentSection && studentCurrentSection.batchId !== targetBatchIdNum) {
        await sectionService.removeStudent(studentCurrentSection.id, student.id)
        removedOld = true
      }
      await userService.update(student.id, {
        name: student.name,
        email: student.email,
        role: student.role,
        batchId: targetBatchIdNum,
      })

      const msg = removedOld
        ? `${student.name} removed from ${studentCurrentSection.name} and moved to ${targetBatchLabel}`
        : `${student.name}'s batch updated to ${targetBatchLabel}`
      toast(msg, 'success')
      setStudentModal(m => ({ ...m, open: false, student: null, confirmAction: null, submitting: false }))
      await refreshAll()
    } catch (err) {
      const reason = getApiErrorMessage(err, 'Batch update failed')
      const msg = removedOld
        ? `Partial update: removed from ${studentCurrentSection.name}, but batch update failed (${reason}).`
        : reason
      setStudentModal(m => ({ ...m, submitting: false, confirmAction: null, error: msg }))
      await refreshAll()
    }
  }

  const runRemoveStudentSection = async () => {
    const student = studentModal.student
    if (!student || !studentCurrentSection || studentModal.submitting) return

    setStudentModal(m => ({ ...m, submitting: true, error: '' }))
    try {
      await sectionService.removeStudent(studentCurrentSection.id, student.id)
      toast(`${student.name} removed from ${studentCurrentSection.name}`, 'info')
      setStudentModal(m => ({ ...m, open: false, student: null, confirmAction: null, submitting: false }))
      await refreshAll()
    } catch (err) {
      setStudentModal(m => ({
        ...m,
        submitting: false,
        confirmAction: null,
        error: getApiErrorMessage(err, 'Failed to remove student from section'),
      }))
      await refreshAll()
    }
  }

  const handleStudentPrimaryClick = () => {
    if (!studentModal.student || !studentModal.batchId || !targetStudentSection || studentAlreadyInTarget) return
    if (studentCurrentSection && studentCurrentSection.id !== targetStudentSection.id) {
      setStudentModal(m => ({ ...m, confirmAction: 'move-section', error: '' }))
      return
    }
    runStudentPlacement()
  }

  const handleStudentBatchOnlyClick = () => {
    if (!studentModal.student || !studentModal.batchId) return
    const targetBatchIdNum = Number(studentModal.batchId)
    if (studentModal.student.batchId === targetBatchIdNum) return
    if (studentCurrentSection && studentCurrentSection.batchId !== targetBatchIdNum) {
      setStudentModal(m => ({ ...m, confirmAction: 'update-batch-remove', error: '' }))
      return
    }
    runStudentBatchOnly()
  }

  // ─── Teacher Assignment Modal State ────────────────────────────────────────
  const [teacherModal, setTeacherModal] = useState({
    open: false,
    teacher: null,
    sectionId: '',
    confirmReplace: false,
    error: '',
    submitting: false,
  })

  const openTeacherAssign = (teacher) => {
    setTeacherModal({
      open: true,
      teacher,
      sectionId: '',
      confirmReplace: false,
      error: '',
      submitting: false,
    })
  }

  const closeTeacherModal = () => {
    if (teacherModal.submitting) return
    setTeacherModal(m => ({ ...m, open: false, teacher: null, confirmReplace: false, error: '' }))
  }

  const teacherAssignedSections = teacherModal.teacher
    ? (sectionsByTeacherId.get(teacherModal.teacher.id) || [])
    : []

  const targetTeacherSection = useMemo(
    () => sections.find(s => s.id === Number(teacherModal.sectionId)) || null,
    [sections, teacherModal.sectionId]
  )

  const targetTeacherSectionBatch = targetTeacherSection
    ? (batchById.get(targetTeacherSection.batchId) || null)
    : null

  const targetSectionCurrentTeacher = targetTeacherSection?.teacherId != null
    ? (teacherById.get(targetTeacherSection.teacherId) || { id: targetTeacherSection.teacherId, name: `Teacher #${targetTeacherSection.teacherId}` })
    : null

  const teacherAlreadyAssigned = Boolean(
    teacherModal.teacher &&
    targetTeacherSection &&
    targetTeacherSection.teacherId === teacherModal.teacher.id
  )

  const runTeacherAssignment = async () => {
    const teacher = teacherModal.teacher
    const sec = targetTeacherSection
    if (!teacher || !sec || teacherModal.submitting) return

    setTeacherModal(m => ({ ...m, submitting: true, error: '' }))
    try {
      await sectionService.update(sec.id, {
        name: sec.name,
        teacherId: teacher.id,
      })
      const batch = batchById.get(sec.batchId)
      toast(`${teacher.name} assigned to ${sec.name}${batch ? ` (${batch.name})` : ''}`, 'success')
      setTeacherModal(m => ({ ...m, open: false, teacher: null, confirmReplace: false, submitting: false }))
      await refreshAll()
    } catch (err) {
      setTeacherModal(m => ({
        ...m,
        submitting: false,
        confirmReplace: false,
        error: getApiErrorMessage(err, 'Failed to assign teacher to section'),
      }))
    }
  }

  const handleTeacherAssignClick = () => {
    if (!teacherModal.teacher || !targetTeacherSection || teacherAlreadyAssigned) return
    if (targetTeacherSection.teacherId != null && targetTeacherSection.teacherId !== teacherModal.teacher.id) {
      setTeacherModal(m => ({ ...m, confirmReplace: true, error: '' }))
      return
    }
    runTeacherAssignment()
  }

  return (
    <div className="space-y-6 animate-slide-up">
      {/* 1. Dashboard Heading & Welcome Area */}
      <div className="rounded-2xl bg-[#FFFEFA] border border-[#E5DCCB] p-5 sm:p-6 shadow-card flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.12em] text-[#A87950]">
            Academic Administration
          </p>
          <h2 className="font-serif text-2xl sm:text-[1.7rem] font-bold text-[#40352B] mt-1">
            Welcome back, {user?.name?.split(' ')[0] ?? 'Administrator'}
          </h2>
          <p className="text-sm text-[#817568] mt-1">
            Oversee user accounts, academic batches, section allocations, and platform activity.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2.5">
          <Link
            to="/admin/users"
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg text-xs font-semibold border border-[#E5DCCB] bg-[#F7F4EC] text-[#40352B] hover:bg-[#F1EBDD] transition-colors"
          >
            <span>Manage Users</span>
            <ArrowRight className="h-3.5 w-3.5" />
          </Link>
          <Link
            to="/admin/sections"
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg text-xs font-semibold bg-[#A87950] hover:bg-walnut-600 text-[#FFFEFA] transition-colors shadow-paper"
          >
            <span>Manage Sections</span>
            <ArrowRight className="h-3.5 w-3.5" />
          </Link>
        </div>
      </div>

      {/* 2. Statistics Cards */}
      <div className="grid grid-cols-2 md:grid-cols-3 xl:grid-cols-6 gap-4">
        {statsLoading ? Array(6).fill(0).map((_, i) => <Skeleton key={i} className="h-24 rounded-xl" />) : <>
          <StatCard label="Total Users"   value={stats?.totalUsers       ?? 0} icon={Users}         color="blue"   />
          <StatCard label="Teachers"      value={stats?.totalTeachers    ?? 0} icon={BookOpen}      color="amber"  />
          <StatCard label="Students"      value={stats?.totalStudents    ?? 0} icon={Users}         color="green"  />
          <StatCard label="Batches"       value={stats?.totalBatches     ?? 0} icon={Layers}        color="violet" />
          <StatCard label="Sections"      value={stats?.totalSections    ?? 0} icon={UsersRound}    color="rose"   />
          <StatCard label="Submissions"   value={stats?.totalSubmissions ?? 0} icon={ClipboardList} color="blue"   />
        </>}
      </div>

      {/* 3. Recent Users (with inline Student/Teacher filter & Assign actions) + Activity Feed */}
      <div className="grid grid-cols-1 xl:grid-cols-3 gap-6">
        <div className="xl:col-span-2">
          <Card>
            <CardHeader>
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="flex items-center gap-3 flex-wrap">
                  <h3 className="font-serif text-base font-semibold text-[#40352B]">
                    Recent Users
                  </h3>
                  {/* Compact Students | Teachers segmented toggle */}
                  <div
                    role="tablist"
                    aria-label="Filter recent users by role"
                    className="inline-flex p-0.5 rounded-lg bg-[#F1EBDD] border border-[#E5DCCB]"
                  >
                    <button
                      type="button"
                      role="tab"
                      aria-selected={recentTab === 'STUDENT'}
                      onClick={() => setRecentTab('STUDENT')}
                      className={`px-2.5 py-1 rounded-md text-xs font-medium transition-all ${
                        recentTab === 'STUDENT'
                          ? 'bg-[#FFFEFA] text-[#40352B] shadow-paper'
                          : 'text-[#817568] hover:text-[#40352B]'
                      }`}
                    >
                      Students
                    </button>
                    <button
                      type="button"
                      role="tab"
                      aria-selected={recentTab === 'TEACHER'}
                      onClick={() => setRecentTab('TEACHER')}
                      className={`px-2.5 py-1 rounded-md text-xs font-medium transition-all ${
                        recentTab === 'TEACHER'
                          ? 'bg-[#FFFEFA] text-[#40352B] shadow-paper'
                          : 'text-[#817568] hover:text-[#40352B]'
                      }`}
                    >
                      Teachers
                    </button>
                  </div>
                </div>
                <Link to="/admin/users" className="text-xs text-[#A87950] hover:underline font-semibold">
                  View all →
                </Link>
              </div>
            </CardHeader>
            {usersLoading
              ? <div className="p-4 space-y-3">{Array(5).fill(0).map((_, i) => <Skeleton key={i} className="h-10 rounded-lg" />)}</div>
              : <div className="divide-y divide-[#E5DCCB]/70">
                  {recentUsers.length === 0
                    ? <p className="px-5 py-8 text-sm text-center text-[#817568]">
                        No {recentTab === 'STUDENT' ? 'students' : 'teachers'} found
                      </p>
                    : recentUsers.map(u => {
                      const isStudentRow = u.role === 'STUDENT'
                      const isTeacherRow = u.role === 'TEACHER'
                      const studentSec = isStudentRow ? sectionByStudentId.get(u.id) : null
                      const studentBatch = isStudentRow && u.batchId != null ? batchById.get(u.batchId) : null
                      const teacherSecs = isTeacherRow ? (sectionsByTeacherId.get(u.id) || []) : []

                      return (
                        <div key={u.id} className="flex items-center gap-3 px-5 py-3.5 hover:bg-[#F7F4EC] transition-colors">
                          <Avatar name={u.name} size="sm" />
                          <div className="flex-1 min-w-0">
                            <p className="text-sm font-medium text-[#40352B] truncate">{u.name}</p>
                            <p className="text-xs text-[#817568] truncate">{u.email}</p>
                          </div>

                          {/* Subtle existing placement indicator */}
                          {!refLoading && isStudentRow && (
                            <div className="hidden md:flex items-center gap-1.5 text-xs text-[#817568] shrink-0">
                              {studentBatch || studentSec ? (
                                <span className="code-chip">
                                  {studentBatch?.name ?? (u.batchId != null ? `Batch #${u.batchId}` : 'No Batch')}
                                  {' · '}
                                  {studentSec?.name ?? 'No Section'}
                                </span>
                              ) : (
                                <span className="text-xs text-amber-600">Unassigned</span>
                              )}
                            </div>
                          )}

                          {!refLoading && isTeacherRow && (
                            <div className="hidden md:flex items-center gap-1.5 text-xs text-[#817568] shrink-0">
                              {teacherSecs.length > 0 ? (
                                <span className="code-chip">
                                  {teacherSecs.length === 1
                                    ? teacherSecs[0].name
                                    : `${teacherSecs.length} sections`}
                                </span>
                              ) : (
                                <span className="text-xs text-amber-600">No section</span>
                              )}
                            </div>
                          )}

                          <span className="text-xs text-[#817568] whitespace-nowrap hidden sm:block">
                            {u.createdAt ? formatDate(u.createdAt) : '—'}
                          </span>

                          {isAdmin && (isStudentRow || isTeacherRow) && (
                            <Button
                              variant="outline"
                              size="xs"
                              icon={UserCheck}
                              onClick={() => isStudentRow ? openStudentAssign(u) : openTeacherAssign(u)}
                              className="shrink-0"
                            >
                              Assign
                            </Button>
                          )}
                        </div>
                      )
                    })
                  }
                </div>
            }
          </Card>
        </div>

        {/* Activity Feed */}
        <Card>
          <CardHeader>
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <Activity className="h-4 w-4 text-[#A87950]" />
                <h3 className="font-serif text-base font-semibold text-[#40352B]">
                  Activity Feed
                </h3>
              </div>
              <Badge variant="default">Sample Preview</Badge>
            </div>
            <p className="text-[11px] text-[#817568] mt-1">
              Static sample entries for layout preview (not live backend events).
            </p>
          </CardHeader>
          <div className="px-5 py-4 space-y-4">
            {recentActivity.map((a, i) => (
              <div key={i} className="flex gap-3">
                <div className={`w-2 h-2 rounded-full mt-1.5 shrink-0 ${
                  a.type === 'success' ? 'bg-[#87947A]' :
                  a.type === 'info'    ? 'bg-[#A87950]' : 'bg-[#C9BEAD]'
                }`} />
                <div>
                  <p className="text-sm text-[#40352B] leading-snug">{a.text}</p>
                  <p className="text-xs text-[#817568] mt-0.5">{a.time}</p>
                </div>
              </div>
            ))}
          </div>
        </Card>
      </div>

      {/* ══════════════════════════════════════════════════════════════════════
          STUDENT ASSIGNMENT MODAL
          ══════════════════════════════════════════════════════════════════════ */}
      <Modal
        open={studentModal.open}
        onClose={closeStudentModal}
        title="Assign Student"
        size="sm"
        footer={
          studentModal.confirmAction ? (
            <>
              <Button
                variant="outline"
                disabled={studentModal.submitting}
                onClick={() => setStudentModal(m => ({ ...m, confirmAction: null }))}
              >
                Back
              </Button>
              <Button
                variant={studentModal.confirmAction === 'remove-section' ? 'danger' : 'primary'}
                loading={studentModal.submitting}
                onClick={() => {
                  if (studentModal.confirmAction === 'move-section') runStudentPlacement()
                  else if (studentModal.confirmAction === 'update-batch-remove') runStudentBatchOnly()
                  else if (studentModal.confirmAction === 'remove-section') runRemoveStudentSection()
                }}
              >
                {studentModal.confirmAction === 'move-section'
                  ? 'Confirm Move'
                  : studentModal.confirmAction === 'update-batch-remove'
                    ? 'Remove & Update Batch'
                    : 'Confirm Removal'}
              </Button>
            </>
          ) : (
            <>
              <Button variant="outline" disabled={studentModal.submitting} onClick={closeStudentModal}>
                Cancel
              </Button>
              {studentModal.student &&
                studentModal.batchId &&
                Number(studentModal.batchId) !== studentModal.student.batchId &&
                !studentModal.sectionId && (
                <Button
                  variant="secondary"
                  loading={studentModal.submitting}
                  onClick={handleStudentBatchOnlyClick}
                >
                  Update Batch
                </Button>
              )}
              <Button
                loading={studentModal.submitting}
                disabled={!studentModal.batchId || !targetStudentSection || studentAlreadyInTarget}
                onClick={handleStudentPrimaryClick}
              >
                {studentCurrentSection && targetStudentSection && studentCurrentSection.id !== targetStudentSection.id
                  ? 'Move & Assign'
                  : studentCurrentSection
                    ? 'Update'
                    : 'Assign'}
              </Button>
            </>
          )
        }
      >
        {studentModal.student && (
          <div className="space-y-4">
            {/* Selected Student summary */}
            <div className="flex items-center gap-3 p-3.5 rounded-xl bg-[#F1EBDD]/70 border border-[#E5DCCB]">
              <Avatar name={studentModal.student.name} size="md" />
              <div className="min-w-0 flex-1">
                <p className="text-sm font-semibold text-[#40352B] truncate">
                  {studentModal.student.name}
                </p>
                <p className="text-xs text-[#817568] truncate">
                  {studentModal.student.email}
                </p>
              </div>
            </div>

            {/* Existing Batch & Section assignment */}
            <div className="grid grid-cols-2 gap-2.5 text-xs">
              <div className="p-2.5 rounded-lg bg-[#F7F4EC] border border-[#E5DCCB]">
                <p className="text-[10px] uppercase tracking-wider text-[#817568] font-semibold">Current Batch</p>
                <p className="font-medium text-[#40352B] mt-0.5 truncate">
                  {studentCurrentBatch
                    ? `${studentCurrentBatch.name} (${studentCurrentBatch.year})`
                    : studentModal.student.batchId != null
                      ? `Batch #${studentModal.student.batchId}`
                      : <span className="text-amber-600">Not assigned</span>}
                </p>
              </div>
              <div className="p-2.5 rounded-lg bg-[#F7F4EC] border border-[#E5DCCB]">
                <p className="text-[10px] uppercase tracking-wider text-[#817568] font-semibold">Current Section</p>
                <p className="font-medium text-[#40352B] mt-0.5 truncate">
                  {studentCurrentSection
                    ? studentCurrentSection.name
                    : <span className="text-amber-600">Not enrolled</span>}
                </p>
              </div>
            </div>

            {/* Error banner */}
            {studentModal.error && (
              <div className="flex items-start gap-2 p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-700">
                <AlertCircle className="h-4 w-4 text-rose-500 shrink-0 mt-0.5" />
                <p className="leading-snug">{studentModal.error}</p>
              </div>
            )}

            {studentModal.confirmAction ? (
              <div className="rounded-xl border border-amber-200 bg-amber-50 p-3.5 text-xs text-amber-900 space-y-2">
                {studentModal.confirmAction === 'move-section' && (
                  <>
                    <p className="font-semibold">Confirm Section Transfer</p>
                    <p>
                      <strong>{studentModal.student.name}</strong> is currently enrolled in{' '}
                      <span className="code-chip">{studentCurrentSection?.name}</span>. Each student can belong to only one section at a time.
                    </p>
                    <p>
                      Confirm removing from <strong>{studentCurrentSection?.name}</strong> and enrolling into{' '}
                      <strong>{targetStudentSection?.name}</strong>?
                    </p>
                  </>
                )}
                {studentModal.confirmAction === 'update-batch-remove' && (
                  <>
                    <p className="font-semibold">Confirm Batch Change</p>
                    <p>
                      Changing <strong>{studentModal.student.name}</strong>&apos;s batch without picking a new section will first remove them from{' '}
                      <span className="code-chip">{studentCurrentSection?.name}</span>.
                    </p>
                  </>
                )}
                {studentModal.confirmAction === 'remove-section' && (
                  <>
                    <p className="font-semibold">Confirm Section Removal</p>
                    <p>
                      Remove <strong>{studentModal.student.name}</strong> from{' '}
                      <span className="code-chip">{studentCurrentSection?.name}</span>? Their batch assignment will stay intact.
                    </p>
                  </>
                )}
              </div>
            ) : (
              <>
                {/* Batch dropdown */}
                <Select
                  label="Batch"
                  value={studentModal.batchId}
                  disabled={studentModal.submitting || batches.length === 0}
                  onChange={e => setStudentModal(m => ({
                    ...m,
                    batchId: e.target.value,
                    sectionId: '', // clear incompatible section & never auto-select
                    error: '',
                  }))}
                >
                  <option value="">
                    {batches.length > 0 ? '— Select batch —' : '— No batches available —'}
                  </option>
                  {batches.map(b => (
                    <option key={b.id} value={b.id}>
                      {b.name} ({b.year})
                    </option>
                  ))}
                </Select>

                {/* Section dropdown filtered by Batch */}
                <Select
                  label="Section"
                  value={studentModal.sectionId}
                  disabled={!studentModal.batchId || studentModal.submitting || studentBatchSections.length === 0}
                  onChange={e => setStudentModal(m => ({ ...m, sectionId: e.target.value, error: '' }))}
                >
                  <option value="">
                    {!studentModal.batchId
                      ? '— Select a batch first —'
                      : studentBatchSections.length === 0
                        ? '— No sections in this batch —'
                        : '— Select section —'}
                  </option>
                  {studentBatchSections.map(sec => (
                    <option key={sec.id} value={sec.id}>
                      {sec.name} ({sec.studentCount ?? 0} students)
                    </option>
                  ))}
                </Select>

                {studentAlreadyInTarget && (
                  <p className="text-xs text-sage-700">
                    This student is already assigned to {targetStudentSection?.name}.
                  </p>
                )}

                {studentCurrentSection && (
                  <div className="pt-1 flex justify-end">
                    <button
                      type="button"
                      disabled={studentModal.submitting}
                      onClick={() => setStudentModal(m => ({ ...m, confirmAction: 'remove-section', error: '' }))}
                      className="inline-flex items-center gap-1 text-xs font-medium text-rose-600 hover:underline disabled:opacity-50"
                    >
                      <UserMinus className="h-3.5 w-3.5" />
                      <span>Remove from {studentCurrentSection.name}</span>
                    </button>
                  </div>
                )}
              </>
            )}
          </div>
        )}
      </Modal>

      {/* ══════════════════════════════════════════════════════════════════════
          TEACHER ASSIGNMENT MODAL
          ══════════════════════════════════════════════════════════════════════ */}
      <Modal
        open={teacherModal.open}
        onClose={closeTeacherModal}
        title="Assign Teacher"
        size="sm"
        footer={
          teacherModal.confirmReplace ? (
            <>
              <Button
                variant="outline"
                disabled={teacherModal.submitting}
                onClick={() => setTeacherModal(m => ({ ...m, confirmReplace: false }))}
              >
                Back
              </Button>
              <Button
                loading={teacherModal.submitting}
                onClick={runTeacherAssignment}
              >
                Confirm Replace
              </Button>
            </>
          ) : (
            <>
              <Button variant="outline" disabled={teacherModal.submitting} onClick={closeTeacherModal}>
                Cancel
              </Button>
              <Button
                loading={teacherModal.submitting}
                disabled={!targetTeacherSection || teacherAlreadyAssigned}
                onClick={handleTeacherAssignClick}
              >
                {targetTeacherSection?.teacherId != null && !teacherAlreadyAssigned ? 'Update' : 'Assign'}
              </Button>
            </>
          )
        }
      >
        {teacherModal.teacher && (
          <div className="space-y-4">
            {/* Selected Teacher summary */}
            <div className="flex items-center gap-3 p-3.5 rounded-xl bg-[#F1EBDD]/70 border border-[#E5DCCB]">
              <Avatar name={teacherModal.teacher.name} size="md" />
              <div className="min-w-0 flex-1">
                <p className="text-sm font-semibold text-[#40352B] truncate">
                  {teacherModal.teacher.name}
                </p>
                <p className="text-xs text-[#817568] truncate">
                  {teacherModal.teacher.email}
                </p>
              </div>
            </div>

            {/* Current assigned sections (Batch derived from section) */}
            <div className="p-3 rounded-lg bg-[#F7F4EC] border border-[#E5DCCB] text-xs space-y-1.5">
              <p className="text-[10px] uppercase tracking-wider text-[#817568] font-semibold">
                Current Assigned Section{teacherAssignedSections.length !== 1 ? 's' : ''}
              </p>
              {teacherAssignedSections.length === 0 ? (
                <p className="text-amber-600 font-medium">No section assigned</p>
              ) : (
                <div className="flex flex-wrap gap-1.5">
                  {teacherAssignedSections.map(sec => {
                    const b = batchById.get(sec.batchId)
                    return (
                      <span key={sec.id} className="code-chip">
                        {sec.name}{b ? ` · ${b.name}` : ''}
                      </span>
                    )
                  })}
                </div>
              )}
            </div>

            {/* Error banner */}
            {teacherModal.error && (
              <div className="flex items-start gap-2 p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-700">
                <AlertCircle className="h-4 w-4 text-rose-500 shrink-0 mt-0.5" />
                <p className="leading-snug">{teacherModal.error}</p>
              </div>
            )}

            {teacherModal.confirmReplace ? (
              <div className="rounded-xl border border-amber-200 bg-amber-50 p-3.5 text-xs text-amber-900 space-y-2">
                <p className="font-semibold">Confirm Teacher Replacement</p>
                <p>
                  Section <span className="code-chip">{targetTeacherSection?.name}</span>
                  {targetTeacherSectionBatch ? ` (${targetTeacherSectionBatch.name})` : ''} is currently assigned to{' '}
                  <strong>{targetSectionCurrentTeacher?.name}</strong>.
                </p>
                <p>
                  Replace with <strong>{teacherModal.teacher.name}</strong>?
                </p>
              </div>
            ) : (
              <>
                {/* Section dropdown only — Teacher's Batch is determined by the selected Section */}
                <Select
                  label="Section"
                  value={teacherModal.sectionId}
                  disabled={teacherModal.submitting || sections.length === 0}
                  onChange={e => setTeacherModal(m => ({ ...m, sectionId: e.target.value, error: '' }))}
                >
                  <option value="">
                    {sections.length > 0 ? '— Select section —' : '— No sections available —'}
                  </option>
                  {sections.map(sec => {
                    const b = batchById.get(sec.batchId)
                    const currentT = sec.teacherId != null ? teacherById.get(sec.teacherId) : null
                    return (
                      <option key={sec.id} value={sec.id}>
                        {sec.name}{b ? ` (${b.name})` : ''} — {currentT ? `Assigned: ${currentT.name}` : 'Unassigned'}
                      </option>
                    )
                  })}
                </Select>

                {targetTeacherSection && (
                  <div className="p-3 rounded-lg bg-[#F1EBDD]/60 border border-[#E5DCCB] text-xs space-y-1">
                    <div className="flex items-center justify-between">
                      <span className="text-[#817568]">Section Batch</span>
                      <span className="font-medium text-[#40352B]">
                        {targetTeacherSectionBatch
                          ? `${targetTeacherSectionBatch.name} (${targetTeacherSectionBatch.year})`
                          : `Batch #${targetTeacherSection.batchId}`}
                      </span>
                    </div>
                    <div className="flex items-center justify-between">
                      <span className="text-[#817568]">Current Teacher</span>
                      <span className="font-medium text-[#40352B]">
                        {targetSectionCurrentTeacher ? targetSectionCurrentTeacher.name : 'Unassigned'}
                      </span>
                    </div>
                    {teacherAlreadyAssigned && (
                      <p className="text-sage-700 pt-1">
                        {teacherModal.teacher.name} is already assigned to this section.
                      </p>
                    )}
                  </div>
                )}
              </>
            )}
          </div>
        )}
      </Modal>
    </div>
  )
}
