import { Navigate, useLocation } from 'react-router-dom'
import { useAuth } from '../../context/useAuth'
import { Spinner } from '../ui/index.jsx'
import { getRoleHomePath, hasCoordinatorAuthority } from '../../utils'

export default function ProtectedRoute({ children, allowedRoles, requireCoordinator = false }) {
  const { user, loading, isAuthenticated } = useAuth()
  const location = useLocation()

  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-[#F7F4EC]">
        <Spinner size="lg" />
      </div>
    )
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location }} replace />
  }

  if (requireCoordinator && !hasCoordinatorAuthority(user)) {
    return <Navigate to={getRoleHomePath(user)} replace />
  }

  if (allowedRoles && !allowedRoles.includes(user?.role)) {
    return <Navigate to={getRoleHomePath(user)} replace />
  }

  return children
}
