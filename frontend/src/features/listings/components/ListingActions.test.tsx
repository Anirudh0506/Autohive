import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import { beforeEach, describe, expect, it } from 'vitest'
import { useCompareStore } from '@/store/compareStore'
import { useAuthStore } from '@/store/authStore'
import { listing } from '@/test/listings'
import { renderRoutes } from '@/test/renderWithProviders'
import { server } from '@/test/server'
import { testUser } from '@/test/fixtures'
import type { ListingDetail } from '@/types/listing'
import { ListingActions } from './ListingActions'

const detail = { summary: listing(), description: null, colour: null, registrationRto: null, registrationYear: 2021, specs: { engineCc: null, mileageKmpl: null, powerPs: null, seats: 5, safetyFeatures: [], features: [] }, images: [], trust: [], conditionNotes: null, viewCount: 0, inspectionScore: null } as ListingDetail

const routes = [{ path: '/cars/l1', element: <ListingActions detail={detail} /> }, { path: '/login', element: <h1>Login page</h1> }]

describe('ListingActions', () => {
  beforeEach(() => useCompareStore.getState().clear())

  it('sends anonymous visitors to sign in instead of opening a form', async () => {
    useAuthStore.getState().clear()
    renderRoutes(routes, ['/cars/l1'])
    await userEvent.click(screen.getByRole('button', { name: /Contact seller/ }))
    expect(await screen.findByRole('heading', { name: 'Login page' })).toBeInTheDocument()
  })

  it('validates and sends an enquiry for a signed-in buyer', async () => {
    useAuthStore.getState().setSession('t', testUser)
    let body: unknown = null
    server.use(http.post('*/api/v1/listings/l1/enquiries', async ({ request }) => { body = await request.json(); return HttpResponse.json({ success: true, data: {} }, { status: 201 }) }))
    renderRoutes(routes, ['/cars/l1'])
    await userEvent.click(screen.getByRole('button', { name: /Contact seller/ }))
    await userEvent.click(await screen.findByRole('button', { name: 'Send message' }))
    expect(await screen.findByText('Write a short message for the seller')).toBeInTheDocument()
    expect(body).toBeNull()
    await userEvent.type(screen.getByLabelText('Message'), 'Is the car still available?')
    await userEvent.click(screen.getByRole('button', { name: 'Send message' }))
    await waitFor(() => expect(body).toEqual({ kind: 'ENQUIRY', message: 'Is the car still available?' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
  })

  it('a callback needs no message', async () => {
    useAuthStore.getState().setSession('t', testUser)
    let body: unknown = null
    server.use(http.post('*/api/v1/listings/l1/enquiries', async ({ request }) => { body = await request.json(); return HttpResponse.json({ success: true, data: {} }, { status: 201 }) }))
    renderRoutes(routes, ['/cars/l1'])
    await userEvent.click(screen.getByRole('button', { name: /Callback/ }))
    await userEvent.click(await screen.findByRole('button', { name: 'Request callback' }))
    await waitFor(() => expect(body).toEqual({ kind: 'CALLBACK' }))
  })

  it('shows the server error when a test drive request is refused', async () => {
    useAuthStore.getState().setSession('t', testUser)
    server.use(http.post('*/api/v1/listings/l1/test-drives', () => HttpResponse.json({ success: false, error: { code: 'CONFLICT', message: 'You already have an open test-drive request for this car' } }, { status: 409 })))
    renderRoutes(routes, ['/cars/l1'])
    await userEvent.click(screen.getByRole('button', { name: /Test drive/ }))
    const when = await screen.findByLabelText('Preferred date and time')
    const d = new Date(Date.now() + 48 * 3600_000)
    const p = (n: number) => String(n).padStart(2, '0')
    await userEvent.type(when, `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T10:00`)
    await userEvent.click(screen.getByRole('button', { name: 'Request test drive' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('already have an open test-drive request')
  })

  it('compare toggles and the tray store reflects it', async () => {
    useAuthStore.getState().clear()
    renderRoutes(routes, ['/cars/l1'])
    await userEvent.click(screen.getByRole('button', { name: /^Compare$/ }))
    expect(useCompareStore.getState().items.map((i) => i.id)).toEqual(['l1'])
    await userEvent.click(screen.getByRole('button', { name: /Added/ }))
    expect(useCompareStore.getState().items).toHaveLength(0)
  })

  it("does not offer contact actions on the seller's own listing", () => {
    useAuthStore.getState().setSession('t', { ...testUser, id: 's1' })
    renderRoutes(routes, ['/cars/l1'])
    expect(screen.queryByRole('button', { name: /Contact seller/ })).toBeNull()
    expect(screen.getByText(/This is your listing/)).toBeInTheDocument()
  })
})
