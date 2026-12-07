import type { FieldValues, Path, UseFormSetError } from 'react-hook-form'
import { ApiRequestError, errorMessage } from '@/services/errors'

/** Maps server-side field errors onto the form; returns a message for anything that is not a field error. */
export function applyServerError<T extends FieldValues>(err: unknown, setError: UseFormSetError<T>): string | null {
  if (err instanceof ApiRequestError && err.details.length > 0) {
    let mapped = 0
    for (const d of err.details) {
      setError(d.field as Path<T>, { type: 'server', message: d.message })
      mapped++
    }
    if (mapped > 0) return null
  }
  return errorMessage(err)
}
