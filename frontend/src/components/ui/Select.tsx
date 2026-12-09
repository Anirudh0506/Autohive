import { ChevronDown } from 'lucide-react'
import { forwardRef, useId, type SelectHTMLAttributes } from 'react'

interface Props extends SelectHTMLAttributes<HTMLSelectElement> {
  label?: string
  error?: string
  srOnlyLabel?: boolean
}

export const Select = forwardRef<HTMLSelectElement, Props>(function Select({ label, error, srOnlyLabel, className = '', children, id, ...rest }, ref) {
  const auto = useId()
  const sid = id ?? auto
  return (
    <div className={className}>
      {label && (
        <label htmlFor={sid} className={srOnlyLabel ? 'sr-only' : 'mb-1.5 block text-sm font-medium text-navy-800'}>
          {label}
        </label>
      )}
      <div className="relative">
        <select
          ref={ref}
          id={sid}
          aria-invalid={error ? true : undefined}
          className={`block w-full appearance-none rounded-xl border bg-white py-2.5 pl-3.5 pr-9 text-sm shadow-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30 ${error ? 'border-red-500' : 'border-slate-300'}`}
          {...rest}
        >
          {children}
        </select>
        <ChevronDown className="pointer-events-none absolute right-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-500" aria-hidden />
      </div>
      {error && <p role="alert" className="mt-1.5 text-sm text-red-600">{error}</p>}
    </div>
  )
})
