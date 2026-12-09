import type { ReactNode } from 'react'
import { Select } from '@/components/ui/Select'
import { ToggleChip } from '@/components/ui/Chip'
import type { Brand, BodyType, CityCount, FuelType, ListingFilters, Transmission } from '@/types/listing'
import { BODY_LABEL, FUEL_LABEL, formatKm, formatPrice, TRANSMISSION_LABEL } from '@/utils/format'

const PRICES = [100_000, 200_000, 300_000, 500_000, 750_000, 1_000_000, 1_500_000, 2_000_000, 3_000_000, 5_000_000]
const KMS = [10_000, 25_000, 50_000, 75_000, 100_000, 150_000]
const THIS_YEAR = new Date().getFullYear()
const YEARS = Array.from({ length: 14 }, (_, i) => THIS_YEAR - i)

function Group({ title, children }: { title: string; children: ReactNode }) {
  return (
    <fieldset className="border-b border-slate-200 py-5 first:pt-0 last:border-0">
      <legend className="mb-3 text-sm font-bold text-navy-900">{title}</legend>
      {children}
    </fieldset>
  )
}

function toggle<T>(list: T[] | undefined, v: T): T[] | undefined {
  const cur = list ?? []
  const next = cur.includes(v) ? cur.filter((x) => x !== v) : [...cur, v]
  return next.length ? next : undefined
}

const n = (v: string) => (v === '' ? undefined : Number(v))

export function FilterPanel({ filters, update, brands, cities }: {
  filters: ListingFilters
  update: (patch: Partial<ListingFilters>) => void
  brands: Brand[]
  cities: CityCount[]
}) {
  return (
    <div>
      <Group title="City">
        <Select label="City" srOnlyLabel value={filters.city ?? ''} onChange={(e) => update({ city: e.target.value || undefined })}>
          <option value="">All cities</option>
          {cities.map((c) => <option key={c.city} value={c.city}>{c.city} ({c.count})</option>)}
        </Select>
      </Group>
      <Group title="Brand">
        <div className="max-h-52 space-y-1 overflow-y-auto pr-1">
          {brands.map((b) => (
            <label key={b.slug} className="flex cursor-pointer items-center justify-between rounded-lg px-2 py-1.5 text-sm hover:bg-slate-50">
              <span className="flex items-center gap-2.5">
                <input type="checkbox" className="h-4 w-4 rounded border-slate-300 text-accent focus:ring-accent" checked={filters.brand?.includes(b.slug) ?? false} onChange={() => update({ brand: toggle(filters.brand, b.slug), model: undefined })} />
                {b.name}
              </span>
              <span className="text-xs text-slate-400">{b.listingCount}</span>
            </label>
          ))}
        </div>
      </Group>
      <Group title="Budget">
        <div className="grid grid-cols-2 gap-3">
          <Select label="Min price" srOnlyLabel value={filters.minPrice ?? ''} onChange={(e) => update({ minPrice: n(e.target.value) })}>
            <option value="">No min</option>
            {PRICES.map((p) => <option key={p} value={p}>{formatPrice(p)}</option>)}
          </Select>
          <Select label="Max price" srOnlyLabel value={filters.maxPrice ?? ''} onChange={(e) => update({ maxPrice: n(e.target.value) })}>
            <option value="">No max</option>
            {PRICES.map((p) => <option key={p} value={p}>{formatPrice(p)}</option>)}
          </Select>
        </div>
      </Group>
      <Group title="Model year">
        <div className="grid grid-cols-2 gap-3">
          <Select label="From year" srOnlyLabel value={filters.minYear ?? ''} onChange={(e) => update({ minYear: n(e.target.value) })}>
            <option value="">From</option>
            {YEARS.map((y) => <option key={y} value={y}>{y}</option>)}
          </Select>
          <Select label="To year" srOnlyLabel value={filters.maxYear ?? ''} onChange={(e) => update({ maxYear: n(e.target.value) })}>
            <option value="">To</option>
            {YEARS.map((y) => <option key={y} value={y}>{y}</option>)}
          </Select>
        </div>
      </Group>
      <Group title="Kilometres driven">
        <Select label="Max kilometres" srOnlyLabel value={filters.maxKm ?? ''} onChange={(e) => update({ maxKm: n(e.target.value) })}>
          <option value="">Any</option>
          {KMS.map((k) => <option key={k} value={k}>Up to {formatKm(k)}</option>)}
        </Select>
      </Group>
      <Group title="Fuel type">
        <div className="flex flex-wrap gap-2">
          {(['PETROL', 'DIESEL', 'CNG', 'ELECTRIC', 'HYBRID'] as FuelType[]).map((f) => (
            <ToggleChip key={f} active={filters.fuel?.includes(f) ?? false} onClick={() => update({ fuel: toggle(filters.fuel, f) })}>{FUEL_LABEL[f]}</ToggleChip>
          ))}
        </div>
      </Group>
      <Group title="Transmission">
        <div className="flex flex-wrap gap-2">
          {(['MANUAL', 'AUTOMATIC'] as Transmission[]).map((t) => (
            <ToggleChip key={t} active={filters.transmission?.includes(t) ?? false} onClick={() => update({ transmission: toggle(filters.transmission, t) })}>{TRANSMISSION_LABEL[t]}</ToggleChip>
          ))}
        </div>
      </Group>
      <Group title="Body type">
        <div className="flex flex-wrap gap-2">
          {(['HATCHBACK', 'SEDAN', 'SUV', 'MUV'] as BodyType[]).map((b) => (
            <ToggleChip key={b} active={filters.bodyType?.includes(b) ?? false} onClick={() => update({ bodyType: toggle(filters.bodyType, b) })}>{BODY_LABEL[b]}</ToggleChip>
          ))}
        </div>
      </Group>
      <Group title="Ownership">
        <Select label="Maximum previous owners" srOnlyLabel value={filters.maxOwners ?? ''} onChange={(e) => update({ maxOwners: n(e.target.value) })}>
          <option value="">Any</option>
          <option value="1">1st owner only</option>
          <option value="2">Up to 2 owners</option>
          <option value="3">Up to 3 owners</option>
        </Select>
      </Group>
    </div>
  )
}
