import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { SearchX, SlidersHorizontal, X } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/Button'
import { RemovableChip } from '@/components/ui/Chip'
import { EmptyState } from '@/components/ui/EmptyState'
import { Pagination } from '@/components/ui/Pagination'
import { Select } from '@/components/ui/Select'
import { CardSkeleton } from '@/components/ui/Skeleton'
import { VehicleCard } from '@/components/domain/VehicleCard'
import { Alert } from '@/components/ui/Alert'
import { useDebounce } from '@/hooks/useDebounce'
import { errorMessage } from '@/services/errors'
import { BODY_LABEL, FUEL_LABEL, formatKm, formatPrice, TRANSMISSION_LABEL } from '@/utils/format'
import { listingsApi, searchListings } from '../api'
import { FilterPanel } from '../components/FilterPanel'
import { ListingCardActions } from '../components/ListingCardActions'
import { activeFilterCount, useListingFilters } from '../useListingFilters'

export default function BuyPage() {
  const { filters, update, clear } = useListingFilters()
  const [drawer, setDrawer] = useState(false)
  const [text, setText] = useState(filters.q ?? '')
  const debouncedText = useDebounce(text, 350)

  // keep the box in sync when the URL changes from outside (back button, chip removal, "clear")
  useEffect(() => setText(filters.q ?? ''), [filters.q])
  useEffect(() => {
    if ((debouncedText || undefined) !== filters.q) update({ q: debouncedText || undefined })
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [debouncedText])

  const results = useQuery({ queryKey: ['listings', filters], queryFn: () => searchListings(filters), placeholderData: keepPreviousData })
  const brands = useQuery({ queryKey: ['brands'], queryFn: listingsApi.brands, staleTime: 5 * 60_000 })
  const cities = useQuery({ queryKey: ['cities'], queryFn: listingsApi.cities, staleTime: 5 * 60_000 })

  const count = activeFilterCount(filters)
  const data = results.data
  const brandName = (slug: string) => brands.data?.find((b) => b.slug === slug)?.name ?? slug

  const panel = <FilterPanel filters={filters} update={update} brands={brands.data ?? []} cities={cities.data ?? []} />

  return (
    <div className="mx-auto max-w-7xl px-4 py-8">
      <div className="flex flex-col gap-1 md:flex-row md:items-end md:justify-between">
        <div>
          <h1 className="text-3xl font-extrabold tracking-tight">Used cars{filters.city ? ` in ${filters.city}` : ' across India'}</h1>
          <p className="mt-1 text-sm text-slate-600" aria-live="polite">
            {data ? `${data.totalElements.toLocaleString('en-IN')} car${data.totalElements === 1 ? '' : 's'} found` : 'Searching…'}
          </p>
        </div>
        <div className="mt-4 flex flex-wrap items-center gap-3 md:mt-0">
          <div className="relative min-w-[16rem] flex-1 md:flex-none">
            <label htmlFor="car-search" className="sr-only">Search by brand, model or city</label>
            <input id="car-search" type="search" value={text} onChange={(e) => setText(e.target.value)} placeholder="Search brand, model or city" className="w-full rounded-xl border border-slate-300 bg-white py-2.5 pl-4 pr-3 text-sm shadow-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30 md:w-72" />
          </div>
          <Select label="Sort by" srOnlyLabel value={filters.sort ?? 'relevance'} onChange={(e) => update({ sort: e.target.value as typeof filters.sort })} className="w-44">
            <option value="relevance">Relevance</option>
            <option value="newest">Newest listings</option>
            <option value="price_asc">Price: low to high</option>
            <option value="price_desc">Price: high to low</option>
          </Select>
          <Button variant="secondary" className="lg:hidden" onClick={() => setDrawer(true)}>
            <SlidersHorizontal className="h-4 w-4" aria-hidden /> Filters{count ? ` (${count})` : ''}
          </Button>
        </div>
      </div>

      {count > 0 && (
        <div className="mt-5 flex flex-wrap items-center gap-2" aria-label="Active filters">
          {filters.city && <RemovableChip onRemove={() => update({ city: undefined })}>{filters.city}</RemovableChip>}
          {filters.brand?.map((b) => <RemovableChip key={b} onRemove={() => update({ brand: filters.brand!.filter((x) => x !== b) })}>{brandName(b)}</RemovableChip>)}
          {filters.model && <RemovableChip onRemove={() => update({ model: undefined })}>{filters.model}</RemovableChip>}
          {filters.minPrice !== undefined && <RemovableChip onRemove={() => update({ minPrice: undefined })}>{`From ${formatPrice(filters.minPrice)}`}</RemovableChip>}
          {filters.maxPrice !== undefined && <RemovableChip onRemove={() => update({ maxPrice: undefined })}>{`Up to ${formatPrice(filters.maxPrice)}`}</RemovableChip>}
          {filters.minYear !== undefined && <RemovableChip onRemove={() => update({ minYear: undefined })}>{`${filters.minYear}+`}</RemovableChip>}
          {filters.maxYear !== undefined && <RemovableChip onRemove={() => update({ maxYear: undefined })}>{`Until ${filters.maxYear}`}</RemovableChip>}
          {filters.maxKm !== undefined && <RemovableChip onRemove={() => update({ maxKm: undefined })}>{`Up to ${formatKm(filters.maxKm)}`}</RemovableChip>}
          {filters.maxOwners !== undefined && <RemovableChip onRemove={() => update({ maxOwners: undefined })}>{`Up to ${filters.maxOwners} owner${filters.maxOwners > 1 ? 's' : ''}`}</RemovableChip>}
          {filters.fuel?.map((f) => <RemovableChip key={f} onRemove={() => update({ fuel: filters.fuel!.filter((x) => x !== f) })}>{FUEL_LABEL[f]}</RemovableChip>)}
          {filters.transmission?.map((t) => <RemovableChip key={t} onRemove={() => update({ transmission: filters.transmission!.filter((x) => x !== t) })}>{TRANSMISSION_LABEL[t]}</RemovableChip>)}
          {filters.bodyType?.map((b) => <RemovableChip key={b} onRemove={() => update({ bodyType: filters.bodyType!.filter((x) => x !== b) })}>{BODY_LABEL[b]}</RemovableChip>)}
          <button type="button" onClick={clear} className="text-sm font-semibold text-slate-600 underline hover:text-navy-900">Clear all</button>
        </div>
      )}

      <div className="mt-8 grid gap-8 lg:grid-cols-[18rem_1fr]">
        <aside className="hidden lg:block" aria-label="Filters">
          <div className="sticky top-24 max-h-[calc(100vh-7rem)] overflow-y-auto rounded-2xl border border-slate-200 bg-white p-5 shadow-card">{panel}</div>
        </aside>

        <section aria-label="Search results" aria-busy={results.isFetching}>
          {results.isError && <Alert kind="error">{errorMessage(results.error)} <button className="font-semibold underline" onClick={() => results.refetch()}>Try again</button></Alert>}
          {results.isPending ? (
            <div className="grid gap-5 sm:grid-cols-2 xl:grid-cols-3">{Array.from({ length: 6 }, (_, i) => <CardSkeleton key={i} />)}</div>
          ) : data && data.items.length === 0 ? (
            <EmptyState icon={SearchX} title="No cars match these filters" action={<Button onClick={clear}>Clear all filters</Button>}>
              Try widening your budget, removing a brand, or choosing a different city.
            </EmptyState>
          ) : (
            data && (
              <>
                <div className={`grid gap-5 transition-opacity sm:grid-cols-2 xl:grid-cols-3 ${results.isFetching ? 'opacity-60' : ''}`}>
                  {data.items.map((l) => <VehicleCard key={l.id} listing={l} actions={<ListingCardActions listing={l} />} />)}
                </div>
                <Pagination page={data.page} totalPages={data.totalPages} onChange={(p) => { update({ page: p }); window.scrollTo({ top: 0, behavior: 'smooth' }) }} />
              </>
            )
          )}
        </section>
      </div>

      {drawer && (
        <div className="fixed inset-0 z-50 lg:hidden" role="dialog" aria-modal="true" aria-label="Filters">
          <button type="button" aria-label="Close filters" className="absolute inset-0 bg-black/50" onClick={() => setDrawer(false)} />
          <div className="absolute inset-y-0 right-0 flex w-[88%] max-w-sm flex-col bg-white shadow-2xl">
            <div className="flex items-center justify-between border-b border-slate-200 p-4">
              <h2 className="text-lg font-bold">Filters</h2>
              <button type="button" onClick={() => setDrawer(false)} aria-label="Close" className="rounded-full p-2 hover:bg-slate-100"><X className="h-5 w-5" /></button>
            </div>
            <div className="flex-1 overflow-y-auto p-4">{panel}</div>
            <div className="flex gap-3 border-t border-slate-200 p-4">
              <Button variant="secondary" className="flex-1" onClick={clear}>Clear</Button>
              <Button className="flex-1" onClick={() => setDrawer(false)}>Show {data ? data.totalElements : ''} cars</Button>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
