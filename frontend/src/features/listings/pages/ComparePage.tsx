import { useQuery } from '@tanstack/react-query'
import { GitCompareArrows, X } from 'lucide-react'
import { useEffect } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { EmptyState } from '@/components/ui/EmptyState'
import { PageSpinner } from '@/components/ui/Spinner'
import { TrustChip } from '@/components/domain/TrustChip'
import { errorMessage } from '@/services/errors'
import { useCompareStore } from '@/store/compareStore'
import type { ListingDetail } from '@/types/listing'
import { BODY_LABEL, FUEL_LABEL, formatKm, formatPrice, ownersLabel, TRANSMISSION_LABEL } from '@/utils/format'
import { listingsApi } from '../api'

type Row = { label: string; value: (d: ListingDetail) => string; best?: (d: ListingDetail) => number; better?: 'low' | 'high' }

const ROWS: Row[] = [
  { label: 'Asking price', value: (d) => formatPrice(d.summary.price), best: (d) => d.summary.price, better: 'low' },
  { label: 'Model year', value: (d) => String(d.summary.year), best: (d) => d.summary.year, better: 'high' },
  { label: 'Kilometres driven', value: (d) => formatKm(d.summary.km), best: (d) => d.summary.km, better: 'low' },
  { label: 'Ownership', value: (d) => ownersLabel(d.summary.owners), best: (d) => d.summary.owners, better: 'low' },
  { label: 'Claimed mileage', value: (d) => (d.specs.mileageKmpl ? `${d.specs.mileageKmpl} km/l` : 'Not available'), best: (d) => d.specs.mileageKmpl ?? 0, better: 'high' },
  { label: 'Engine', value: (d) => (d.specs.engineCc ? `${d.specs.engineCc.toLocaleString('en-IN')} cc` : 'Not available'), best: (d) => d.specs.engineCc ?? 0, better: 'high' },
  { label: 'Power', value: (d) => (d.specs.powerPs ? `${d.specs.powerPs} PS` : 'Not available'), best: (d) => d.specs.powerPs ?? 0, better: 'high' },
  { label: 'Fuel type', value: (d) => FUEL_LABEL[d.summary.fuel] },
  { label: 'Transmission', value: (d) => TRANSMISSION_LABEL[d.summary.transmission] },
  { label: 'Body type', value: (d) => BODY_LABEL[d.summary.bodyType] },
  { label: 'Seats', value: (d) => String(d.specs.seats) },
  { label: 'Safety features', value: (d) => `${d.specs.safetyFeatures.length} listed`, best: (d) => d.specs.safetyFeatures.length, better: 'high' },
  { label: 'Location', value: (d) => d.summary.city },
]

function bestIndexes(items: ListingDetail[], row: Row): Set<number> {
  if (!row.best || !row.better) return new Set()
  const vals = items.map(row.best)
  if (vals.every((v) => v === vals[0])) return new Set()
  const target = row.better === 'low' ? Math.min(...vals) : Math.max(...vals)
  return new Set(vals.flatMap((v, i) => (v === target && (target !== 0 || row.better === 'low') ? [i] : [])))
}

export default function ComparePage() {
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const store = useCompareStore()
  const ids = (params.get('ids') ?? '').split(',').filter(Boolean).slice(0, 3)

  // opening a shared link seeds nothing locally; opening from the tray keeps the tray in sync
  useEffect(() => { if (ids.length === 0 && store.items.length >= 2) navigate(`/compare?ids=${store.items.map((i) => i.id).join(',')}`, { replace: true }) }, [])  // eslint-disable-line react-hooks/exhaustive-deps

  const q = useQuery({ queryKey: ['compare', ids.join(',')], queryFn: () => listingsApi.compare(ids), enabled: ids.length >= 2, retry: false })

  const removeId = (id: string) => {
    store.remove(id)
    const next = ids.filter((x) => x !== id)
    setParams(next.length ? { ids: next.join(',') } : {}, { replace: true })
  }

  if (ids.length < 2) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-16">
        <EmptyState icon={GitCompareArrows} title="Pick at least two cars to compare" action={<Link to="/buy"><Button>Browse cars</Button></Link>}>
          Use the compare button on any car card or detail page. You can compare up to three cars side by side.
        </EmptyState>
      </div>
    )
  }
  if (q.isPending) return <PageSpinner label="Loading comparison" />
  if (q.isError) return <div className="mx-auto max-w-3xl px-4 py-16"><Alert kind="error">{errorMessage(q.error)}</Alert></div>
  const items = q.data

  return (
    <div className="mx-auto max-w-6xl px-4 py-10">
      <h1 className="text-3xl font-extrabold tracking-tight">Compare cars</h1>
      <p className="mt-1 text-slate-600">The better value in each row is highlighted. Differences in age, mileage and ownership matter as much as price.</p>
      <div className="mt-8 overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-card">
        <table className="w-full min-w-[640px] border-collapse text-left">
          <caption className="sr-only">Side-by-side comparison of {items.length} cars</caption>
          <thead>
            <tr>
              <th scope="col" className="sticky left-0 w-40 bg-white p-4" />
              {items.map((d) => (
                <th key={d.summary.id} scope="col" className="p-4 align-top">
                  <div className="relative">
                    <button type="button" onClick={() => removeId(d.summary.id)} aria-label={`Remove ${d.summary.title} from comparison`} className="absolute right-2 top-2 z-10 rounded-full bg-white/95 p-1.5 shadow hover:bg-white"><X className="h-4 w-4" /></button>
                    <Link to={`/cars/${d.summary.id}`}>
                      {d.summary.cover && <img src={d.summary.cover.thumbUrl} alt="" className="aspect-[4/3] w-full rounded-xl object-cover" />}
                      <p className="mt-3 text-lg font-bold leading-snug">{d.summary.brand} {d.summary.model}</p>
                      <p className="text-sm font-normal text-slate-600">{d.summary.variant}</p>
                    </Link>
                  </div>
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {ROWS.map((row) => {
              const best = bestIndexes(items, row)
              return (
                <tr key={row.label} className="border-t border-slate-100">
                  <th scope="row" className="sticky left-0 bg-white p-4 text-sm font-semibold text-slate-600">{row.label}</th>
                  {items.map((d, i) => (
                    <td key={d.summary.id} className={`p-4 text-sm font-semibold ${best.has(i) ? 'bg-emerald-50 text-emerald-800' : ''}`}>
                      {row.value(d)}{best.has(i) && <span className="ml-2 rounded-full bg-emerald-600 px-2 py-0.5 text-[10px] font-bold uppercase text-white">Best</span>}
                    </td>
                  ))}
                </tr>
              )
            })}
            <tr className="border-t border-slate-100">
              <th scope="row" className="sticky left-0 bg-white p-4 text-sm font-semibold text-slate-600">Trust Profile</th>
              {items.map((d) => (
                <td key={d.summary.id} className="p-4 align-top">
                  <ul className="space-y-1.5">
                    {d.trust.filter((t) => t.provenance !== 'UNAVAILABLE').map((t) => (
                      <li key={t.key} className="flex items-center justify-between gap-2 text-xs"><span className="text-slate-600">{t.label}</span><TrustChip provenance={t.provenance} /></li>
                    ))}
                    {d.trust.every((t) => t.provenance === 'UNAVAILABLE') && <li className="text-xs text-slate-500">No information provided.</li>}
                  </ul>
                </td>
              ))}
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  )
}
