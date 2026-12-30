import { screen } from '@testing-library/react'
import { HttpResponse, delay, http } from 'msw'
import { describe, expect, it } from 'vitest'
import { renderRoutes } from '@/test/renderWithProviders'
import { server } from '@/test/server'
import type { SellerListing } from '@/types/sell'
import SellWizardPage from './SellWizardPage'
import { listing as listingSummary } from '@/test/listings'
const draft = (): SellerListing => ({
  summary: listingSummary({ id: 's1' }), status: 'DRAFT', rejectReason: null, registrationNumber: 'TS09AB1234', variantId: 'v1', modelSlug: 'creta', registrationYear: 2021,
  colour: null, description: null, conditionNotes: null, images: [], trust: [], stats: { views: 0, favourites: 0, enquiries: 0, testDrives: 0 } as never, createdAt: '2026-12-01T10:00:00Z', demo: false,
})
describe('SellWizardPage', () => {
  // Regression: a hook sat below the "loading draft" early return, so React threw error #310 when the draft arrived
  // (this is what happened right after saving a new listing and being sent to its edit page).
  it('renders the edit page after the draft finishes loading, without a hooks-order crash', async () => {
    server.use(
      http.get('*/api/v1/seller/listings/s1', async () => { await delay(50); return HttpResponse.json({ success: true, data: draft() }) }),
      http.get('*/api/v1/catalogue/brands', () => HttpResponse.json({ success: true, data: [] })),
    )
    renderRoutes([{ path: '/sell/:id/edit', element: <SellWizardPage /> }], ['/sell/s1/edit'])
    expect(await screen.findByText('Loading your draft')).toBeInTheDocument()
    expect(await screen.findByRole('heading', { name: 'Edit your listing' })).toBeInTheDocument()
  })
})
