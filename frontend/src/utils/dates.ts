const pad = (n: number) => String(n).padStart(2, '0')

/** ISO instant -> value for <input type="datetime-local"> in the user's local time. */
export function toLocalInput(iso: string | undefined): string {
  if (!iso) return ''
  const d = new Date(iso)
  if (Number.isNaN(d.getTime())) return ''
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
}

/** datetime-local value -> ISO instant (UTC). Returns undefined for empty or invalid input. */
export function fromLocalInput(local: string): string | undefined {
  if (!local) return undefined
  const d = new Date(local)
  return Number.isNaN(d.getTime()) ? undefined : d.toISOString()
}

/** A sensible default rental window: tomorrow 10:00 for 24 hours, rounded to the hour. */
export function defaultWindow(): { from: string; to: string } {
  const d = new Date()
  d.setDate(d.getDate() + 1)
  d.setHours(10, 0, 0, 0)
  return { from: d.toISOString(), to: new Date(d.getTime() + 24 * 3600_000).toISOString() }
}

export function formatRange(fromIso: string, toIso: string): string {
  const o: Intl.DateTimeFormatOptions = { day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' }
  return `${new Date(fromIso).toLocaleString('en-IN', o)} to ${new Date(toIso).toLocaleString('en-IN', o)}`
}

export function describeDuration(hours: number, days: number): string {
  if (hours < 24) return `${hours} hour${hours === 1 ? '' : 's'}`
  return `${days} day${days === 1 ? '' : 's'}`
}

export function countdown(msLeft: number): string {
  const s = Math.max(0, Math.floor(msLeft / 1000))
  return `${pad(Math.floor(s / 60))}:${pad(s % 60)}`
}
