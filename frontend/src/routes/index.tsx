import { lazy, Suspense } from 'react'
import { createBrowserRouter, type RouteObject } from 'react-router-dom'
import { PageSpinner } from '@/components/ui/Spinner'
import ComingSoonPage from '@/features/home/ComingSoonPage'
import HomePage from '@/features/home/HomePage'
import NotFoundPage from '@/features/home/NotFoundPage'
import AccountLayout from '@/layouts/AccountLayout'
import PublicLayout from '@/layouts/PublicLayout'
import { GuestOnly, RequireAuth, RequireRole } from './guards'

const LoginPage = lazy(() => import('@/features/authentication/pages/LoginPage'))
const RegisterPage = lazy(() => import('@/features/authentication/pages/RegisterPage'))
const VerifyEmailPage = lazy(() => import('@/features/authentication/pages/VerifyEmailPage'))
const ForgotPasswordPage = lazy(() => import('@/features/authentication/pages/ForgotPasswordPage'))
const ResetPasswordPage = lazy(() => import('@/features/authentication/pages/ResetPasswordPage'))
const ProfilePage = lazy(() => import('@/features/profile/pages/ProfilePage'))
const BuyPage = lazy(() => import('@/features/listings/pages/BuyPage'))
const CarDetailPage = lazy(() => import('@/features/listings/pages/CarDetailPage'))
const ComparePage = lazy(() => import('@/features/listings/pages/ComparePage'))
const CreditsPage = lazy(() => import('@/features/listings/pages/CreditsPage'))
const WishlistPage = lazy(() => import('@/features/engagement/pages/WishlistPage'))
const ActivityPage = lazy(() => import('@/features/engagement/pages/ActivityPage'))
const SellLandingPage = lazy(() => import('@/features/sell/SellLandingPage'))
const SellWizardPage = lazy(() => import('@/features/sell/SellWizardPage'))
const SellerDashboardPage = lazy(() => import('@/features/sell/SellerDashboardPage'))
const AdminListingsPage = lazy(() => import('@/features/admin/AdminListingsPage'))
const AdminListingDetailPage = lazy(() => import('@/features/admin/AdminListingDetailPage'))

const soon = (title: string, milestone: string, description: string) => (
  <ComingSoonPage title={title} milestone={milestone} description={description} />
)

export const routes: RouteObject[] = [
  {
    element: (
      <Suspense fallback={<PageSpinner />}>
        <PublicLayout />
      </Suspense>
    ),
    children: [
      { index: true, element: <HomePage /> },
      { path: 'buy', element: <BuyPage /> },
      { path: 'cars/:id', element: <CarDetailPage /> },
      { path: 'compare', element: <ComparePage /> },
      { path: 'credits', element: <CreditsPage /> },
      { path: 'sell', element: <SellLandingPage /> },
      { path: 'rent', element: soon('Rent a car', 'Milestone 4', 'Self-drive rentals with real-time availability. Not built yet.') },
      { path: 'terms', element: soon('Terms of use', 'Milestone 8', 'Legal copy requires review before publication.') },
      { path: 'privacy', element: soon('Privacy policy', 'Milestone 8', 'Legal copy requires review before publication.') },
      { path: 'support', element: soon('Support', 'Milestone 5', 'Contact and complaint handling will be added with notifications.') },
      { path: 'verify-email', element: <VerifyEmailPage /> },
      { path: 'forgot-password', element: <ForgotPasswordPage /> },
      { path: 'reset-password', element: <ResetPasswordPage /> },
      {
        element: <GuestOnly />,
        children: [
          { path: 'login', element: <LoginPage /> },
          { path: 'register', element: <RegisterPage /> },
        ],
      },
      {
        element: <RequireAuth />,
        children: [
          {
            element: <AccountLayout />,
            children: [
              { path: 'account', element: <ProfilePage /> },
              { path: 'account/profile', element: <ProfilePage /> },
              { path: 'account/wishlist', element: <WishlistPage /> },
              { path: 'account/enquiries', element: <ActivityPage /> },
              { path: 'account/bookings', element: soon('My bookings', 'Milestone 4', 'Rental bookings are not built yet.') },
              { element: <RequireRole roles={['SELLER', 'DEALER']} />, children: [{ path: 'seller', element: <SellerDashboardPage /> }] },
            ],
          },
          { element: <RequireRole roles={['SELLER', 'DEALER']} />, children: [{ path: 'sell/new', element: <SellWizardPage /> }, { path: 'sell/:id/edit', element: <SellWizardPage /> }] },
          {
            element: <RequireRole roles={['ADMIN']} />,
            children: [{ path: 'admin/listings', element: <AdminListingsPage /> }, { path: 'admin/listings/:id', element: <AdminListingDetailPage /> }],
          },
        ],
      },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]

export const createRouter = () => createBrowserRouter(routes)
