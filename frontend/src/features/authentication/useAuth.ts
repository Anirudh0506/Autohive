import { useQueryClient } from '@tanstack/react-query'
import { useCallback } from 'react'
import { useAuthStore } from '@/store/authStore'
import type { AuthResponse } from '@/types/api'
import { authApi } from './api'

/** Session helpers shared by pages. Reads state from the store; mutates it only through these functions. */
export function useAuth() {
  const status = useAuthStore((s) => s.status)
  const user = useAuthStore((s) => s.user)
  const queryClient = useQueryClient()

  const startSession = useCallback((res: AuthResponse) => {
    useAuthStore.getState().setSession(res.accessToken, res.user)
  }, [])

  const logout = useCallback(async () => {
    try {
      await authApi.logout()
    } finally {
      useAuthStore.getState().clear()
      queryClient.clear()
    }
  }, [queryClient])

  return { status, user, isAuthenticated: status === 'authenticated', startSession, logout }
}
