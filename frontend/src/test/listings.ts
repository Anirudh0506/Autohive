import type { ListingSummary } from '@/types/listing'

export const listing = (over: Partial<ListingSummary> = {}): ListingSummary => ({
  id: 'l1', title: '2021 Hyundai Creta SX Petrol MT', brand: 'Hyundai', brandSlug: 'hyundai', model: 'Creta', variant: 'SX Petrol MT',
  bodyType: 'SUV', year: 2021, km: 29000, fuel: 'PETROL', transmission: 'MANUAL', owners: 1, city: 'Delhi', locality: 'Dwarka', price: 1290000,
  publishedAt: new Date().toISOString(), featured: true, demo: true,
  cover: { id: 'i1', url: 'https://img/1.jpg', thumbUrl: 'https://img/1t.jpg', kind: 'EXTERIOR', representative: true, attribution: { author: 'Jane', license: 'CC BY 4.0', licenseUrl: null, sourceUrl: null } },
  seller: { id: 's1', name: 'Royal Wheels (demo)', type: 'DEALER', demo: true, city: 'Delhi' }, trust: { verified: 0, sellerProvided: 3 }, ...over,
})

export const page = (items: ListingSummary[], totalElements = items.length, p = 0, totalPages = 1) => ({
  success: true, data: items, meta: { page: p, size: 12, totalElements, totalPages },
})
