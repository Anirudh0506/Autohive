import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { CalendarDays, KeyRound, MapPin, SearchX } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { ToggleChip } from '@/components/ui/Chip'
import { DateTimeField } from '@/components/ui/DateTimeField'
import { EmptyState } from '@/components/ui/EmptyState'
import { Pagination } from '@/components/ui/Pagination'
import { Select } from '@/components/ui/Select'
import { CardSkeleton } from '@/components/ui/Skeleton'
import { RentalCard } from '@/components/domain/RentalCard'
import { errorMessage } from '@/services/errors'
import { BODY_LABEL, FUEL_LABEL, formatRupees, TRANSMISSION_LABEL } from '@/utils/format'
import { defaultWindow, formatRange } from '@/utils/dates'
import { searchRentals } from '../api'
import { useRentalFilters } from '../useRentalFilters'

const CITIES = ['Hyderabad', 'Bengaluru', 'Mumbai', 'Delhi', 'Pune', 'Chennai', 'Kochi', 'Goa']
const toggle = (list: string[] | undefined, v: string) => {
  const cur = list ?? []
  const next = cur.includes(v) ? cur.filter((x) => x !== v) : [...cur, v]
  return next.length ? next : undefined
}

export default function RentPage() {
  const { filters, update } = useRentalFilters()
  // The search box edits a draft; the URL (and so the results) only change when "Search" is pressed.
  const [draft, setDraft] = useState({ city: filters.city ?? '', from: filters.from, to: filters.to })
  const [dateError, setDateError] = useState<string | undefined>()
  useEffect(() => setDraft({ city: filters.city ?? '', from: filters.from, to: filters.to }), [filters.city, filters.from, filters.to])

  const results = useQuery({ queryKey: ['rentals', filters], queryFn: () => searchRentals(filters), placeholderData: keepPreviousData })
  const data = results.data
  const hasDates = !!filters.from && !!filters.to

  const search = () => {
    if (draft.from && draft.to && new Date(draft.to) <= new Date(draft.from)) return setDateError('Return time must be after pickup time')
    if (draft.from && new Date(draft.from) < new Date()) return setDateError('Pickup time is in the past')
    setDateError(undefined)
    update({ city: draft.city || undefined, from: draft.from, to: draft.to })
  }
  const useSuggested = () => { const w = defaultWindow(); setDraft((d) => ({ ...d, ...w })) }

  const carryOver = new URLSearchParams()
  if (filters.from) carryOver.set('from', filters.from)
  if (filters.to) carryOver.set('to', filters.to)

  return (
    <>
      <section className="bg-navy-900 text-white">
        <div className="mx-auto max-w-7xl px-4 py-12">
          <p className="flex items-center gap-2 text-sm font-bold uppercase tracking-[0.2em] text-orange-300"><KeyRound className="h-4 w-4" aria-hidden />Rent</p>
          <h1 className="mt-3 text-3xl font-extrabold tracking-tight md:text-5xl">Self-drive cars, by the hour or the day.</h1>
          <p className="mt-3 max-w-2xl text-slate-300">Choose your dates and we show only the cars that are actually free. You see the full price, including taxes and deposit, before you pay.</p>
          <form onSubmit={(e) => { e.preventDefault(); search() }} className="mt-8 grid gap-4 rounded-3xl bg-white p-5 text-navy-900 shadow-2xl md:grid-cols-[1fr_1fr_1fr_auto] md:items-end" aria-label="Find a rental">
            <Select label="Pickup city" value={draft.city} onChange={(e) => setDraft((d) => ({ ...d, city: e.target.value }))}><option value="">Any city</option>{CITIES.map((c) => <option key={c}>{c}</option>)}</Select>
            <DateTimeField label="Pickup" value={draft.from} onChange={(from) => setDraft((d) => ({ ...d, from }))} />
            <DateTimeField label="Return" value={draft.to} onChange={(to) => setDraft((d) => ({ ...d, to }))} error={dateError} />
            <Button type="submit" className="h-[42px] px-8">Search</Button>
          </form>
          {!draft.from && <button type="button" onClick={useSuggested} className="mt-3 text-sm font-semibold text-orange-300 underline">Use tomorrow 10:00 for 24 hours</button>}
        </div>
      </section>

      <div className="mx-auto max-w-7xl px-4 py-8">
        <div className="flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
          <div>
            <h2 className="text-2xl font-extrabold tracking-tight">{filters.city ? `Cars in ${filters.city}` : 'Cars across India'}</h2>
            <p className="mt-1 flex flex-wrap items-center gap-x-4 text-sm text-slate-600" aria-live="polite">
              <span>{data ? `${data.totalElements} car${data.totalElements === 1 ? '' : 's'} ${hasDates ? 'available' : 'listed'}` : 'Searching…'}</span>
              {hasDates && <span className="inline-flex items-center gap-1.5"><CalendarDays className="h-4 w-4" aria-hidden />{formatRange(filters.from!, filters.to!)}</span>}
            </p>
            {!hasDates && <p className="mt-1 text-sm text-amber-700">Pick pickup and return times to see only cars that are free for your trip.</p>}
          </div>
          <Select label="Sort" srOnlyLabel value={filters.sort ?? 'relevance'} onChange={(e) => update({ sort: e.target.value as RentalSort })} className="w-52">
            <option value="relevance">Recommended</option><option value="price_asc">Price: low to high</option><option value="price_desc">Price: high to low</option>
          </Select>
        </div>

        <div className="mt-5 space-y-3" aria-label="Filters">
          <div className="flex flex-wrap items-center gap-2"><span className="w-24 text-sm font-semibold text-slate-600">Type</span>
            {(['HATCHBACK', 'SEDAN', 'SUV', 'MUV'] as const).map((c) => <ToggleChip key={c} active={filters.category?.includes(c) ?? false} onClick={() => update({ category: toggle(filters.category, c) })}>{BODY_LABEL[c]}</ToggleChip>)}</div>
          <div className="flex flex-wrap items-center gap-2"><span className="w-24 text-sm font-semibold text-slate-600">Fuel</span>
            {(['PETROL', 'DIESEL'] as const).map((c) => <ToggleChip key={c} active={filters.fuel?.includes(c) ?? false} onClick={() => update({ fuel: toggle(filters.fuel, c) })}>{FUEL_LABEL[c]}</ToggleChip>)}</div>
          <div className="flex flex-wrap items-center gap-2"><span className="w-24 text-sm font-semibold text-slate-600">Gearbox</span>
            {(['MANUAL', 'AUTOMATIC'] as const).map((c) => <ToggleChip key={c} active={filters.transmission?.includes(c) ?? false} onClick={() => update({ transmission: toggle(filters.transmission, c) })}>{TRANSMISSION_LABEL[c]}</ToggleChip>)}</div>
          <div className="flex flex-wrap items-center gap-3"><span className="w-24 text-sm font-semibold text-slate-600">Seats / price</span>
            <Select label="Minimum seats" srOnlyLabel value={filters.seats ?? ''} onChange={(e) => update({ seats: e.target.value ? Number(e.target.value) : undefined })} className="w-36"><option value="">Any seats</option><option value="5">5 or more</option><option value="7">7 or more</option></Select>
            <Select label="Maximum price per day" srOnlyLabel value={filters.maxPrice ?? ''} onChange={(e) => update({ maxPrice: e.target.value ? Number(e.target.value) : undefined })} className="w-48"><option value="">Any price per day</option>{[2000, 3000, 5000, 8000].map((p) => <option key={p} value={p}>Up to {formatRupees(p)}/day</option>)}</Select></div>
        </div>

        <section className="mt-8" aria-label="Rental results" aria-busy={results.isFetching}>
          {results.isError && <Alert kind="error">{errorMessage(results.error)} <button className="font-semibold underline" onClick={() => results.refetch()}>Try again</button></Alert>}
          {results.isPending ? <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">{Array.from({ length: 6 }, (_, i) => <CardSkeleton key={i} />)}</div>
            : data && data.items.length === 0 ? (
              <EmptyState icon={SearchX} title="No cars are free for these dates" action={<Button variant="secondary" onClick={() => update({ category: undefined, fuel: undefined, transmission: undefined, seats: undefined, maxPrice: undefined })}>Clear filters</Button>}>
                Try different dates, another city, or fewer filters.
              </EmptyState>
            ) : data && (
              <>
                <div className={`grid gap-5 sm:grid-cols-2 lg:grid-cols-3 ${results.isFetching ? 'opacity-60' : ''}`}>{data.items.map((r) => <RentalCard key={r.id} rental={r} search={carryOver.toString()} />)}</div>
                <Pagination page={data.page} totalPages={data.totalPages} onChange={(p) => { update({ page: p }); window.scrollTo({ top: 0, behavior: 'smooth' }) }} />
              </>
            )}
        </section>
        <p className="mt-10 flex items-center gap-2 text-xs text-slate-500"><MapPin className="h-3.5 w-3.5" aria-hidden />Availability is re-checked when you reserve, so a car shown here can still be taken by someone else seconds earlier.</p>
      </div>
    </>
  )
}

type RentalSort = 'relevance' | 'price_asc' | 'price_desc'
