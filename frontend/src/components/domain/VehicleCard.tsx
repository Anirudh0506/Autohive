import { Fuel, Gauge, MapPin, Settings2, Users } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { FUEL_LABEL, formatKm, formatPrice, ownersLabel, TRANSMISSION_LABEL } from '@/utils/format'
import type { ListingSummary } from '@/types/listing'

/** Premium listing card. `actions` renders in the photo's top-right corner (favourite, compare). */
export function VehicleCard({ listing: l, actions }: { listing: ListingSummary; actions?: ReactNode }) {
  const img = l.cover
  return (
    <article className="group relative overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-card transition duration-300 hover:-translate-y-1 hover:shadow-xl">
      <Link to={`/cars/${l.id}`} className="block focus-visible:outline-offset-[-2px]" aria-label={`${l.title}, ${formatPrice(l.price)}`}>
        <div className="relative aspect-[4/3] overflow-hidden bg-slate-200">
          {img ? (
            <img src={img.thumbUrl} alt={`${l.brand} ${l.model}`} loading="lazy" decoding="async" className="h-full w-full object-cover transition duration-700 group-hover:scale-105" />
          ) : (
            <div className="flex h-full items-center justify-center text-sm text-slate-500">No photo</div>
          )}
          <div className="pointer-events-none absolute inset-x-0 bottom-0 h-16 bg-gradient-to-t from-black/40 to-transparent" />
          <div className="absolute left-3 top-3 flex flex-wrap gap-1.5">
            {l.featured && <span className="rounded-full bg-warm px-2.5 py-1 text-xs font-bold text-white shadow">Featured</span>}
            {l.demo && <span className="rounded-full bg-navy-900/85 px-2.5 py-1 text-xs font-semibold text-white backdrop-blur">Demo</span>}
          </div>
          {img?.representative && <span className="absolute bottom-2.5 left-3 text-[11px] font-medium text-white/90">Representative photo</span>}
        </div>
        <div className="p-4">
          <p className="text-xs font-medium uppercase tracking-wide text-slate-500">
            {l.year} · {formatKm(l.km)} · {ownersLabel(l.owners)}
          </p>
          <h3 className="mt-1.5 truncate text-lg font-bold leading-snug text-navy-900">{l.brand} {l.model}</h3>
          <p className="truncate text-sm text-slate-600">{l.variant}</p>
          <ul className="mt-3 flex flex-wrap gap-x-4 gap-y-1.5 text-sm text-slate-600">
            <li className="flex items-center gap-1.5"><Fuel className="h-4 w-4 text-slate-400" aria-hidden />{FUEL_LABEL[l.fuel]}</li>
            <li className="flex items-center gap-1.5"><Settings2 className="h-4 w-4 text-slate-400" aria-hidden />{TRANSMISSION_LABEL[l.transmission]}</li>
          </ul>
          <div className="mt-4 flex items-end justify-between gap-3 border-t border-slate-100 pt-3.5">
            <p className="text-xl font-extrabold tracking-tight text-navy-900">{formatPrice(l.price)}</p>
            <p className="flex items-center gap-1 text-sm text-slate-500"><MapPin className="h-4 w-4" aria-hidden />{l.city}</p>
          </div>
          <p className="mt-2 flex items-center gap-1.5 text-xs text-slate-500">
            <Users className="h-3.5 w-3.5" aria-hidden />
            {l.seller.type === 'DEALER' ? 'Dealer' : 'Individual seller'}
            <span aria-hidden>·</span>
            <Gauge className="h-3.5 w-3.5" aria-hidden />
            {l.trust.verified > 0 ? `${l.trust.verified} verified` : 'No verified facts yet'}
          </p>
        </div>
      </Link>
      {actions && <div className="absolute right-3 top-3 z-10 flex gap-2">{actions}</div>}
    </article>
  )
}
