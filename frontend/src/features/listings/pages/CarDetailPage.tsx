import { useQuery } from '@tanstack/react-query'
import { CalendarDays, ChevronRight, Cog, Fuel, Gauge, Palette, Settings2, Users } from 'lucide-react'
import { Link, useParams } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { Skeleton } from '@/components/ui/Skeleton'
import { ImageGallery } from '@/components/domain/ImageGallery'
import { VehicleCard } from '@/components/domain/VehicleCard'
import { ApiRequestError, errorMessage } from '@/services/errors'
import { BODY_LABEL, FUEL_LABEL, formatKm, ownersLabel, TRANSMISSION_LABEL } from '@/utils/format'
import { listingsApi } from '../api'
import { ContactPanel } from '../components/ContactPanel'
import { ListingActions } from '../components/ListingActions'
import { ListingCardActions } from '../components/ListingCardActions'
import { TrustProfile } from '../components/TrustProfile'
import NotFoundPage from '@/features/home/NotFoundPage'

function Spec({ icon: Icon, label, value }: { icon: typeof Fuel; label: string; value: string }) {
  return (
    <div className="flex items-center gap-3 rounded-xl bg-slate-50 p-3.5">
      <Icon className="h-5 w-5 shrink-0 text-accent" aria-hidden />
      <div className="min-w-0"><p className="text-xs text-slate-500">{label}</p><p className="truncate text-sm font-semibold">{value}</p></div>
    </div>
  )
}

export default function CarDetailPage() {
  const { id = '' } = useParams()
  const q = useQuery({ queryKey: ['listing', id], queryFn: () => listingsApi.detail(id), retry: false })
  const similar = useQuery({ queryKey: ['similar', id], queryFn: () => listingsApi.similar(id), enabled: q.isSuccess })

  if (q.isPending) {
    return (
      <div className="mx-auto max-w-7xl px-4 py-8" aria-busy>
        <Skeleton className="h-8 w-1/2" />
        <div className="mt-6 grid gap-8 lg:grid-cols-[1fr_24rem]"><Skeleton className="aspect-[16/10] w-full rounded-2xl" /><Skeleton className="h-96 w-full rounded-2xl" /></div>
      </div>
    )
  }
  if (q.isError) {
    if (q.error instanceof ApiRequestError && q.error.status === 404) return <NotFoundPage />
    return <div className="mx-auto max-w-3xl px-4 py-16"><Alert kind="error">{errorMessage(q.error)}</Alert><Button className="mt-4" onClick={() => q.refetch()}>Try again</Button></div>
  }

  const d = q.data
  const l = d.summary
  return (
    <div className="mx-auto max-w-7xl px-4 py-6">
      <nav aria-label="Breadcrumb" className="flex items-center gap-1.5 text-sm text-slate-500">
        <Link to="/" className="hover:underline">Home</Link><ChevronRight className="h-3.5 w-3.5" aria-hidden />
        <Link to="/buy" className="hover:underline">Buy</Link><ChevronRight className="h-3.5 w-3.5" aria-hidden />
        <Link to={`/buy?brand=${l.brandSlug}`} className="hover:underline">{l.brand}</Link><ChevronRight className="h-3.5 w-3.5" aria-hidden />
        <span className="font-medium text-navy-900">{l.model}</span>
      </nav>
      <header className="mt-4">
        <h1 className="text-3xl font-extrabold tracking-tight md:text-4xl">{l.year} {l.brand} {l.model}</h1>
        <p className="mt-1 text-lg text-slate-600">{l.variant}</p>
      </header>

      <div className="mt-6 grid gap-8 lg:grid-cols-[1fr_24rem]">
        <div className="min-w-0 space-y-8">
          <ImageGallery images={d.images} alt={l.title} />

          <section aria-label="Key details" className="grid grid-cols-2 gap-3 md:grid-cols-4">
            <Spec icon={CalendarDays} label="Model year" value={String(l.year)} />
            <Spec icon={Gauge} label="Driven" value={formatKm(l.km)} />
            <Spec icon={Fuel} label="Fuel" value={FUEL_LABEL[l.fuel]} />
            <Spec icon={Settings2} label="Transmission" value={TRANSMISSION_LABEL[l.transmission]} />
            <Spec icon={Users} label="Ownership" value={ownersLabel(l.owners)} />
            <Spec icon={Cog} label="Body type" value={BODY_LABEL[l.bodyType]} />
            <Spec icon={Palette} label="Colour" value={d.colour ?? 'Not stated'} />
            <Spec icon={Users} label="Seats" value={String(d.specs.seats)} />
          </section>

          {d.description && (
            <section aria-labelledby="desc-h"><h2 id="desc-h" className="text-xl font-bold">About this car</h2><p className="mt-2 leading-relaxed text-slate-700">{d.description}</p>
              {d.conditionNotes && <p className="mt-2 leading-relaxed text-slate-700"><strong>Condition: </strong>{d.conditionNotes}</p>}</section>
          )}

          <section aria-labelledby="spec-h" className="rounded-2xl border border-slate-200 bg-white p-6 shadow-card">
            <h2 id="spec-h" className="text-xl font-bold">Specifications</h2>
            <p className="mt-1 text-xs text-slate-500">Indicative manufacturer data for this variant. Confirm against the vehicle's documents.</p>
            <dl className="mt-4 grid gap-x-8 gap-y-3 sm:grid-cols-2">
              {[
                ['Engine', d.specs.engineCc ? `${d.specs.engineCc.toLocaleString('en-IN')} cc` : null],
                ['Power', d.specs.powerPs ? `${d.specs.powerPs} PS` : null],
                ['Claimed mileage', d.specs.mileageKmpl ? `${d.specs.mileageKmpl} km/l` : null],
                ['Registered in', d.registrationRto ? `RTO ${d.registrationRto} (${d.registrationYear})` : null],
              ].map(([k, v]) => v && (
                <div key={k} className="flex justify-between border-b border-slate-100 py-2 text-sm"><dt className="text-slate-500">{k}</dt><dd className="font-semibold">{v}</dd></div>
              ))}
            </dl>
            <div className="mt-6 grid gap-6 md:grid-cols-2">
              <div><h3 className="font-semibold">Safety</h3><ul className="mt-2 space-y-1.5 text-sm text-slate-700">{d.specs.safetyFeatures.map((s) => <li key={s} className="flex gap-2"><span className="mt-1.5 h-1.5 w-1.5 shrink-0 rounded-full bg-accent" />{s}</li>)}</ul></div>
              <div><h3 className="font-semibold">Features</h3><ul className="mt-2 space-y-1.5 text-sm text-slate-700">{d.specs.features.map((s) => <li key={s} className="flex gap-2"><span className="mt-1.5 h-1.5 w-1.5 shrink-0 rounded-full bg-accent" />{s}</li>)}</ul></div>
            </div>
          </section>

          <TrustProfile detail={d} />
        </div>

        <ContactPanel detail={d}><ListingActions detail={d} /></ContactPanel>
      </div>

      {similar.data && similar.data.length > 0 && (
        <section aria-labelledby="sim-h" className="mt-14">
          <h2 id="sim-h" className="text-2xl font-bold">Similar cars</h2>
          <div className="mt-5 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">{similar.data.map((s) => <VehicleCard key={s.id} listing={s} actions={<ListingCardActions listing={s} />} />)}</div>
        </section>
      )}
    </div>
  )
}
