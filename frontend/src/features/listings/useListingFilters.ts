import { useCallback, useMemo } from 'react'
import { useSearchParams } from 'react-router-dom'
import type { BodyType, FuelType, ListingFilters, Transmission } from '@/types/listing'

const num = (v: string | null) => (v && !Number.isNaN(Number(v)) ? Number(v) : undefined)
const list = <T extends string>(p: URLSearchParams, k: string) => (p.getAll(k).length ? (p.getAll(k) as T[]) : undefined)

/** Filters live in the URL so a search can be shared, bookmarked and survives refresh and back/forward. */
export function parseFilters(p: URLSearchParams): ListingFilters {
  return {
    q: p.get('q') ?? undefined,
    brand: list(p, 'brand'),
    model: p.get('model') ?? undefined,
    minPrice: num(p.get('minPrice')),
    maxPrice: num(p.get('maxPrice')),
    minYear: num(p.get('minYear')),
    maxYear: num(p.get('maxYear')),
    maxKm: num(p.get('maxKm')),
    fuel: list<FuelType>(p, 'fuel'),
    transmission: list<Transmission>(p, 'transmission'),
    bodyType: list<BodyType>(p, 'bodyType'),
    maxOwners: num(p.get('maxOwners')),
    city: p.get('city') ?? undefined,
    sort: (p.get('sort') as ListingFilters['sort']) ?? undefined,
    page: num(p.get('page')),
  }
}

export function serializeFilters(f: ListingFilters): URLSearchParams {
  const p = new URLSearchParams()
  const add = (k: string, v: unknown) => { if (v !== undefined && v !== null && v !== '') p.append(k, String(v)) }
  add('q', f.q); add('model', f.model); add('city', f.city); add('minPrice', f.minPrice); add('maxPrice', f.maxPrice)
  add('minYear', f.minYear); add('maxYear', f.maxYear); add('maxKm', f.maxKm); add('maxOwners', f.maxOwners)
  add('sort', f.sort && f.sort !== 'relevance' ? f.sort : undefined)
  f.brand?.forEach((v) => add('brand', v)); f.fuel?.forEach((v) => add('fuel', v))
  f.transmission?.forEach((v) => add('transmission', v)); f.bodyType?.forEach((v) => add('bodyType', v))
  add('page', f.page && f.page > 0 ? f.page : undefined)
  return p
}

export function useListingFilters() {
  const [params, setParams] = useSearchParams()
  const filters = useMemo(() => parseFilters(params), [params])

  /** Any change other than paging returns to page 0. */
  const update = useCallback(
    (patch: Partial<ListingFilters>) => {
      const next = { ...parseFilters(params), ...patch }
      if (!('page' in patch)) next.page = 0
      setParams(serializeFilters(next), { replace: true })
    },
    [params, setParams],
  )
  const clear = useCallback(() => setParams(new URLSearchParams(), { replace: true }), [setParams])

  return { filters, update, clear }
}

/** Number of active filters (excluding sort, page and free text). */
export function activeFilterCount(f: ListingFilters): number {
  return [f.brand?.length, f.model, f.minPrice, f.maxPrice, f.minYear, f.maxYear, f.maxKm, f.fuel?.length, f.transmission?.length,
    f.bodyType?.length, f.maxOwners, f.city].filter(Boolean).length
}
