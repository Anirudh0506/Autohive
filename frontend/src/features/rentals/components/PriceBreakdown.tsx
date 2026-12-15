import type { Quote } from '@/types/rental'
import { describeDuration } from '@/utils/dates'
import { formatRupees } from '@/utils/format'

function Row({ label, value, strong, muted }: { label: string; value: string; strong?: boolean; muted?: boolean }) {
  return (
    <div className={`flex justify-between gap-4 py-1.5 text-sm ${strong ? 'border-t border-slate-200 pt-3 text-base font-extrabold' : ''} ${muted ? 'text-slate-500' : ''}`}>
      <dt>{label}</dt><dd className="tabular-nums">{value}</dd>
    </div>
  )
}

/** Full price, shown before anyone pays. The deposit is a separate, refundable line. */
export function PriceBreakdown({ quote: q, totalLabel = 'Total to pay now' }: { quote: Quote; totalLabel?: string }) {
  const basis = q.pricingBasis === 'HOURLY' ? 'Hourly rate' : 'Daily rate'
  return (
    <dl aria-label="Price breakdown">
      <Row label={`${basis} · ${describeDuration(q.hours, q.days)}`} value={formatRupees(q.baseAmount)} />
      {q.discountAmount > 0 && <Row label="Weekly discount" value={`−${formatRupees(q.discountAmount)}`} />}
      <Row label={`Platform fee (${q.platformFeePercent}%)`} value={formatRupees(q.platformFee)} />
      <Row label={`GST (${q.gstRatePercent}%)`} value={formatRupees(q.gstAmount)} />
      <Row label="Refundable security deposit" value={formatRupees(q.depositAmount)} />
      <Row label={totalLabel} value={formatRupees(q.totalAmount)} strong />
      <p className="mt-2 text-xs text-slate-500">Includes {q.kmAllowance.toLocaleString('en-IN')} km. Extra kilometres are charged at {formatRupees(q.excessKmRate)} per km. The deposit is returned after the rental if there are no deductions. Tax and fee rates are development assumptions.</p>
    </dl>
  )
}
