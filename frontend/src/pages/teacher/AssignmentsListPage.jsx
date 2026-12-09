import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Plus, Pencil, Trash2, BookOpen, FileCode2 } from 'lucide-react'
import Button from '../../components/ui/Button'
import { Card } from '../../components/ui/index.jsx'
import DataTable from '../../components/ui/DataTable'
import ErrorState from '../../components/ui/ErrorState'
import { SearchInput } from '../../components/forms'
import { useToast } from '../../components/ui/useToast'
import { statusColor, formatDate } from '../../utils'
import Modal from '../../components/ui/Modal'
import { useFetch, useMutation, useDebounce } from '../../hooks'
import { assignmentService } from '../../services'
import { getLanguageName } from '../../utils/dataHelpers'
import Skeleton from '../../components/ui/Skeleton'

export default function AssignmentsListPage() {
  const toast = useToast()
  const [search, setSearch]         = useState('')
  const [filterStatus, setFilterStatus] = useState('ALL')
  const [page, setPage]             = useState(0)
  const [deleteModal, setDeleteModal]   = useState({ open: false, item: null })
  const debouncedSearch = useDebounce(search, 400)

  const params = { page, size: 20, ...(filterStatus !== 'ALL' && { status: filterStatus }) }
  const { data: assignmentsPage, loading, error, errorStatus, refetch } = useFetch(
    () => assignmentService.getAll(params).then(r => r.data),
    [page, filterStatus]
  )
  const assignments = assignmentsPage?.content ?? []

  const filtered = assignments.filter(a =>
    (a.title ?? '').toLowerCase().includes(debouncedSearch.toLowerCase())
  )

  const { mutate: deleteAssignment, loading: deleting } = useMutation(
    (id) => assignmentService.delete(id)
  )
  const { mutate: publishAssignment } = useMutation(
    (id) => assignmentService.publish(id)
  )

  const handleDelete = async () => {
    try {
      await deleteAssignment(deleteModal.item.id)
      toast('Assignment deleted', 'info')
      setDeleteModal({ open: false, item: null })
      refetch()
    } catch (e) {
      toast(e.message || 'Cannot delete a published assignment with submissions', 'error')
    }
  }

  const handlePublish = async (id) => {
    try {
      await publishAssignment(id)
      toast('Assignment published!', 'success')
      refetch()
    } catch (e) { toast(e.message, 'error') }
  }

  const columns = [
    {
      key: 'title', label: 'Assignment', sortable: true,
      render: (val, row) => (
        <div>
          <p className="font-medium text-[#40352B]">{val}</p>
          <p className="text-xs text-[#817568] truncate max-w-xs">{row.description?.split('\n')[0]}</p>
        </div>
      )
    },
    { key: 'languageId', label: 'Language', render: val => <span className="code-chip">{getLanguageName(val)}</span> },
    { key: 'maxScore',   label: 'Max Score', render: val => <span className="font-mono text-sm">{val}</span> },
    { key: 'status', label: 'Status',
      render: val => (
        <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${statusColor[val]}`}>{val}</span>
      )
    },
    { key: 'sectionIds', label: 'Sections',
      render: val => val?.length
        ? val.map(s => <span key={s} className="code-chip mr-1">#{s}</span>)
        : <span className="text-[#817568] text-xs">—</span>
    },
    { key: 'dueDate', label: 'Due', sortable: true, render: val => val ? formatDate(val) : '—' },
    {
      key: 'actions', label: '',
      render: (_, row) => (
        <div className="flex gap-1 justify-end items-center">
          <Link to={`/teacher/submissions?assignmentId=${row.id}`} onClick={e => e.stopPropagation()}>
            <Button size="xs" variant="outline" icon={FileCode2}>
              View Submissions
            </Button>
          </Link>
          {row.status === 'DRAFT' && (
            <Button size="xs" variant="outline" onClick={e => { e.stopPropagation(); handlePublish(row.id) }}>
              Publish
            </Button>
          )}
          <Link to={`/teacher/assignments/${row.id}/edit`} onClick={e => e.stopPropagation()} aria-label={`Edit ${row.title}`}>
            <button type="button" aria-label={`Edit ${row.title}`} className="p-1.5 rounded-md hover:bg-[#F1EBDD] text-[#817568] hover:text-[#A87950] transition-colors">
              <Pencil className="h-3.5 w-3.5" />
            </button>
          </Link>
          {row.status === 'DRAFT' && (
            <button
              type="button"
              aria-label={`Delete ${row.title}`}
              onClick={e => { e.stopPropagation(); setDeleteModal({ open: true, item: row }) }}
              className="p-1.5 rounded-md hover:bg-rose-50 text-[#817568] hover:text-rose-500 transition-colors">
              <Trash2 className="h-3.5 w-3.5" />
            </button>
          )}
        </div>
      )
    },
  ]

  return (
    <div className="space-y-5 animate-slide-up">
      <div className="flex items-center justify-between gap-3 flex-wrap">
        <div className="flex items-center gap-3 flex-wrap">
          <SearchInput value={search} onChange={setSearch} placeholder="Search assignments..." className="max-w-xs" />
          <div className="flex gap-1.5 flex-wrap">
            {['ALL', 'DRAFT', 'PUBLISHED'].map(s => (
              <button key={s} type="button" onClick={() => { setFilterStatus(s); setPage(0) }}
                className={`px-3 py-1.5 rounded-lg text-xs font-medium transition-colors ${
                  filterStatus === s ? 'bg-[#A87950] text-[#FFFEFA]'
                  : 'bg-[#F1EBDD] border border-[#E5DCCB] text-[#40352B] hover:bg-[#E5DCCB]/70'
                }`}>{s}</button>
            ))}
          </div>
        </div>
        <Link to="/teacher/assignments/new">
          <Button icon={Plus}>New Assignment</Button>
        </Link>
      </div>

      {error ? (
        <ErrorState status={errorStatus} message={error} onRetry={refetch} />
      ) : (
        <Card>
          {loading
            ? <div className="p-4 space-y-3">{Array(5).fill(0).map((_, i) => <Skeleton key={i} className="h-12 rounded-lg" />)}</div>
            : <DataTable
                columns={columns}
                data={filtered}
                emptyIcon={BookOpen}
                emptyTitle="No assignments yet"
                emptyDescription="Create your first coding assignment to get started"
                pagination={{
                  page: assignmentsPage?.number ?? page,
                  totalPages: assignmentsPage?.totalPages ?? 1,
                  totalElements: assignmentsPage?.totalElements,
                  onPageChange: setPage,
                }}
              />
          }
        </Card>
      )}

      <Modal open={deleteModal.open} onClose={() => setDeleteModal({ open: false, item: null })}
        title="Delete Assignment" size="sm"
        footer={<>
          <Button variant="outline" onClick={() => setDeleteModal({ open: false, item: null })}>Cancel</Button>
          <Button variant="danger" loading={deleting} onClick={handleDelete}>Delete</Button>
        </>}
      >
        <p className="text-sm text-[#817568]">
          Delete <strong className="text-[#40352B]">{deleteModal.item?.title}</strong>? Only DRAFT assignments can be deleted.
        </p>
      </Modal>
    </div>
  )
}
