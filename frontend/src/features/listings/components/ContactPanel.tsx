import { Check, Link2, MapPin, Share2, Store, User } from 'lucide-react'
import { useState } from 'react'
import { Button } from '@/components/ui/Button'
import { toast } from '@/store/toastStore'
import type { ListingDetail } from '@/types/listing'
import { formatPrice, formatRupees, timeAgo } from '@/utils/format'

export function ShareButton({ title, className = '' }: { title: string; className?: string }) {
  const [copied, setCopied] = useState(false)
  const share = async () => {
    const url = window.location.href
    try {
      if (typeof navigator.share === 'function') {
        await navigator.share({ title, url })
        return
      }
      await navigator.clipboard.writeText(url)
      setCopied(true)
      toast.success('Link copied to clipboard')
      setTimeout(() => setCopied(false), 2000)
    } catch {
      /* user dismissed the share sheet */
    }
  }
  return (
    <Button variant="secondary" onClick={share} className={className}>
      {copied ? <Check className="h-4 w-4" aria-hidden /> : typeof navigator.share === 'function' ? <Share2 className="h-4 w-4" aria-hidden /> : <Link2 className="h-4 w-4" aria-hidden />}
      {copied ? 'Copied' : 'Share'}
    </Button>
  )
}

/** Sticky price and seller card. Enquiry, callback and test-drive actions are added in Milestone 3. */
export function ContactPanel({ detail, children }: { detail: ListingDetail; children?: React.ReactNode }) {
  const l = detail.summary
  return (
    <aside className="space-y-4 lg:sticky lg:top-24" aria-label="Price and seller">
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-card">
        <p className="text-sm text-slate-500">Asking price</p>
        <p className="mt-1 text-4xl font-extrabold tracking-tight text-navy-900">{formatPrice(l.price)}</p>
        <p className="mt-0.5 text-sm text-slate-500">{formatRupees(l.price)}</p>
        <p className="mt-3 flex items-center gap-1.5 text-sm text-slate-600"><MapPin className="h-4 w-4 text-slate-400" aria-hidden />{l.locality ? `${l.locality}, ` : ''}{l.city}</p>
        <p className="mt-1 text-xs text-slate-500">Listed {timeAgo(l.publishedAt)}. {detail.viewCount.toLocaleString('en-IN')} views.</p>
        <div className="mt-5 space-y-3">{children}</div>
      </div>
      <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-card">
        <div className="flex items-center gap-3">
          <span className="flex h-11 w-11 items-center justify-center rounded-full bg-slate-100 text-slate-600">
            {l.seller.type === 'DEALER' ? <Store className="h-5 w-5" aria-hidden /> : <User className="h-5 w-5" aria-hidden />}
          </span>
          <div className="min-w-0">
            <p className="truncate font-semibold">{l.seller.name}</p>
            <p className="text-xs text-slate-500">{l.seller.type === 'DEALER' ? 'Dealer' : 'Individual seller'}{l.seller.city ? ` · ${l.seller.city}` : ''}</p>
          </div>
        </div>
        <p className="mt-3 text-xs text-slate-500">Seller identity has not been verified by AutoHive. Contact details are shared only when you make an enquiry.</p>
      </div>
      {l.demo && <p className="rounded-xl bg-navy-900/5 p-3 text-xs text-slate-600"><strong>Demo listing.</strong> This seller, car and price are fictional placeholder data.</p>}
    </aside>
  )
}
