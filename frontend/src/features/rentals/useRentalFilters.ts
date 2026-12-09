import { useCallback, useMemo } from 'react'
import { useSearchParams } from 'react-router-dom'
import type { RentalFilters } from '@/types/rental'

const num = (v: string | null) => (v && !Number.isNaN(Number(v)) ? Number(v) : undefined)
const list = (p: URLSearchParams, k: string) => (p.getAll(k).length ? p.getAll(k) : undefined)

export function parseRentalFilters(p: URLSearchParams): RentalFilters {
  return {
    city: p.get('city') ?? undefined, from: p.get('from') ?? undefined, to: p.get('to') ?? undefined, category: list(p, 'category'), fuel: list(p, 'fuel'),
    transmission: list(p, 'transmission'), seats: num(p.get('seats')), minPrice: num(p.get('minPrice')), maxPrice: num(p.get('maxPrice')),
    sort: (p.get('sort') as RentalFilters['sort']) ?? undefined, page: num(p.get('page')),
  }
}

export function serializeRentalFilters(f: RentalFilters): URLSearchParams {
  const p = new URLSearchParams()
  const add = (k: string, v: unknown) => { if (v !== undefined && v !== null && v !== '') p.append(k, String(v)) }
  add('city', f.city); add('from', f.from); add('to', f.to); add('seats', f.seats); add('minPrice', f.minPrice); add('maxPrice', f.maxPrice)
  add('sort', f.sort && f.sort !== 'relevance' ? f.sort : undefined)
  f.category?.forEach((v) => add('category', v)); f.fuel?.forEach((v) => add('fuel', v)); f.transmission?.forEach((v) => add('transmission', v))
  add('page', f.page && f.page > 0 ? f.page : undefined)
  return p
}

export function useRentalFilters() {
  const [params, setParams] = useSearchParams()
  const filters = useMemo(() => parseRentalFilters(params), [params])
  const update = useCallback((patch: Partial<RentalFilters>) => {
    const next = { ...parseRentalFilters(params), ...patch }
    if (!('page' in patch)) next.page = 0
    setParams(serializeRentalFilters(next), { replace: true })
  }, [params, setParams])
  return { filters, update }
}
