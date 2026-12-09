import { get } from '@/services/apiClient'
import { http } from '@/services/apiClient'
import type { ApiEnvelope } from '@/types/api'
import type { Brand, CityCount, Credit, HomeData, ListingDetail, ListingFilters, ListingSummary, ModelItem, VariantItem } from '@/types/listing'

export interface Paged<T> { items: T[]; page: number; size: number; totalElements: number; totalPages: number }

function toParams(f: ListingFilters, size: number): URLSearchParams {
  const p = new URLSearchParams()
  const add = (k: string, v: unknown) => { if (v !== undefined && v !== null && v !== '') p.append(k, String(v)) }
  add('q', f.q); add('model', f.model); add('city', f.city)
  add('minPrice', f.minPrice); add('maxPrice', f.maxPrice); add('minYear', f.minYear); add('maxYear', f.maxYear)
  add('maxKm', f.maxKm); add('maxOwners', f.maxOwners); add('sort', f.sort)
  f.brand?.forEach((v) => add('brand', v)); f.fuel?.forEach((v) => add('fuel', v))
  f.transmission?.forEach((v) => add('transmission', v)); f.bodyType?.forEach((v) => add('bodyType', v))
  add('page', f.page ?? 0); add('size', size)
  return p
}

export async function searchListings(f: ListingFilters, size = 12): Promise<Paged<ListingSummary>> {
  const res = await http.get<ApiEnvelope<ListingSummary[]>>('/listings', { params: toParams(f, size) })
  const m = res.data.meta!
  return { items: res.data.data, page: m.page, size: m.size, totalElements: m.totalElements, totalPages: m.totalPages }
}

export const listingsApi = {
  detail: (id: string) => get<ListingDetail>(`/listings/${id}`),
  similar: (id: string) => get<ListingSummary[]>(`/listings/${id}/similar`),
  compare: (ids: string[]) => get<ListingDetail[]>(`/listings/compare`, { params: { ids: ids.join(',') } }),
  home: () => get<HomeData>('/home'),
  credits: () => get<Credit[]>('/credits'),
  brands: () => get<Brand[]>('/catalogue/brands'),
  cities: () => get<CityCount[]>('/catalogue/cities'),
  models: (brandSlug: string) => get<ModelItem[]>(`/catalogue/brands/${brandSlug}/models`),
  variants: (modelId: string) => get<VariantItem[]>(`/catalogue/models/${modelId}/variants`),
}
