import { cn } from '../../utils'

// Animated loading skeleton — used as placeholder while data is loading
export default function Skeleton({ className }) {
  return (
    <div className={cn('animate-pulse bg-[#EAE2D1] rounded-md', className)} />
  )
}
