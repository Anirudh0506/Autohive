import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { CalendarClock, Eye, Heart, MessageSquare, Pencil, Plus, Tag } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { EmptyState } from '@/components/ui/EmptyState'
import { PageSpinner } from '@/components/ui/Spinner'
import { engagementApi as _e, sellApi } from '@/features/engagement/api'
import { DRIVE_STYLE, StatusPill } from '@/features/engagement/pages/ActivityPage'
import { errorMessage } from '@/services/errors'
import { toast } from '@/store/toastStore'
import type { ListingStatus } from '@/types/listing'
import type { SellerEnquiry, SellerListing, SellerTestDrive } from '@/types/sell'
import { formatDate, formatPhone, formatPrice, timeAgo } from '@/utils/format'

void _e

const STATUS: Record<ListingStatus, { label: string; cls: string }> = {
  DRAFT: { label: 'Draft', cls: 'bg-slate-100 text-slate-700' },
  PENDING_REVIEW: { label: 'In review', cls: 'bg-amber-50 text-amber-800' },
  ACTIVE: { label: 'Live', cls: 'bg-emerald-50 text-emerald-700' },
  PAUSED: { label: 'Paused', cls: 'bg-slate-100 text-slate-600' },
  REJECTED: { label: 'Needs changes', cls: 'bg-red-50 text-red-700' },
  SOLD: { label: 'Sold', cls: 'bg-blue-50 text-blue-700' },
  REMOVED: { label: 'Removed', cls: 'bg-slate-100 text-slate-500' },
}

function Stat({ label, value, Icon, highlight }: { label: string; value: number; Icon: typeof Eye; highlight?: boolean }) {
  return (
    <div className={`rounded-2xl border p-5 shadow-card ${highlight && value > 0 ? 'border-accent bg-accent/5' : 'border-slate-200 bg-white'}`}>
      <Icon className="h-5 w-5 text-accent" aria-hidden />
      <p className="mt-3 text-3xl font-extrabold tracking-tight">{value.toLocaleString('en-IN')}</p>
      <p className="text-sm text-slate-600">{label}</p>
    </div>
  )
}

function ListingRow({ l }: { l: SellerListing }) {
  const qc = useQueryClient()
  const refresh = () => { void qc.invalidateQueries({ queryKey: ['seller-listings'] }); void qc.invalidateQueries({ queryKey: ['seller-dashboard'] }) }
  const act = useMutation({
    mutationFn: ({ fn }: { fn: (id: string) => Promise<unknown>; done: string }) => fn(l.summary.id),
    onSuccess: (_d, v) => { toast.success(v.done); refresh() },
    onError: (e) => toast.error(errorMessage(e)),
  })
  const s = STATUS[l.status]
  const run = (fn: (id: string) => Promise<unknown>, done: string) => act.mutate({ fn, done })
  return (
    <li className="flex flex-col gap-4 rounded-2xl border border-slate-200 bg-white p-4 shadow-card sm:flex-row">
      <div className="h-28 w-full shrink-0 overflow-hidden rounded-xl bg-slate-200 sm:w-44">
        {l.images[0] ? <img src={l.images[0].thumbUrl} alt="" className="h-full w-full object-cover" /> : <div className="flex h-full items-center justify-center text-xs text-slate-500">No photos</div>}
      </div>
      <div className="min-w-0 flex-1">
        <div className="flex flex-wrap items-center gap-2"><StatusPill text={s.label} cls={s.cls} />{l.demo && <StatusPill text="Demo" cls="bg-navy-900/10 text-navy-800" />}</div>
        <h3 className="mt-1.5 truncate text-lg font-bold">{l.summary.title}</h3>
        <p className="text-sm text-slate-600">{formatPrice(l.summary.price)} · {l.summary.city} · created {timeAgo(l.createdAt)}</p>
        {l.status === 'REJECTED' && l.rejectReason && <p className="mt-2 rounded-lg bg-red-50 p-2.5 text-sm text-red-800"><strong>Reviewer note: </strong>{l.rejectReason}</p>}
        <p className="mt-2 flex flex-wrap gap-x-5 gap-y-1 text-sm text-slate-500">
          <span className="inline-flex items-center gap-1.5"><Eye className="h-4 w-4" aria-hidden />{l.stats.views} views</span>
          <span className="inline-flex items-center gap-1.5"><Heart className="h-4 w-4" aria-hidden />{l.stats.favourites} saved</span>
          <span className="inline-flex items-center gap-1.5"><MessageSquare className="h-4 w-4" aria-hidden />{l.stats.enquiries} enquiries</span>
          <span className="inline-flex items-center gap-1.5"><CalendarClock className="h-4 w-4" aria-hidden />{l.stats.testDrives} test drives</span>
        </p>
        <div className="mt-3 flex flex-wrap gap-2">
          {['DRAFT', 'REJECTED', 'PAUSED', 'ACTIVE'].includes(l.status) && <Link to={`/sell/${l.summary.id}/edit`}><Button size="sm" variant="secondary"><Pencil className="h-3.5 w-3.5" aria-hidden />Edit</Button></Link>}
          {(l.status === 'DRAFT' || l.status === 'REJECTED') && <Button size="sm" loading={act.isPending} onClick={() => run(sellApi.submit, 'Submitted for review')}>Submit for review</Button>}
          {l.status === 'ACTIVE' && <><Link to={`/cars/${l.summary.id}`}><Button size="sm" variant="secondary">View</Button></Link><Button size="sm" variant="secondary" onClick={() => run(sellApi.pause, 'Listing paused')}>Pause</Button><Button size="sm" variant="secondary" onClick={() => run(sellApi.markSold, 'Marked as sold')}>Mark sold</Button></>}
          {l.status === 'PAUSED' && <><Button size="sm" onClick={() => run(sellApi.resume, 'Listing is live again')}>Resume</Button><Button size="sm" variant="secondary" onClick={() => run(sellApi.markSold, 'Marked as sold')}>Mark sold</Button></>}
          {!['SOLD', 'REMOVED'].includes(l.status) && <Button size="sm" variant="ghost" className="text-red-600" onClick={() => { if (window.confirm('Remove this listing? This cannot be undone.')) run(sellApi.deactivate, 'Listing removed') }}>Remove</Button>}
        </div>
      </div>
    </li>
  )
}

