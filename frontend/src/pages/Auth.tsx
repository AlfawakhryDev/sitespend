import { useEffect, useState, type ChangeEvent, type FormEvent, type ReactNode } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { Runway } from '../components/Runway'
import { api, ApiError } from '../lib/api'
import { roleName } from '../lib/format'
import { useSession } from '../lib/session'
import type { InvitePreview, ProjectSummary } from '../lib/types'

const sample: ProjectSummary[] = [
  { id: 1, name: 'Maadi Residential Tower', client: 'Nile Developments', location: null, budget: 250000, approved: 151000, pending: 12400, remaining: 99000,
    forecast: { risk: 'OK', burnPerDay: 1010, daysLeft: 98, runOutDate: new Date(Date.now() + 98 * 864e5).toISOString().slice(0, 10) } },
  { id: 2, name: 'New Capital Retail Fit-out', client: 'Horizon Malls', location: null, budget: 80000, approved: 59000, pending: 6900, remaining: 21000,
    forecast: { risk: 'HIGH', burnPerDay: 1043, daysLeft: 20, runOutDate: new Date(Date.now() + 20 * 864e5).toISOString().slice(0, 10) } },
]

function AuthLayout({ children }: { children: ReactNode }) {
  return (
    <div className="auth">
      <section className="auth-side">
        <div className="brand"><span className="brand-mark" aria-hidden />SiteSpend</div>
        <div>
          <h1>Know when each site runs out of money, before it does.</h1>
          <p style={{ marginTop: 14, maxWidth: '46ch' }}>
            Site teams snap receipts, finance approves against budget, and every project shows its runway.
          </p>
          <div className="runways">{sample.map((p) => <Runway key={p.id} project={p} linked={false} />)}</div>
        </div>
        <p className="small">Built by Abdelrahman Alfawakhry. Spring Boot, React, AWS and Claude on Amazon Bedrock.</p>
      </section>
      <section className="auth-form">{children}</section>
    </div>
  )
}

export function Login() {
  const { signIn } = useSession()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true); setError(null)
    try { signIn(await api.login(email, password)) }
    catch (err) { setError(err instanceof Error ? err.message : 'Sign-in failed') }
    finally { setBusy(false) }
  }

  return (
    <AuthLayout>
      <form onSubmit={submit}>
        <h2>Sign in</h2>
        <label className="field">Email<input type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} required /></label>
        <label className="field">Password<input type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} required /></label>
        {error && <p role="alert" className="error">{error}</p>}
        <button type="submit" className="primary" disabled={busy}>{busy ? 'Signing in…' : 'Sign in'}</button>
        <p className="small">New here? <Link to="/signup">Create a company account</Link></p>
        <div className="demo">
          Try the demo company: <strong>finance@sitespend.dev</strong> (approves spend) or <strong>manager@sitespend.dev</strong> (logs spend), password <strong>demo1234</strong>.
        </div>
      </form>
    </AuthLayout>
  )
}

export function Signup() {
  const { signIn } = useSession()
  const [form, setForm] = useState({ companyName: '', fullName: '', email: '', password: '' })
  const [error, setError] = useState<string | null>(null)
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  const [busy, setBusy] = useState(false)
  const set = (k: keyof typeof form) => (e: ChangeEvent<HTMLInputElement>) => setForm({ ...form, [k]: e.target.value })

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true); setError(null); setFieldErrors({})
    try { signIn(await api.signup(form.companyName, form.fullName, form.email, form.password)) }
    catch (err) {
      if (err instanceof ApiError) setFieldErrors(err.fieldErrors)
      setError(err instanceof Error ? err.message : 'Sign-up failed')
    } finally { setBusy(false) }
  }

  return (
    <AuthLayout>
      <form onSubmit={submit}>
        <h2>Create your company account</h2>
        <p className="muted small">You'll be the owner and can invite finance and site teams next.</p>
        <label className="field">Company name<input value={form.companyName} onChange={set('companyName')} required maxLength={160} /></label>
        <label className="field">Your name<input autoComplete="name" value={form.fullName} onChange={set('fullName')} required maxLength={120} /></label>
        <label className="field">Work email<input type="email" autoComplete="email" value={form.email} onChange={set('email')} required /></label>
        <label className="field">Password
          <input type="password" autoComplete="new-password" minLength={10} value={form.password} onChange={set('password')} required />
          <span className={fieldErrors.password ? 'field-error' : 'muted'}>{fieldErrors.password ? `Password ${fieldErrors.password}` : 'At least 10 characters'}</span>
        </label>
        {error && !fieldErrors.password && <p role="alert" className="error">{error}</p>}
        <button type="submit" className="primary" disabled={busy}>{busy ? 'Creating…' : 'Create account'}</button>
        <p className="small">Already have an account? <Link to="/">Sign in</Link></p>
      </form>
    </AuthLayout>
  )
}

export function AcceptInvite() {
  const { signIn } = useSession()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const token = params.get('token') ?? ''
  const [preview, setPreview] = useState<InvitePreview | null>(null)
  const [fullName, setFullName] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    api.invitePreview(token).then(setPreview).catch((e: Error) => setError(e.message))
  }, [token])

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true); setError(null)
    try { signIn(await api.acceptInvite(token, fullName, password)); navigate('/') }
    catch (err) { setError(err instanceof Error ? err.message : 'Could not join') }
    finally { setBusy(false) }
  }

  return (
    <AuthLayout>
      <form onSubmit={submit}>
        {preview ? (
          <>
            <h2>Join {preview.companyName}</h2>
            <p className="muted small">{preview.invitedBy} invited {preview.email} as {roleName[preview.role].toLowerCase()}.</p>
            <label className="field">Your name<input autoComplete="name" value={fullName} onChange={(e) => setFullName(e.target.value)} required /></label>
            <label className="field">Choose a password<input type="password" autoComplete="new-password" minLength={10} value={password} onChange={(e) => setPassword(e.target.value)} required />
              <span className="muted">At least 10 characters</span></label>
            {error && <p role="alert" className="error">{error}</p>}
            <button type="submit" className="primary" disabled={busy}>{busy ? 'Joining…' : `Join ${preview.companyName}`}</button>
          </>
        ) : (
          <>
            <h2>Team invite</h2>
            <p className={error ? 'error' : 'muted'}>{error ?? 'Checking your invite…'}</p>
            {error && <p className="small">Ask the person who invited you for a new link, or <Link to="/">sign in</Link>.</p>}
          </>
        )}
      </form>
    </AuthLayout>
  )
}
