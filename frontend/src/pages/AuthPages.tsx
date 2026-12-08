import { useState, type FormEvent } from 'react'
import { ArrowRight, Building2, Eye, EyeOff } from 'lucide-react'
import { Navigate, useNavigate } from 'react-router-dom'
import { ApiError, changePassword, signIn } from '../api/client'
import { useAuth } from '../auth/AuthProvider'
import { Field, Loading, Notice, PageHeading } from '../components/ui'

function Password({ id, value, change, autoComplete, minLength }: {
  id: string; value: string; change: (value: string) => void; autoComplete: string; minLength?: number
}) {
  const [visible, setVisible] = useState(false)
  return <div className="password-control">
    <input type={visible ? 'text' : 'password'} id={id} value={value} onChange={(event) => change(event.target.value)}
      autoComplete={autoComplete} required minLength={minLength} />
    <button type="button" aria-label={visible ? 'Hide password' : 'Show password'} onClick={() => setVisible(!visible)}>
      {visible ? <EyeOff size={18} /> : <Eye size={18} />}
    </button>
  </div>
}

export function LoginPage() {
  const { user, loading, restoreError } = useAuth()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [pending, setPending] = useState(false)
  if (loading) return <Loading label="Restoring session" />
  if (user) return <Navigate to={user.mustChangePassword ? '/change-password' : user.role === 'EMPLOYEE' ? '/profile' : '/dashboard'} replace />

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (pending) return
    setPending(true)
    setError(null)
    try {
      await signIn(email.trim(), password)
    } catch (failure) {
      setError(failure instanceof ApiError && failure.status === 401 ? new Error('The email or password is incorrect.') : failure)
    } finally {
      setPending(false)
    }
  }

  return <main className="login-shell">
    <section className="login-brand"><div className="login-brand-content">
      <span className="brand-icon"><Building2 size={28} /></span>
      <div className="login-product">PeopleDesk</div>
      <p>Employee Management System</p>
    </div><div className="login-pattern" aria-hidden="true" /></section>
    <div className="login-side"><section className="login-form">
      <h1>Sign in</h1><p>Use your work account to access PeopleDesk.</p>
      <Notice error={error ?? (restoreError ? new Error(restoreError) : null)} />
      <form onSubmit={(event) => void submit(event)}>
        <Field id="email" label="Login email"><input id="email" type="email" value={email} onChange={(event) => setEmail(event.target.value)}
          maxLength={254} required autoComplete="username" placeholder="you@example.test" /></Field>
        <Field id="password" label="Password"><Password id="password" value={password} change={setPassword} autoComplete="current-password" /></Field>
        <button className="button primary login-submit" disabled={pending}>{pending ? 'Signing in…' : 'Sign in'}<ArrowRight size={18} /></button>
      </form>
    </section></div>
  </main>
}

export function ChangePasswordPage() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [confirmation, setConfirmation] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [pending, setPending] = useState(false)
  async function submit(event: FormEvent) {
    event.preventDefault()
    if (pending) return
    if (confirmation !== next) { setError(new Error('The new passwords do not match.')); return }
    setError(null)
    setPending(true)
    try {
      await changePassword(current, next)
      navigate('/login', { replace: true })
    } catch (failure) {
      setError(failure instanceof ApiError && failure.status === 401 ? new Error('Your session expired. Sign in again.') : failure)
    } finally {
      setPending(false)
    }
  }
  return <>
    <PageHeading title="Change password" description={user?.mustChangePassword ? 'Replace your temporary password before using the workspace.' : 'Changing your password signs you out of all sessions.'} />
    <form className="panel form-panel compact-form" onSubmit={(event) => void submit(event)}>
      <Notice error={error} />
      <Field id="currentPassword" label="Current password"><Password id="currentPassword" value={current} change={setCurrent} autoComplete="current-password" /></Field>
      <Field id="newPassword" label="New password"><Password id="newPassword" value={next} change={setNext} autoComplete="new-password" minLength={12} /></Field>
      <Field id="confirmPassword" label="Confirm new password"><Password id="confirmPassword" value={confirmation} change={setConfirmation} autoComplete="new-password" minLength={12} /></Field>
      <p className="muted">Use 12 or more characters, up to 72 UTF-8 bytes.</p>
      <button className="button primary" disabled={pending}>{pending ? 'Saving…' : 'Change password'}</button>
    </form>
  </>
}