function EnquiryRow({ e }: { e: SellerEnquiry }) {
  const qc = useQueryClient()
  const [text, setText] = useState('')
  const [open, setOpen] = useState(false)
  const reply = useMutation({
    mutationFn: () => sellApi.reply(e.id, text),
    onSuccess: () => { toast.success('Reply sent'); setOpen(false); void qc.invalidateQueries({ queryKey: ['seller-enquiries'] }); void qc.invalidateQueries({ queryKey: ['seller-dashboard'] }) },
    onError: (err) => toast.error(errorMessage(err)),
  })
  return (
    <li className="rounded-2xl border border-slate-200 bg-white p-5 shadow-card">
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div><p className="font-bold">{e.buyerName} <span className="font-normal text-slate-500">· {e.kind === 'CALLBACK' ? 'asked for a callback' : 'sent a message'}</span></p>
          <p className="text-sm text-slate-600">About <Link className="underline" to={`/cars/${e.listing.id}`}>{e.listing.title}</Link> · {timeAgo(e.createdAt)}</p></div>
        <StatusPill text={e.status === 'NEW' ? 'New' : 'Replied'} cls={e.status === 'NEW' ? 'bg-accent/10 text-accent-600' : 'bg-emerald-50 text-emerald-700'} />
      </div>
      {e.message && <p className="mt-3 rounded-xl bg-slate-50 p-3 text-sm">{e.message}</p>}
      <p className="mt-3 text-sm"><strong>Phone:</strong> <a href={`tel:${e.contactPhone}`} className="text-accent underline">{formatPhone(e.contactPhone)}</a></p>
      {e.reply && <p className="mt-2 rounded-xl bg-accent/5 p-3 text-sm"><strong className="text-accent-600">Your reply: </strong>{e.reply}</p>}
      {e.status === 'NEW' && !open && <Button size="sm" className="mt-3" onClick={() => setOpen(true)}>Reply</Button>}
      {open && (
        <form className="mt-3 space-y-2" onSubmit={(ev) => { ev.preventDefault(); if (text.trim()) reply.mutate() }}>
          <label htmlFor={`r-${e.id}`} className="sr-only">Your reply</label>
          <textarea id={`r-${e.id}`} rows={3} value={text} onChange={(ev) => setText(ev.target.value)} className="block w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30" placeholder="Write a reply" />
          <div className="flex gap-2"><Button size="sm" type="submit" loading={reply.isPending} disabled={!text.trim()}>Send reply</Button><Button size="sm" variant="ghost" onClick={() => setOpen(false)}>Cancel</Button></div>
        </form>
      )}
    </li>
  )
}

function DriveRow({ t }: { t: SellerTestDrive }) {
  const qc = useQueryClient()
  const decide = useMutation({
    mutationFn: (status: SellerTestDrive['status']) => sellApi.decideTestDrive(t.id, status),
    onSuccess: () => { void qc.invalidateQueries({ queryKey: ['seller-drives'] }); void qc.invalidateQueries({ queryKey: ['seller-dashboard'] }) },
    onError: (err) => toast.error(errorMessage(err)),
  })
  return (
    <li className="rounded-2xl border border-slate-200 bg-white p-5 shadow-card">
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div><p className="font-bold">{t.buyerName}</p><p className="text-sm text-slate-600">{t.listing.title}</p></div>
        <StatusPill text={t.status[0] + t.status.slice(1).toLowerCase()} cls={DRIVE_STYLE[t.status]} />
      </div>
      <p className="mt-2 flex items-center gap-1.5 text-sm"><CalendarClock className="h-4 w-4 text-slate-400" aria-hidden />{formatDate(t.preferredAt, true)} · <a className="text-accent underline" href={`tel:${t.contactPhone}`}>{formatPhone(t.contactPhone)}</a></p>
      {t.note && <p className="mt-2 text-sm text-slate-600">Note: {t.note}</p>}
      <div className="mt-3 flex gap-2">
        {t.status === 'REQUESTED' && <><Button size="sm" loading={decide.isPending} onClick={() => decide.mutate('ACCEPTED')}>Accept</Button><Button size="sm" variant="secondary" onClick={() => decide.mutate('DECLINED')}>Decline</Button></>}
        {t.status === 'ACCEPTED' && <><Button size="sm" loading={decide.isPending} onClick={() => decide.mutate('COMPLETED')}>Mark completed</Button><Button size="sm" variant="secondary" onClick={() => decide.mutate('DECLINED')}>Cancel</Button></>}
      </div>
    </li>
  )
}

