import { create } from 'zustand'
import type { User } from '@/types/api'

type Status = 'loading' | 'authenticated' | 'anonymous'

interface AuthState {
  status: Status
  accessToken: string | null // memory only: never persisted to storage
  user: User | null
  setSession: (accessToken: string, user: User) => void
  setUser: (user: User) => void
  clear: () => void
}

export const useAuthStore = create<AuthState>((set) => ({
  status: 'loading',
  accessToken: null,
  user: null,
  setSession: (accessToken, user) => set({ status: 'authenticated', accessToken, user }),
  setUser: (user) => set({ user }),
  clear: () => set({ status: 'anonymous', accessToken: null, user: null }),
}))
