import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import AIOrb from './AIOrb'

/** Sends signed-out visitors to /login and blocks pages above the user's role. */
export default function ProtectedRoute({ role }) {
  const { user, checking, can } = useAuth()
  const location = useLocation()
  if (checking) {
    return (
      <div className="grid min-h-screen place-items-center">
        <AIOrb size={90} label="Loading" />
      </div>
    )
  }
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />
  if (role && !can(role)) return <Navigate to="/app" replace />
  return <Outlet />
}
