import { HttpResponse, http as mswHttp } from 'msw'
import { describe, expect, it } from 'vitest'
import { useAuthStore } from '@/store/authStore'
import { apiError, authResponse } from '@/test/fixtures'
import { server } from '@/test/server'
import { get } from './apiClient'
import { ApiRequestError } from './errors'

describe('apiClient', () => {
  it('attaches the bearer token and unwraps the envelope', async () => {
    useAuthStore.getState().setSession('tok-123', authResponse().data.user)
    let header: string | null = null
    server.use(
      mswHttp.get('*/api/v1/ping', ({ request }) => {
        header = request.headers.get('authorization')
        return HttpResponse.json({ success: true, data: { pong: true } })
      }),
    )
    await expect(get('/ping')).resolves.toEqual({ pong: true })
    expect(header).toBe('Bearer tok-123')
  })

  it('refreshes once on 401 and retries the original request with the new token', async () => {
    useAuthStore.getState().setSession('expired', authResponse().data.user)
    let refreshCalls = 0
    server.use(
      mswHttp.post('*/api/v1/auth/refresh', () => {
        refreshCalls++
        return HttpResponse.json(authResponse({ accessToken: 'fresh' }))
      }),
      mswHttp.get('*/api/v1/secure', ({ request }) =>
        request.headers.get('authorization') === 'Bearer fresh'
          ? HttpResponse.json({ success: true, data: 'ok' })
          : HttpResponse.json(apiError('UNAUTHENTICATED', 'Authentication required'), { status: 401 }),
      ),
    )
    await expect(get('/secure')).resolves.toBe('ok')
    expect(refreshCalls).toBe(1)
    expect(useAuthStore.getState().accessToken).toBe('fresh')
  })

  it('shares one refresh call between concurrent 401s (refresh tokens rotate, so double use looks like theft)', async () => {
    useAuthStore.getState().setSession('expired', authResponse().data.user)
    let refreshCalls = 0
    server.use(
      mswHttp.post('*/api/v1/auth/refresh', async () => {
        refreshCalls++
        await new Promise((r) => setTimeout(r, 30))
        return HttpResponse.json(authResponse({ accessToken: 'fresh' }))
      }),
      mswHttp.get('*/api/v1/secure/:n', ({ request }) =>
        request.headers.get('authorization') === 'Bearer fresh'
          ? HttpResponse.json({ success: true, data: 'ok' })
          : HttpResponse.json(apiError('UNAUTHENTICATED', 'x'), { status: 401 }),
      ),
    )
    await Promise.all([get('/secure/1'), get('/secure/2'), get('/secure/3')])
    expect(refreshCalls).toBe(1)
  })

  it('clears the session and surfaces the error when refresh fails', async () => {
    useAuthStore.getState().setSession('expired', authResponse().data.user)
    server.use(
      mswHttp.post('*/api/v1/auth/refresh', () => HttpResponse.json(apiError('REFRESH_TOKEN_INVALID', 'Session expired'), { status: 401 })),
      mswHttp.get('*/api/v1/secure', () => HttpResponse.json(apiError('UNAUTHENTICATED', 'Authentication required'), { status: 401 })),
    )
    await expect(get('/secure')).rejects.toMatchObject({ code: 'UNAUTHENTICATED', status: 401 })
    expect(useAuthStore.getState().status).toBe('anonymous')
    expect(useAuthStore.getState().accessToken).toBeNull()
  })

  it('does not try to refresh when login itself returns 401', async () => {
    let refreshCalls = 0
    server.use(
      mswHttp.post('*/api/v1/auth/refresh', () => {
        refreshCalls++
        return HttpResponse.json(authResponse())
      }),
      mswHttp.post('*/api/v1/auth/login', () => HttpResponse.json(apiError('INVALID_CREDENTIALS', 'Incorrect email/mobile or password'), { status: 401 })),
    )
    const { authApi } = await import('@/features/authentication/api')
    await expect(authApi.login({ identifier: 'a@b.com', password: 'x' })).rejects.toMatchObject({ code: 'INVALID_CREDENTIALS' })
    expect(refreshCalls).toBe(0)
  })

  it('maps server field errors and network failures to ApiRequestError', async () => {
    server.use(
      mswHttp.get('*/api/v1/bad', () =>
        HttpResponse.json(apiError('VALIDATION_FAILED', 'Validation failed', [{ field: 'email', message: 'Enter a valid email address' }]), { status: 400 }),
      ),
      mswHttp.get('*/api/v1/down', () => HttpResponse.error()),
    )
    const err = (await get('/bad').catch((e: unknown) => e)) as ApiRequestError
    expect(err).toBeInstanceOf(ApiRequestError)
    expect(err.fieldMessage('email')).toBe('Enter a valid email address')
    await expect(get('/down')).rejects.toMatchObject({ code: 'NETWORK' })
  })
})
