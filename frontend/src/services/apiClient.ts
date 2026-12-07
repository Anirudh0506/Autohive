import axios, { AxiosError, type AxiosRequestConfig } from 'axios'
import { useAuthStore } from '@/store/authStore'
import type { ApiEnvelope, ApiErrorEnvelope, AuthResponse } from '@/types/api'
import { ApiRequestError } from './errors'

export const http = axios.create({
  baseURL: '/api/v1',
  withCredentials: true, // refresh cookie
  headers: { 'Content-Type': 'application/json' },
  timeout: 20_000,
})

http.interceptors.request.use((config) => {
  const token = useAuthStore.getState().accessToken
  if (token) config.headers.set('Authorization', `Bearer ${token}`)
  return config
})

/** Auth endpoints that must never trigger a silent refresh-and-retry. */
const NO_REFRESH = ['/auth/login', '/auth/register', '/auth/refresh', '/auth/logout', '/auth/otp/login/verify']

let refreshInFlight: Promise<AuthResponse | null> | null = null

/**
 * Exchanges the HttpOnly refresh cookie for a new access token. Single-flight: concurrent callers (StrictMode double
 * effects, parallel 401s) share one request, because refresh tokens rotate and a second use would look like token theft.
 */
export function refreshSession(): Promise<AuthResponse | null> {
  if (!refreshInFlight) {
    refreshInFlight = axios
      .post<ApiEnvelope<AuthResponse>>('/api/v1/auth/refresh', null, { withCredentials: true, timeout: 20_000 })
      .then((res) => {
        const session = res.data.data
        useAuthStore.getState().setSession(session.accessToken, session.user)
        return session
      })
      .catch(() => {
        useAuthStore.getState().clear()
        return null
      })
      .finally(() => {
        refreshInFlight = null
      })
  }
  return refreshInFlight
}

http.interceptors.response.use(
  (res) => res,
  async (error: AxiosError<ApiErrorEnvelope>) => {
    const original = error.config as (AxiosRequestConfig & { _retried?: boolean }) | undefined
    const status = error.response?.status

    if (status === 401 && original && !original._retried && !NO_REFRESH.some((p) => original.url?.startsWith(p))) {
      original._retried = true
      const session = await refreshSession()
      if (session) return http(original)
    }
    return Promise.reject(toApiError(error))
  },
)

function toApiError(error: AxiosError<ApiErrorEnvelope>): ApiRequestError {
  const body = error.response?.data
  if (body && typeof body === 'object' && 'error' in body && body.error) {
    return new ApiRequestError(body.error.code, body.error.message, error.response!.status, body.error.details ?? [], body.error.traceId)
  }
  if (error.code === 'ECONNABORTED') return new ApiRequestError('TIMEOUT', 'The request timed out. Please try again.', 0)
  if (!error.response) return new ApiRequestError('NETWORK', 'Cannot reach the server. Check your connection.', 0)
  return new ApiRequestError('UNKNOWN', 'Unexpected error', error.response.status)
}

/** Helpers that unwrap the `{ success, data }` envelope. */
export async function get<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
  return (await http.get<ApiEnvelope<T>>(url, config)).data.data
}

export async function post<T = void>(url: string, body?: unknown, config?: AxiosRequestConfig): Promise<T> {
  return (await http.post<ApiEnvelope<T>>(url, body, config)).data?.data as T
}

export async function patch<T>(url: string, body?: unknown): Promise<T> {
  return (await http.patch<ApiEnvelope<T>>(url, body)).data.data
}
