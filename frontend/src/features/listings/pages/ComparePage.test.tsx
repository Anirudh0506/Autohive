import { screen, within } from '@testing-library/react'
import { HttpResponse, http } from 'msw'
import { describe, expect, it } from 'vitest'
import { listing } from '@/test/listings'
import { renderRoutes } from '@/test/renderWithProviders'
import { server } from '@/test/server'
import type { ListingDetail } from '@/types/listing'
import ComparePage from './ComparePage'

const detail = (over: Partial<ReturnType<typeof listing>>, specs: Partial<ListingDetail['specs']> = {}): ListingDetail => ({
  summary: listing(over), description: null, colour: null, registrationRto: null, registrationYear: 2021,
  specs: { engineCc: 1497, mileageKmpl: 17, powerPs: 115, seats: 5, safetyFeatures: ['ABS', 'Airbags'], features: [], ...specs },
  images: [], trust: [{ key: 'REGISTRATION', label: 'Registration', provenance: 'SELLER_PROVIDED', value: 'RTO TS09' }], conditionNotes: null, viewCount: 0, inspectionScore: null,
})

describe('ComparePage', () => {
  it('asks for at least two cars', () => {
    renderRoutes([{ path: '/compare', element: <ComparePage /> }], ['/compare?ids=a'])
    expect(screen.getByText('Pick at least two cars to compare')).toBeInTheDocument()
  })

  it('highlights the better value in each row and shows trust provenance', async () => {
    server.use(http.get('*/api/v1/listings/compare', () => HttpResponse.json({
      success: true,
      data: [
        detail({ id: 'a', title: 'Cheap old', price: 500000, year: 2018, km: 80000 }),
        detail({ id: 'b', title: 'Pricey new', price: 900000, year: 2022, km: 15000 }, { mileageKmpl: 20 }),
      ],
    })))
    renderRoutes([{ path: '/compare', element: <ComparePage /> }], ['/compare?ids=a,b'])
    const table = await screen.findByRole('table')
    const row = (label: string) => within(table).getByText(label).closest('tr') as HTMLElement
    expect(within(row('Asking price')).getByText('Best').closest('td')).toHaveTextContent('₹5 lakh')
    expect(within(row('Model year')).getByText('Best').closest('td')).toHaveTextContent('2022')
    expect(within(row('Kilometres driven')).getByText('Best').closest('td')).toHaveTextContent('15,000 km')
    expect(within(row('Claimed mileage')).getByText('Best').closest('td')).toHaveTextContent('20 km/l')
    expect(within(row('Fuel type')).queryByText('Best')).toBeNull() // equal values are not highlighted
    expect(within(row('Trust Profile')).getAllByText('Seller-provided').length).toBe(2)
  })
})
