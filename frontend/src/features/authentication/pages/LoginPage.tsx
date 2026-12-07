import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { Input } from '@/components/ui/Input'
import { ApiRequestError, errorMessage } from '@/services/errors'
import { authApi } from '../api'
import { AuthLayout, AuthLink } from '../AuthLayout'
import { loginSchema, otpLoginSchema, type LoginForm } from '../schemas'
import { useAuth } from '../useAuth'

type Mode = 'password' | 'otp'

export default function LoginPage() {
  const [mode, setMode] = useState<Mode>('password')
  const navigate = useNavigate()
  const location = useLocation()
  const { startSession } = useAuth()
  const from = (location.state as { from?: string } | null)?.from ?? '/account'

  const onSuccess = (res: Parameters<typeof startSession>[0]) => {
    startSession(res)
    navigate(from, { replace: true })
  }

  return (
    <AuthLayout
      title="Welcome back"
      subtitle="Sign in to buy, sell or rent cars."
      footer={
        <>
          New to AutoHive? <AuthLink to="/register">Create an account</AuthLink>
        </>
      }
    >
      <div role="tablist" aria-label="Sign-in method" className="mb-5 grid grid-cols-2 rounded-xl bg-slate-100 p-1 text-sm font-medium">
        {(['password', 'otp'] as const).map((m) => (
          <button
            key={m}
            type="button"
            role="tab"
            aria-selected={mode === m}
            onClick={() => setMode(m)}
            className={`rounded-lg py-2 transition-colors ${mode === m ? 'bg-white shadow-sm' : 'text-slate-600'}`}
          >
            {m === 'password' ? 'Password' : 'Mobile OTP'}
          </button>
        ))}
      </div>
      {mode === 'password' ? <PasswordLogin onSuccess={onSuccess} /> : <OtpLogin onSuccess={onSuccess} />}
    </AuthLayout>
  )
}

function PasswordLogin({ onSuccess }: { onSuccess: (r: Parameters<ReturnType<typeof useAuth>['startSession']>[0]) => void }) {
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<LoginForm>({ resolver: zodResolver(loginSchema) })

  const login = useMutation({ mutationFn: authApi.login, onSuccess })

  return (
    <form onSubmit={handleSubmit((v) => login.mutate(v))} noValidate className="space-y-4">
      {login.error && <Alert kind="error">{errorMessage(login.error)}</Alert>}
      <Input label="Email or mobile number" autoComplete="username" error={errors.identifier?.message} {...register('identifier')} />
      <Input label="Password" type="password" autoComplete="current-password" error={errors.password?.message} {...register('password')} />
      <div className="text-right text-sm">
        <Link to="/forgot-password" className="font-medium text-accent hover:underline">
          Forgot password?
        </Link>
      </div>
      <Button type="submit" loading={login.isPending} className="w-full">
        Sign in
      </Button>
    </form>
  )
}

function OtpLogin({ onSuccess }: { onSuccess: (r: Parameters<ReturnType<typeof useAuth>['startSession']>[0]) => void }) {
  const [sent, setSent] = useState(false)
  const {
    register,
    handleSubmit,
    getValues,
    trigger,
    setError,
    formState: { errors },
  } = useForm<{ phone: string; otp: string }>({ resolver: zodResolver(otpLoginSchema.partial({ otp: true })) })

  const request = useMutation({ mutationFn: (phone: string) => authApi.requestLoginOtp(phone), onSuccess: () => setSent(true) })
  const verify = useMutation({ mutationFn: (v: { phone: string; otp: string }) => authApi.verifyLoginOtp(v.phone, v.otp), onSuccess })

  const sendCode = async () => {
    if (await trigger('phone')) request.mutate(getValues('phone'))
  }

  const error = request.error ?? verify.error
  const rateLimited = error instanceof ApiRequestError && error.code === 'RATE_LIMITED'

  return (
    <form
      onSubmit={handleSubmit((v) => {
        if (!sent) return sendCode()
        if (!/^\d{6}$/.test(v.otp ?? '')) return setError('otp', { message: 'Enter the 6-digit code' })
        verify.mutate({ phone: v.phone, otp: v.otp })
      })}
      noValidate
      className="space-y-4"
    >
      {error && <Alert kind="error">{rateLimited ? 'Too many codes requested. Please try again later.' : errorMessage(error)}</Alert>}
      {sent && !error && (
        <Alert kind="info">
          If this number is registered and verified, a code has been sent. OTP sign-in is only available after you verify your mobile number
          in your profile.
        </Alert>
      )}
      <Input label="Mobile number" inputMode="tel" autoComplete="tel-national" placeholder="98765 43210" error={errors.phone?.message} {...register('phone')} />
      {sent && <Input label="6-digit code" inputMode="numeric" autoComplete="one-time-code" maxLength={6} error={errors.otp?.message} {...register('otp')} />}
      <Button type="submit" loading={request.isPending || verify.isPending} className="w-full">
        {sent ? 'Verify and sign in' : 'Send code'}
      </Button>
      {sent && (
        <Button type="button" variant="ghost" className="w-full" onClick={sendCode} disabled={request.isPending}>
          Resend code
        </Button>
      )}
    </form>
  )
}
