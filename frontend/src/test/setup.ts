import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterAll, afterEach, beforeAll } from 'vitest'
import { useAuthStore } from '@/store/authStore'
import { useToastStore } from '@/store/toastStore'
import { server } from './server'

beforeAll(() => server.listen({ onUnhandledRequest: 'error' }))
afterEach(() => {
  cleanup()
  server.resetHandlers()
  useAuthStore.setState({ status: 'loading', accessToken: null, user: null })
  useToastStore.setState({ toasts: [] })
})
afterAll(() => server.close())
