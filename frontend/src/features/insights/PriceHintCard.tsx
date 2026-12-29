import { useQuery } from '@tanstack/react-query'
import { Info, TrendingUp } from 'lucide-react'
import { Button } from '@/components/ui/Button'
import { formatRupees } from '@/utils/format'
import { insightsApi } from './api'
/** Shows what comparable cars on AutoHive are asking. Says nothing (beyond a short note) when there is too little data. */
export function PriceHintCard({ modelId, year, onUse }: { modelId?: string; year?: number; onUse: (price: number) => void }) {
  const valid = !!modelId && !!year && year >= 1990
  const q = useQuery({ queryKey: ['price-hint', modelId, year], queryFn: () => insightsApi.priceHint(modelId!, year!), enabled: valid, staleTime: 5 * 60_000 })
  if (!valid || q.isPending || q.isError) return null
  const h = q.data
  if (!h.available) return <p className="flex items-start gap-2 rounded-xl bg-slate-50 p-3 text-sm text-slate-600"><Info className="mt-0.5 h-4 w-4 shrink-0" aria-hidden />{h.note}</p>
  return (
    <section aria-label="Price hint" className="rounded-xl border border-blue-200 bg-blue-50 p-4">
      <p className="flex items-center gap-2 font-bold text-navy-900"><TrendingUp className="h-4 w-4 text-accent" aria-hidden />What similar cars are asking</p>
      <p className="mt-1 text-2xl font-extrabold tracking-tight">{formatRupees(h.low!)} to {formatRupees(h.high!)}</p>
      <p className="text-sm text-slate-700">Middle of the range: <strong>{formatRupees(h.median!)}</strong>, from {h.comparables} similar cars.</p>
      <p className="mt-2 text-xs text-slate-600">{h.note}</p>
      <Button type="button" variant="secondary" size="sm" className="mt-3" onClick={() => onUse(h.median!)}>Use {formatRupees(h.median!)}</Button>
    </section>
  )
}
