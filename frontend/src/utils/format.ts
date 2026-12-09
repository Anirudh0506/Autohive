/** "+919876543210" -> "+91 98765 43210" */
export function formatPhone(e164: string): string {
  const m = /^\+91(\d{5})(\d{5})$/.exec(e164)
  return m ? `+91 ${m[1]} ${m[2]}` : e164
}

/** Indian price formatting: ₹5.35 lakh, ₹1.25 crore, ₹85,000. */
export function formatPrice(value: number): string {
  if (value >= 10_000_000) return `₹${trim(value / 10_000_000)} crore`
  if (value >= 100_000) return `₹${trim(value / 100_000)} lakh`
  return `₹${value.toLocaleString('en-IN')}`
}

/** Full rupee amount with Indian digit grouping: ₹12,90,000 */
export function formatRupees(value: number, fractionDigits = 0): string {
  return `₹${value.toLocaleString('en-IN', { minimumFractionDigits: fractionDigits, maximumFractionDigits: fractionDigits })}`
}

function trim(n: number): string {
  return n.toFixed(2).replace(/\.?0+$/, '')
}

export function formatKm(km: number): string {
  return `${km.toLocaleString('en-IN')} km`
}

export const FUEL_LABEL: Record<string, string> = { PETROL: 'Petrol', DIESEL: 'Diesel', CNG: 'CNG', ELECTRIC: 'Electric', HYBRID: 'Hybrid' }
export const TRANSMISSION_LABEL: Record<string, string> = { MANUAL: 'Manual', AUTOMATIC: 'Automatic' }
export const BODY_LABEL: Record<string, string> = {
  HATCHBACK: 'Hatchback', SEDAN: 'Sedan', SUV: 'SUV', MUV: 'MUV / MPV', COUPE: 'Coupe', CONVERTIBLE: 'Convertible', PICKUP: 'Pickup',
}

export function ownersLabel(n: number): string {
  return n === 1 ? '1st owner' : n === 2 ? '2nd owner' : n === 3 ? '3rd owner' : `${n}th owner`
}

export function formatDate(iso: string, withTime = false): string {
  const d = new Date(iso)
  return d.toLocaleString('en-IN', {
    day: 'numeric', month: 'short', year: 'numeric', ...(withTime ? { hour: 'numeric', minute: '2-digit' } : {}),
  })
}

export function timeAgo(iso: string | null): string {
  if (!iso) return ''
  const days = Math.floor((Date.now() - new Date(iso).getTime()) / 86_400_000)
  if (days <= 0) return 'Today'
  if (days === 1) return 'Yesterday'
  if (days < 30) return `${days} days ago`
  return formatDate(iso)
}
