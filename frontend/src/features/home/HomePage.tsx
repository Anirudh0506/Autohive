import { useQuery } from '@tanstack/react-query'
import { motion } from 'framer-motion'
import { ArrowRight, BadgeCheck, CarFront, CircleHelp, KeyRound, Search, ShieldCheck, Tag, UserCheck } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Button } from '@/components/ui/Button'
import { Select } from '@/components/ui/Select'
import { Skeleton } from '@/components/ui/Skeleton'
import { RentalCard } from '@/components/domain/RentalCard'
import { VehicleCard } from '@/components/domain/VehicleCard'
import { useAuth } from '@/features/authentication/useAuth'
import { insightsApi } from '@/features/insights/api'
import { listingsApi } from '@/features/listings/api'
import { ListingCardActions } from '@/features/listings/components/ListingCardActions'
import { formatPrice } from '@/utils/format'

type Tab = 'buy' | 'rent' | 'sell'
const TABS: { id: Tab; label: string; Icon: typeof CarFront }[] = [
  { id: 'buy', label: 'Buy', Icon: CarFront },
  { id: 'rent', label: 'Rent', Icon: KeyRound },
  { id: 'sell', label: 'Sell', Icon: Tag },
]

const pad = (n: number) => String(n).padStart(2, '0')
function localInput(d: Date) {
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:00`
}

function SearchCard({ cities }: { cities: string[] }) {
  const [tab, setTab] = useState<Tab>('buy')
  const navigate = useNavigate()
  const [q, setQ] = useState('')
  const [budget, setBudget] = useState('')
  const [city, setCity] = useState('')
  const tomorrow = new Date(Date.now() + 24 * 3600_000)
  const [from, setFrom] = useState(localInput(new Date(tomorrow.setHours(10, 0, 0, 0))))
  const [to, setTo] = useState(localInput(new Date(tomorrow.getTime() + 2 * 24 * 3600_000)))

  const submit = (e: FormEvent) => {
    e.preventDefault()
    if (tab === 'buy') {
      const p = new URLSearchParams()
      if (q.trim()) p.set('q', q.trim())
      if (city) p.set('city', city)
      if (budget) p.set('maxPrice', budget)
      navigate(`/buy?${p}`)
    } else if (tab === 'rent') {
      const p = new URLSearchParams({ from: new Date(from).toISOString(), to: new Date(to).toISOString() })
      if (city) p.set('city', city)
      navigate(`/rent?${p}`)
    } else navigate('/sell')
  }

  return (
    <div className="w-full max-w-3xl rounded-3xl bg-white/95 p-2 shadow-2xl shadow-black/30 backdrop-blur">
      <div role="tablist" aria-label="What would you like to do" className="flex gap-1 p-1">
        {TABS.map(({ id, label, Icon }) => (
          <button key={id} type="button" role="tab" aria-selected={tab === id} onClick={() => setTab(id)}
            className={`flex flex-1 items-center justify-center gap-2 rounded-2xl py-3 text-sm font-bold transition-colors ${tab === id ? 'bg-navy-900 text-white' : 'text-navy-800 hover:bg-slate-100'}`}>
            <Icon className="h-4 w-4" aria-hidden /> {label}
          </button>
        ))}
      </div>
      <form onSubmit={submit} className="grid gap-3 p-3 pt-4 md:grid-cols-[1fr_auto]" aria-label={`${tab} search`}>
        {tab === 'buy' && (
          <div className="grid gap-3 sm:grid-cols-[1.4fr_1fr_1fr]">
            <div><label htmlFor="hq" className="sr-only">Brand, model or city</label>
              <div className="relative"><Search className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" aria-hidden />
                <input id="hq" value={q} onChange={(e) => setQ(e.target.value)} placeholder="Brand or model, e.g. Creta" className="w-full rounded-xl border border-slate-300 bg-white py-2.5 pl-10 pr-3 text-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30" /></div></div>
            <Select label="City" srOnlyLabel value={city} onChange={(e) => setCity(e.target.value)}><option value="">All cities</option>{cities.map((c) => <option key={c}>{c}</option>)}</Select>
            <Select label="Budget" srOnlyLabel value={budget} onChange={(e) => setBudget(e.target.value)}>
              <option value="">Any budget</option>
              {[500_000, 800_000, 1_200_000, 2_000_000, 3_500_000].map((v) => <option key={v} value={v}>Under {formatPrice(v)}</option>)}
            </Select>
          </div>
        )}
        {tab === 'rent' && (
          <div className="grid gap-3 sm:grid-cols-3">
            <Select label="Pickup city" srOnlyLabel value={city} onChange={(e) => setCity(e.target.value)}>
              <option value="">Any city</option>{['Hyderabad', 'Bengaluru', 'Mumbai', 'Delhi', 'Pune', 'Chennai', 'Kochi', 'Goa'].map((c) => <option key={c}>{c}</option>)}</Select>
            <div><label htmlFor="hf" className="sr-only">Pickup date and time</label><input id="hf" type="datetime-local" value={from} onChange={(e) => setFrom(e.target.value)} className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5 text-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30" /></div>
            <div><label htmlFor="ht" className="sr-only">Return date and time</label><input id="ht" type="datetime-local" value={to} onChange={(e) => setTo(e.target.value)} className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5 text-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30" /></div>
          </div>
        )}
        {tab === 'sell' && <p className="self-center px-1 text-sm text-slate-600">List your car in a few guided steps. Get an indicative price, upload photos and reach buyers.</p>}
        <Button type="submit" className="h-11 px-7 text-base">{tab === 'sell' ? 'Start selling' : tab === 'rent' ? 'Find cars' : 'Search'}</Button>
      </form>
    </div>
  )
}

function SectionHead({ title, sub, to, cta = 'View all' }: { title: string; sub?: string; to?: string; cta?: string }) {
  return (
    <div className="flex items-end justify-between gap-4">
      <div><h2 className="text-2xl font-extrabold tracking-tight md:text-3xl">{title}</h2>{sub && <p className="mt-1 text-slate-600">{sub}</p>}</div>
      {to && <Link to={to} className="hidden shrink-0 items-center gap-1 font-semibold text-accent hover:underline sm:inline-flex">{cta} <ArrowRight className="h-4 w-4" aria-hidden /></Link>}
    </div>
  )
}

export default function HomePage() {
  const q = useQuery({ queryKey: ['home'], queryFn: listingsApi.home, staleTime: 60_000 })
  const d = q.data
  const { isAuthenticated } = useAuth()
  const recs = useQuery({ queryKey: ['recommendations'], queryFn: () => insightsApi.recommendations(4), enabled: isAuthenticated, staleTime: 60_000 })

  return (
    <>
      <section className="relative isolate overflow-hidden bg-navy-950 text-white">
        {d?.hero && <img src={d.hero.url} alt={d.hero.alt} fetchPriority="high" className="absolute inset-0 -z-20 h-full w-full object-cover object-[60%_50%]" />}
        <div className="absolute inset-0 -z-10 bg-gradient-to-r from-navy-950 via-navy-950/80 to-navy-950/10" />
        <div className="absolute inset-x-0 bottom-0 -z-10 h-40 bg-gradient-to-t from-navy-950/70 to-transparent" />
        <div className="mx-auto flex min-h-[620px] max-w-7xl flex-col justify-center px-4 py-20 md:py-28">
          <motion.div initial={{ opacity: 0, y: 18 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.5 }} className="max-w-2xl">
            <p className="text-sm font-bold uppercase tracking-[0.2em] text-blue-300">Buy · Sell · Rent</p>
            <h1 className="mt-4 text-4xl font-extrabold leading-[1.05] tracking-tight md:text-6xl">Every car decision, in one trusted place.</h1>
            <p className="mt-5 max-w-xl text-lg text-slate-200">Used cars you can compare honestly, a simple way to sell, and self-drive rentals by the hour or day. We label what is verified and what is not.</p>
          </motion.div>
          <motion.div initial={{ opacity: 0, y: 24 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.5, delay: 0.1 }} className="mt-10">
            <SearchCard cities={(d?.cities ?? []).map((c) => c.city)} />
          </motion.div>
          {d?.hero && (
            <p className="absolute bottom-3 right-4 max-w-[60%] text-right text-[11px] text-white/70">
              Photo: <a className="underline" href={d.hero.attribution.sourceUrl ?? '#'} target="_blank" rel="noopener noreferrer">{d.hero.attribution.author}</a>, {d.hero.attribution.license} · <Link to="/credits" className="underline">All credits</Link>
            </p>
          )}
        </div>
      </section>

      <section aria-label="AutoHive at a glance" className="border-b border-slate-200 bg-white">
        <dl className="mx-auto grid max-w-7xl grid-cols-2 gap-y-4 px-4 py-6 text-center md:grid-cols-4">
          {[
            [d?.stats.activeListings, 'Cars for sale'], [d?.stats.rentalListings, 'Cars to rent'], [d?.stats.brands, 'Popular brands'], [d?.stats.cities, 'Cities'],
          ].map(([v, label]) => (
            <div key={label as string}><dd className="text-3xl font-extrabold text-navy-900">{v === undefined ? <Skeleton className="mx-auto h-8 w-12" /> : (v as number).toLocaleString('en-IN')}</dd><dt className="text-sm text-slate-500">{label}</dt></div>
          ))}
        </dl>
      </section>

      <div className="mx-auto max-w-7xl space-y-20 px-4 py-16">
        {recs.data?.personalised && recs.data.items.length > 0 && (
          <section aria-labelledby="recs-h">
            <SectionHead title="Recommended for you" sub={`Based on ${recs.data.basedOn}.`} to="/account/wishlist" />
            <h2 id="recs-h" className="sr-only">Recommended cars</h2>
            <div className="mt-6 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
              {recs.data.items.slice(0, 4).map((l) => <VehicleCard key={l.id} listing={l} actions={<ListingCardActions listing={l} />} />)}
            </div>
          </section>
        )}
        <section aria-labelledby="featured-h">
          <SectionHead title="Featured used cars" sub="Hand-picked listings with complete details." to="/buy" />
          <h2 id="featured-h" className="sr-only">Featured cars</h2>
          <div className="mt-6 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
            {d ? d.featured.slice(0, 4).map((l) => <VehicleCard key={l.id} listing={l} actions={<ListingCardActions listing={l} />} />) : Array.from({ length: 4 }, (_, i) => <Skeleton key={i} className="h-80" />)}
          </div>
        </section>

        <section aria-labelledby="brand-h">
          <SectionHead title="Shop by brand" to="/buy" />
          <h2 id="brand-h" className="sr-only">Brands</h2>
          <ul className="mt-6 grid grid-cols-2 gap-3 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6">
            {(d?.brands ?? []).map((b) => (
              <li key={b.slug}>
                <Link to={`/buy?brand=${b.slug}`} className="group flex h-full flex-col rounded-2xl border border-slate-200 bg-white p-4 transition hover:-translate-y-0.5 hover:border-accent hover:shadow-card">
                  <span className="flex h-11 w-11 items-center justify-center rounded-xl bg-navy-900 text-lg font-extrabold text-white">{b.name.charAt(0)}</span>
                  <span className="mt-3 font-bold leading-tight">{b.name}</span>
                  <span className="text-xs text-slate-500">{b.listingCount} {b.listingCount === 1 ? 'car' : 'cars'}</span>
                </Link>
              </li>
            ))}
          </ul>
        </section>

        <section aria-labelledby="budget-h">
          <SectionHead title="Browse by budget" />
          <h2 id="budget-h" className="sr-only">Budgets</h2>
          <ul className="mt-6 grid grid-cols-2 gap-3 md:grid-cols-3 lg:grid-cols-6">
            {(d?.budgets ?? []).map((b) => (
              <li key={b.label}>
                <Link to={`/buy?${b.min ? `minPrice=${b.min}&` : ''}${b.max ? `maxPrice=${b.max}` : ''}`} className="block rounded-2xl border border-slate-200 bg-white p-4 text-center transition hover:-translate-y-0.5 hover:border-accent hover:shadow-card">
                  <span className="block font-bold">{b.label}</span><span className="text-xs text-slate-500">{b.count} cars</span>
                </Link>
              </li>
            ))}
          </ul>
        </section>

        {d && d.popularRentals.length > 0 && (
          <section aria-labelledby="rent-h">
            <SectionHead title="Popular rental cars" sub="Self-drive by the hour or day. Prices are shown before taxes and fees." to="/rent" />
            <h2 id="rent-h" className="sr-only">Rentals</h2>
            <div className="mt-6 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">{d.popularRentals.slice(0, 3).map((r) => <RentalCard key={r.id} rental={r} />)}</div>
          </section>
        )}

        <section aria-labelledby="recent-h">
          <SectionHead title="Recently added" to="/buy?sort=newest" />
          <h2 id="recent-h" className="sr-only">Recent</h2>
          <div className="mt-6 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
            {d ? d.recent.slice(0, 4).map((l) => <VehicleCard key={l.id} listing={l} actions={<ListingCardActions listing={l} />} />) : Array.from({ length: 4 }, (_, i) => <Skeleton key={i} className="h-80" />)}
          </div>
        </section>

        <section aria-labelledby="how-h">
          <h2 id="how-h" className="text-2xl font-extrabold tracking-tight md:text-3xl">How AutoHive works</h2>
          <div className="mt-8 grid gap-6 md:grid-cols-3">
            {[
              { Icon: CarFront, t: 'Buy with clarity', p: 'Filter by what matters, compare up to three cars, read the Trust Profile, then request a callback or test drive.', to: '/buy', c: 'Browse cars' },
              { Icon: Tag, t: 'Sell without the hassle', p: 'Add your car in guided steps, upload photos and we review the listing before it goes live. Enquiries land in your dashboard.', to: '/sell', c: 'List your car' },
              { Icon: KeyRound, t: 'Rent for a day or a month', p: 'Pick a city and dates. We show only cars that are actually free, with the full price up front.', to: '/rent', c: 'Find a rental' },
            ].map(({ Icon, t, p, to, c }) => (
              <div key={t} className="rounded-2xl border border-slate-200 bg-white p-7 shadow-card">
                <span className="flex h-12 w-12 items-center justify-center rounded-2xl bg-accent/10 text-accent"><Icon className="h-6 w-6" aria-hidden /></span>
                <h3 className="mt-5 text-xl font-bold">{t}</h3><p className="mt-2 text-slate-600">{p}</p>
                <Link to={to} className="mt-5 inline-flex items-center gap-1 font-semibold text-accent hover:underline">{c} <ArrowRight className="h-4 w-4" aria-hidden /></Link>
              </div>
            ))}
          </div>
        </section>
      </div>

      <section className="bg-navy-900 text-white" aria-labelledby="trust-home-h">
        <div className="mx-auto grid max-w-7xl gap-10 px-4 py-16 md:grid-cols-2 md:items-center">
          <div>
            <span className="flex h-12 w-12 items-center justify-center rounded-2xl bg-white/10"><ShieldCheck className="h-6 w-6 text-blue-300" aria-hidden /></span>
            <h2 id="trust-home-h" className="mt-5 text-3xl font-extrabold tracking-tight md:text-4xl">Trust you can read at a glance</h2>
            <p className="mt-4 text-lg text-slate-300">Every detail on a car is labelled by where it came from. We would rather show "Not available" than imply a clean history we cannot prove.</p>
          </div>
          <ul className="space-y-3">
            {[
              { Icon: BadgeCheck, c: 'bg-emerald-50 text-emerald-700', l: 'Verified', t: 'Checked by AutoHive against a document or inspection.' },
              { Icon: UserCheck, c: 'bg-amber-50 text-amber-800', l: 'Seller-provided', t: 'Stated by the seller, not independently checked.' },
              { Icon: CircleHelp, c: 'bg-slate-100 text-slate-600', l: 'Not available', t: 'No information. We never assume a clean history.' },
            ].map(({ Icon, c, l, t }) => (
              <li key={l} className="flex items-center gap-4 rounded-2xl bg-white/5 p-4 ring-1 ring-white/10">
                <span className={`inline-flex items-center gap-1.5 rounded-full px-3 py-1.5 text-xs font-bold ${c}`}><Icon className="h-4 w-4" aria-hidden />{l}</span>
                <span className="text-sm text-slate-200">{t}</span>
              </li>
            ))}
          </ul>
        </div>
      </section>

      <section className="mx-auto max-w-7xl px-4 py-16">
        <div className="flex flex-col items-start justify-between gap-6 rounded-3xl bg-gradient-to-r from-accent to-accent-600 p-10 text-white md:flex-row md:items-center">
          <div><h2 className="text-3xl font-extrabold tracking-tight">Ready to sell your car?</h2><p className="mt-2 max-w-xl text-blue-100">Create a free listing, add photos, and let verified-minded buyers come to you.</p></div>
          <Link to="/sell" className="inline-flex items-center gap-2 rounded-xl bg-white px-7 py-3.5 font-bold text-accent-600 shadow hover:bg-blue-50">Start selling <ArrowRight className="h-4 w-4" aria-hidden /></Link>
        </div>
      </section>
    </>
  )
}