export default function SellerDashboardPage() {
  const [tab, setTab] = useState<'listings' | 'enquiries' | 'drives'>('listings')
  const dash = useQuery({ queryKey: ['seller-dashboard'], queryFn: sellApi.dashboard })
  const listings = useQuery({ queryKey: ['seller-listings'], queryFn: () => sellApi.list() })
  const enquiries = useQuery({ queryKey: ['seller-enquiries'], queryFn: sellApi.enquiries })
  const drives = useQuery({ queryKey: ['seller-drives'], queryFn: sellApi.testDrives })
  const d = dash.data

  return (
    <div>
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div><h1 className="text-3xl font-extrabold tracking-tight">Seller dashboard</h1><p className="mt-1 text-slate-600">Your listings, enquiries and test-drive requests.</p></div>
        <Link to="/sell/new"><Button><Plus className="h-4 w-4" aria-hidden />List a car</Button></Link>
      </div>
      {dash.isError && <div className="mt-4"><Alert kind="error">{errorMessage(dash.error)}</Alert></div>}
      <div className="mt-6 grid grid-cols-2 gap-4 lg:grid-cols-4">
        <Stat label="Live listings" value={d?.active ?? 0} Icon={Tag} />
        <Stat label="Total views" value={d?.totalViews ?? 0} Icon={Eye} />
        <Stat label="Times saved" value={d?.favouritesReceived ?? 0} Icon={Heart} />
        <Stat label="New enquiries" value={d?.newEnquiries ?? 0} Icon={MessageSquare} highlight />
      </div>
      {d && (d.pendingReview > 0 || d.pendingTestDrives > 0 || d.rejected > 0) && (
        <div className="mt-4 space-y-2">
          {d.pendingReview > 0 && <Alert kind="info">{d.pendingReview} listing{d.pendingReview > 1 ? 's are' : ' is'} waiting for review.</Alert>}
          {d.rejected > 0 && <Alert kind="warning">{d.rejected} listing{d.rejected > 1 ? 's need' : ' needs'} changes before they can go live.</Alert>}
          {d.pendingTestDrives > 0 && <Alert kind="info">{d.pendingTestDrives} test-drive request{d.pendingTestDrives > 1 ? 's' : ''} waiting for your answer.</Alert>}
        </div>
      )}

      <div role="tablist" className="mt-8 inline-flex rounded-xl bg-slate-100 p-1 text-sm font-semibold">
        {([['listings', `Listings (${listings.data?.length ?? 0})`], ['enquiries', `Enquiries (${enquiries.data?.length ?? 0})`], ['drives', `Test drives (${drives.data?.length ?? 0})`]] as const).map(([k, label]) => (
          <button key={k} role="tab" aria-selected={tab === k} onClick={() => setTab(k)} className={`rounded-lg px-4 py-2 ${tab === k ? 'bg-white shadow-sm' : 'text-slate-600'}`}>{label}</button>
        ))}
      </div>

      <div className="mt-6">
        {tab === 'listings' && (listings.isPending ? <PageSpinner /> : listings.data?.length ? <ul className="space-y-4">{listings.data.map((l) => <ListingRow key={l.summary.id} l={l} />)}</ul>
          : <EmptyState icon={Tag} title="You have not listed a car yet" action={<Link to="/sell/new"><Button>List your first car</Button></Link>}>It takes about five minutes.</EmptyState>)}
        {tab === 'enquiries' && (enquiries.isPending ? <PageSpinner /> : enquiries.data?.length ? <ul className="space-y-4">{enquiries.data.map((e) => <EnquiryRow key={e.id} e={e} />)}</ul>
          : <EmptyState icon={MessageSquare} title="No enquiries yet">When buyers message you or ask for a callback, it shows up here.</EmptyState>)}
        {tab === 'drives' && (drives.isPending ? <PageSpinner /> : drives.data?.length ? <ul className="space-y-4">{drives.data.map((t) => <DriveRow key={t.id} t={t} />)}</ul>
          : <EmptyState icon={CalendarClock} title="No test-drive requests yet">Requests appear here for you to accept or decline.</EmptyState>)}
      </div>
    </div>
  )
}
