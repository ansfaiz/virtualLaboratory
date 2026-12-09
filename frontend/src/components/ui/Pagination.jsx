import { ChevronLeft, ChevronRight } from 'lucide-react'
import Button from './Button'

export default function Pagination({ page = 0, totalPages = 1, totalElements, onPageChange }) {
  if (!totalPages || totalPages <= 1) return null

  const current = Math.max(0, Math.min(page, totalPages - 1))

  return (
    <div className="flex items-center justify-between gap-3 px-4 py-3 border-t border-[#E5DCCB] bg-[#F7F4EC]/60 flex-wrap">
      <p className="text-xs text-[#817568]">
        Page <span className="font-semibold text-[#40352B]">{current + 1}</span> of{' '}
        <span className="font-semibold text-[#40352B]">{totalPages}</span>
        {totalElements != null && (
          <span> · {totalElements} total</span>
        )}
      </p>
      <div className="flex items-center gap-1.5">
        <Button
          size="xs"
          variant="outline"
          icon={ChevronLeft}
          disabled={current === 0}
          onClick={() => onPageChange(current - 1)}
          aria-label="Previous page"
        >
          Previous
        </Button>
        <Button
          size="xs"
          variant="outline"
          icon={ChevronRight}
          iconPos="right"
          disabled={current >= totalPages - 1}
          onClick={() => onPageChange(current + 1)}
          aria-label="Next page"
        >
          Next
        </Button>
      </div>
    </div>
  )
}
