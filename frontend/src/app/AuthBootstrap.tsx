import { useEffect, type ReactNode } from 'react'
import { refreshSession } from '@/services/apiClient'

/** On first load, try to restore the session from the HttpOnly refresh cookie. */
export function AuthBootstrap({ children }: { children: ReactNode }) {
  useEffect(() => {
    void refreshSession() // single-flight, safe under StrictMode
  }, [])
  return <>{children}</>
}
