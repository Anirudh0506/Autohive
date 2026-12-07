import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render } from '@testing-library/react'
import { MemoryRouter, useRoutes, type RouteObject } from 'react-router-dom'

function Routes({ routes }: { routes: RouteObject[] }) {
  return useRoutes(routes)
}

/**
 * Renders routes in a MemoryRouter with a fresh QueryClient.
 * (Not createMemoryRouter: React Router's data router builds fetch Requests, which collide with jsdom's AbortSignal.)
 */
export function renderRoutes(routes: RouteObject[], initialEntries: string[] = ['/']) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={initialEntries}>
        <Routes routes={routes} />
      </MemoryRouter>
    </QueryClientProvider>,
  )
}
