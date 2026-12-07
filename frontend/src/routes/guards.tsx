import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { PageSpinner } from '@/components/ui/Spinner'
import { useAuthStore } from '@/store/authStore'
import type { Role } from '@/types/api'

/** Redirects anonymous visitors to /login and remembers where they were going. */
export function RequireAuth() {
  const status = useAuthStore((s) => s.status)
  const location = useLocation()
  if (status === 'loading') return <PageSpinner label="Checking your session" />
  if (status === 'anonymous') return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />
  return <Outlet />
}

/**
 * UI-level gate only. The backend enforces the same rules on every request, so this exists purely to avoid showing
 * screens a user cannot use.
 */
export function RequireRole({ roles }: { roles: Role[] }) {
  const user = useAuthStore((s) => s.user)
  if (!user) return null
  if (!roles.some((r) => user.roles.includes(r))) return <Navigate to="/account" replace />
  return <Outlet />
}

/** Keeps signed-in users away from login/register. */
export function GuestOnly() {
  const status = useAuthStore((s) => s.status)
  if (status === 'loading') return <PageSpinner />
  if (status === 'authenticated') return <Navigate to="/account" replace />
  return <Outlet />
}
