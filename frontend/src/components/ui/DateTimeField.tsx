import { useId } from 'react'
import { fromLocalInput, toLocalInput } from '@/utils/dates'

/** Date and time field. Holds an ISO instant; shows and edits it in the user's local time. */
export function DateTimeField({ label, value, onChange, min, error, className = '', srOnly }: {
  label: string; value: string | undefined; onChange: (iso: string | undefined) => void; min?: string; error?: string; className?: string; srOnly?: boolean
}) {
  const id = useId()
  return (
    <div className={className}>
      <label htmlFor={id} className={srOnly ? 'sr-only' : 'mb-1.5 block text-sm font-medium text-navy-800'}>{label}</label>
      <input id={id} type="datetime-local" step={900} min={min ? toLocalInput(min) : undefined} value={toLocalInput(value)} onChange={(e) => onChange(fromLocalInput(e.target.value))}
        aria-invalid={error ? true : undefined}
        className={`block w-full rounded-xl border bg-white px-3.5 py-2.5 text-sm shadow-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30 ${error ? 'border-red-500' : 'border-slate-300'}`} />
      {error && <p role="alert" className="mt-1.5 text-sm text-red-600">{error}</p>}
    </div>
  )
}
