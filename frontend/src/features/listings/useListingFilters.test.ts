import { describe, expect, it } from 'vitest'
import { activeFilterCount, parseFilters, serializeFilters } from './useListingFilters'

describe('listing filters <-> URL', () => {
  it('round-trips every filter', () => {
    const url = 'q=creta&brand=hyundai&brand=kia&minPrice=500000&maxPrice=1500000&minYear=2019&maxKm=60000&fuel=PETROL&fuel=DIESEL&transmission=AUTOMATIC&bodyType=SUV&maxOwners=1&city=Hyderabad&sort=price_asc&page=2'
    const f = parseFilters(new URLSearchParams(url))
    expect(f).toMatchObject({ q: 'creta', brand: ['hyundai', 'kia'], minPrice: 500000, maxPrice: 1500000, minYear: 2019, maxKm: 60000, fuel: ['PETROL', 'DIESEL'], transmission: ['AUTOMATIC'], bodyType: ['SUV'], maxOwners: 1, city: 'Hyderabad', sort: 'price_asc', page: 2 })
    expect(Object.fromEntries(serializeFilters(f))).toMatchObject({ q: 'creta', minPrice: '500000', page: '2', sort: 'price_asc' })
    expect(parseFilters(serializeFilters(f))).toEqual(f)
  })

  it('omits defaults and ignores junk numbers', () => {
    expect(serializeFilters({ sort: 'relevance', page: 0 }).toString()).toBe('')
    expect(parseFilters(new URLSearchParams('minPrice=abc&page=x')).minPrice).toBeUndefined()
  })

  it('counts active filters but not search text, sort or page', () => {
    expect(activeFilterCount({ q: 'x', sort: 'newest', page: 3 })).toBe(0)
    expect(activeFilterCount({ brand: ['kia'], fuel: ['PETROL'], city: 'Pune', maxKm: 1 })).toBe(4)
  })
})
