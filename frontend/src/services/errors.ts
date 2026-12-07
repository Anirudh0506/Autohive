import type { FieldIssue } from '@/types/api'

/** Normalised API failure. `code` is the stable machine-readable code from the backend. */
export class ApiRequestError extends Error {
  constructor(
    public readonly code: string,
    message: string,
    public readonly status: number,
    public readonly details: FieldIssue[] = [],
    public readonly traceId?: string,
  ) {
    super(message)
    this.name = 'ApiRequestError'
  }

  fieldMessage(field: string): string | undefined {
    return this.details.find((d) => d.field === field)?.message
  }
}

export function errorMessage(err: unknown, fallback = 'Something went wrong. Please try again.'): string {
  if (err instanceof ApiRequestError) return err.message
  return fallback
}
