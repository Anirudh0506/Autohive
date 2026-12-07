import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { useNavigate } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { Input } from '@/components/ui/Input'
import { applyServerError } from '@/hooks/useFormError'
import { toast } from '@/store/toastStore'
import { authApi } from '../api'
import { AuthLayout, AuthLink } from '../AuthLayout'
import { registerSchema, type RegisterForm } from '../schemas'
import { useAuth } from '../useAuth'

export default function RegisterPage() {
  const navigate = useNavigate()
  const { startSession } = useAuth()
  const [formError, setFormError] = useState<string | null>(null)
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<RegisterForm>({ resolver: zodResolver(registerSchema) })

  const signUp = useMutation({
    mutationFn: ({ confirmPassword: _ignored, ...body }: RegisterForm) => authApi.register(body),
    onSuccess: (res) => {
      startSession(res)
      toast.success('Account created. Check your email to verify your address.')
      navigate('/account', { replace: true })
    },
    onError: (err) => setFormError(applyServerError(err, setError)),
  })

  return (
    <AuthLayout
      title="Create your account"
      subtitle="One account to buy, sell and rent."
      footer={
        <>
          Already have an account? <AuthLink to="/login">Sign in</AuthLink>
        </>
      }
    >
      <form
        onSubmit={handleSubmit((v) => {
          setFormError(null)
          signUp.mutate(v)
        })}
        noValidate
        className="space-y-4"
      >
        {formError && <Alert kind="error">{formError}</Alert>}
        <Input label="Full name" autoComplete="name" error={errors.fullName?.message} {...register('fullName')} />
        <Input label="Email" type="email" autoComplete="email" error={errors.email?.message} {...register('email')} />
        <Input label="Mobile number" inputMode="tel" autoComplete="tel-national" placeholder="98765 43210" hint="Indian mobile number (+91)" error={errors.phone?.message} {...register('phone')} />
        <Input label="Password" type="password" autoComplete="new-password" hint="8+ characters with upper-case, lower-case and a digit" error={errors.password?.message} {...register('password')} />
        <Input label="Confirm password" type="password" autoComplete="new-password" error={errors.confirmPassword?.message} {...register('confirmPassword')} />
        <Button type="submit" loading={signUp.isPending} className="w-full">
          Create account
        </Button>
        <p className="text-center text-xs text-slate-500">
          By creating an account you agree to our <a className="underline" href="/terms">Terms</a> and <a className="underline" href="/privacy">Privacy Policy</a>.
        </p>
      </form>
    </AuthLayout>
  )
}
