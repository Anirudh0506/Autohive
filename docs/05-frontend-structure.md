# AutoHive: Frontend Structure and Design System

## Routes (React Router, lazy-loaded per feature)

| # | Page | Path | Access |
|---|---|---|---|
| 1 | Landing | `/` | public |
| 2 | Buy cars | `/buy` (filters in query string) | public |
| 3 | Rent cars | `/rent?pickup=&from=&to=` | public |
| 4 | Sell your car (marketing + wizard) | `/sell`, `/sell/new/:draftId?` | wizard needs login |
| 5 | Car details | `/cars/:id` | public |
| 6 | Rental details | `/rent/:id` | public |
| 7 | Compare | `/compare?ids=` | public |
| 8 | Rental checkout | `/checkout/:bookingId` | auth, owner |
| 9-10 | Login / Register | `/login`, `/register`, `/verify-email`, `/forgot-password`, `/reset-password` | guest |
| 11 | Profile | `/account/profile` | auth |
| 12 | Customer dashboard | `/account` | auth |
| 13 | Seller dashboard | `/seller` | SELLER/DEALER |
| 14 | Partner dashboard | `/partner` | RENTAL_PARTNER |
| 15 | Bookings | `/account/bookings`, `/account/bookings/:id` | auth |
| 16 | Wishlist | `/account/wishlist` | auth |
| 17 | Notifications | `/account/notifications` | auth |
| 18 | Admin | `/admin/*` (own layout) | ADMIN |
| 19 | Support | `/support` | public |
| 20 | Legal | `/terms`, `/privacy`, `/policies/cancellation` | public |
Plus AI assistant (drawer reachable from header and Buy page) and 404/403 pages.

## Folder structure
```
src/
  app/            providers (Query, Router, Auth), app shell, error boundary
  routes/         route table, guards (RequireAuth, RequireRole)
  layouts/        PublicLayout, AccountLayout, DashboardLayout, AdminLayout
  components/     ui/ (Button, Input, Select, Modal, Toast, Skeleton, Badge, EmptyState, Tabs)
                  domain/ (VehicleCard, RentalCard, ImageGallery, PriceTag, FilterPanel,
                           DateTimeRange, BookingSummary, TrustBadge, CompareTray, SearchBar)
  features/
    authentication/ buy-cars/ sell-cars/ rentals/ bookings/ vehicles/
    payments/ profile/ notifications/ admin/ assistant/ engagement/
      (each: api/, hooks/, components/, pages/, schemas/ (zod), types.ts)
  hooks/          useDebounce, useUrlFilters, useMediaQuery, useWebSocket
  services/       apiClient.ts (axios, token refresh interceptor, error mapping), uploadService.ts
  store/          authStore (access token in memory), compareStore, toastStore (Zustand)
  types/          API envelope and shared types (generated from OpenAPI where possible)
  utils/          money (₹ lakh/crore formatting), dates (IST), format
```

## Design system
- Palette: navy `#0B1B33` (primary), ink `#111827`, surface `#F5F7FA`, white, accent electric blue `#2563EB`, warm orange `#F97316` for rent CTAs and price-drop tags. Success/warning/danger standard semantic colours.
- Type: Inter (UI) with a display weight for headings. Spacing on 4 px grid, `rounded-2xl` cards, soft shadow, 1 px border.
- Provenance chips: green "Verified", amber "Seller-provided", grey "Not available" (consistent everywhere, always with icon plus text, not colour alone).
- "Demo data" ribbon on seeded content; "Simulated payment" banner in dev adapter mode.
- Motion: Framer Motion for page fade, gallery, drawer, compare tray; respects `prefers-reduced-motion`.
- Every data view has skeleton, empty state and error-with-retry.

## Data and state rules
- All server data via TanStack Query; query keys per feature; mutations invalidate relevant keys.
- Zustand only for auth token, compare selection (persisted), toasts.
- URL is the source of truth for search filters (`useUrlFilters` with zod parse and debounced text input).
- Forms: React Hook Form + Zod, server field errors mapped back onto fields.
- Token refresh: 401 interceptor performs single in-flight refresh, retries once.
- No mock data in components. Demo content comes from the backend seed.

## Testing (Vitest + Testing Library + MSW)
Form validation (login, register, sell wizard steps, driver details), filter-URL sync, VehicleCard/TrustBadge rendering, route guards, rental booking journey with MSW handlers (hold → pay → confirmed), error states.
