import { get } from '@/services/apiClient'
import type { ListingSummary } from '@/types/listing'
export interface PriceHint { available: boolean; comparables: number; low: number | null; median: number | null; high: number | null; basedOnDemoData: boolean; note: string }
export interface Recommendations { personalised: boolean; basedOn: string | null; items: ListingSummary[] }
export const insightsApi = {
  priceHint: (modelId: string, year: number) => get<PriceHint>('/insights/price-hint', { params: { modelId, year } }),
  recommendations: (limit = 4) => get<Recommendations>('/insights/recommendations', { params: { limit } }),
}
