import { BadgeCheck, CircleHelp, UserCheck } from 'lucide-react'
import type { Provenance } from '@/types/listing'

const STYLE: Record<Provenance, { cls: string; label: string; Icon: typeof BadgeCheck }> = {
  VERIFIED: { cls: 'bg-emerald-50 text-emerald-700 ring-emerald-200', label: 'Verified', Icon: BadgeCheck },
  SELLER_PROVIDED: { cls: 'bg-amber-50 text-amber-800 ring-amber-200', label: 'Seller-provided', Icon: UserCheck },
  UNAVAILABLE: { cls: 'bg-slate-100 text-slate-600 ring-slate-200', label: 'Not available', Icon: CircleHelp },
}

/** Provenance is always shown as icon plus text, never colour alone. */
export function TrustChip({ provenance, className = '' }: { provenance: Provenance; className?: string }) {
  const { cls, label, Icon } = STYLE[provenance]
  return (
    <span className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold ring-1 ring-inset ${cls} ${className}`}>
      <Icon className="h-3.5 w-3.5" aria-hidden />
      {label}
    </span>
  )
}
