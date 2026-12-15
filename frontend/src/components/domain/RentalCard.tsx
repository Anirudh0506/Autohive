import { Fuel, MapPin, Settings2, Users, Zap } from 'lucide-react'
import { Link } from 'react-router-dom'
import { Stars } from '@/components/ui/Stars'
import type { RentalSummary } from '@/types/rental'
import { FUEL_LABEL, formatRupees, TRANSMISSION_LABEL } from '@/utils/format'

export function RentalCard({ rental: r, search }: { rental: RentalSummary; search?: string }) {
  return (
    <article className="group overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-card transition duration-300 hover:-translate-y-1 hover:shadow-xl">
      <Link to={`/rent/${r.id}${search ? `?${search}` : ''}`} className="block" aria-label={`${r.title}, ${formatRupees(r.dailyPrice)} per day`}>
        <div className="relative aspect-[4/3] overflow-hidden bg-slate-200">
          {r.cover ? <img src={r.cover.thumbUrl} alt={`${r.brand} ${r.model}`} loading="lazy" decoding="async" className="h-full w-full object-cover transition duration-700 group-hover:scale-105" /> : null}
          <div className="pointer-events-none absolute inset-x-0 bottom-0 h-16 bg-gradient-to-t from-black/40 to-transparent" />
          <div className="absolute left-3 top-3 flex flex-wrap gap-1.5">
            {r.bookingMode === 'INSTANT' && <span className="inline-flex items-center gap-1 rounded-full bg-warm px-2.5 py-1 text-xs font-bold text-white shadow"><Zap className="h-3 w-3" aria-hidden />Instant booking</span>}
            {r.demo && <span className="rounded-full bg-navy-900/85 px-2.5 py-1 text-xs font-semibold text-white backdrop-blur">Demo</span>}
          </div>
          {r.cover?.representative && <span className="absolute bottom-2.5 left-3 text-[11px] font-medium text-white/90">Representative photo</span>}
        </div>
        <div className="p-4">
          <p className="text-xs font-medium uppercase tracking-wide text-slate-500">{r.year} · {r.seats} seats</p>
          <h3 className="mt-1.5 truncate text-lg font-bold text-navy-900">{r.brand} {r.model}</h3>
          {r.reviewCount > 0 && r.ratingAvg != null && <p className="mt-1 flex items-center gap-1.5 text-sm text-slate-600"><Stars value={r.ratingAvg} className="h-3.5 w-3.5" /><span className="font-semibold">{r.ratingAvg.toFixed(1)}</span><span className="text-slate-400">({r.reviewCount})</span></p>}
          <ul className="mt-2 flex flex-wrap gap-x-4 gap-y-1 text-sm text-slate-600">
            <li className="flex items-center gap-1.5"><Fuel className="h-4 w-4 text-slate-400" aria-hidden />{FUEL_LABEL[r.fuel]}</li>
            <li className="flex items-center gap-1.5"><Settings2 className="h-4 w-4 text-slate-400" aria-hidden />{TRANSMISSION_LABEL[r.transmission]}</li>
          </ul>
          <div className="mt-4 flex items-end justify-between gap-3 border-t border-slate-100 pt-3.5">
            <p><span className="text-xl font-extrabold tracking-tight text-navy-900">{formatRupees(r.dailyPrice)}</span><span className="text-sm text-slate-500"> / day</span></p>
            <p className="flex items-center gap-1 text-sm text-slate-500"><MapPin className="h-4 w-4" aria-hidden />{r.city}</p>
          </div>
          <p className="mt-2 flex items-center gap-1.5 text-xs text-slate-500"><Users className="h-3.5 w-3.5" aria-hidden />{r.partner.type === 'BUSINESS' ? 'Rental company' : 'Individual owner'} · {r.kmAllowancePerDay} km/day included</p>
        </div>
      </Link>
    </article>
  )
}
