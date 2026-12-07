import { useMutation } from '@tanstack/react-query'
import { useEffect, useRef } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { PageSpinner } from '@/components/ui/Spinner'
import { errorMessage } from '@/services/errors'
import { useAuthStore } from '@/store/authStore'
import { authApi } from '../api'
import { AuthLayout } from '../AuthLayout'

export default function VerifyEmailPage() {
  const [params] = useSearchParams()
  const token = params.get('token')
  const started = useRef(false)
  const verify = useMutation({
    mutationFn: authApi.verifyEmail,
    onSuccess: () => {
      const user = useAuthStore.getState().user
      if (user) useAuthStore.getState().setUser({ ...user, emailVerified: true })
    },
  })

  // The token is single-use, so guard against React StrictMode running the effect twice.
  useEffect(() => {
    if (token && !started.current) {
      started.current = true
      verify.mutate(token)
    }
  }, [token, verify])

  return (
    <AuthLayout title="Email verification">
      {!token ? (
        <Alert kind="error">This verification link is incomplete. Request a new one from your profile.</Alert>
      ) : verify.isPending || verify.isIdle ? (
        <PageSpinner label="Verifying your email" />
      ) : verify.isError ? (
        <div className="space-y-4">
          <Alert kind="error">{errorMessage(verify.error)}</Alert>
          <Link to="/account"><Button variant="secondary" className="w-full">Go to my account</Button></Link>
        </div>
      ) : (
        <div className="space-y-4">
          <Alert kind="success">Your email address is verified.</Alert>
          <Link to="/account"><Button className="w-full">Continue</Button></Link>
        </div>
      )}
    </AuthLayout>
  )
}
