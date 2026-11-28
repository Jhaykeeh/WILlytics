import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import useAuth from '../auth/useAuth'

const ERROR_MESSAGES = {
  INVALID_CREDENTIALS: 'Invalid username or password.',
  ACCOUNT_INACTIVE: 'This account is inactive. Contact an administrator.',
  ACCOUNT_LOCKED: 'This account is temporarily locked. Try again later.',
  CSRF_REQUIRED: 'Your session could not be verified. Please try again.',
}

export default function LoginPage() {
  const { user, login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const redirectTo = location.state?.from?.pathname || '/app'

  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [fieldErrors, setFieldErrors] = useState({})
  const [submitting, setSubmitting] = useState(false)

  if (user) {
    return <Navigate to={redirectTo} replace />
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setError('')
    setFieldErrors({})
    setSubmitting(true)

    try {
      await login({ username, password })
      navigate(redirectTo, { replace: true })
    } catch (requestError) {
      setError(ERROR_MESSAGES[requestError.code] || requestError.message)
      setFieldErrors(requestError.fieldErrors || {})
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <section className="login-page">
      <div className="login-hero">
        <div className="brand">
          <span className="brand-mark">WIL</span>
          <span className="sidebar-brand-text">
            <span className="brand-name">WILlytics</span>
            <span className="brand-tagline">Monitor · Analyze · Improve</span>
          </span>
        </div>
        <div>
          <p className="eyebrow login-tagline">KPI management platform</p>
          <h1>Clarity for every target.</h1>
          <p>
            Bring targets, check-ins, monitoring and action plans into one focused workspace for better operational
            decisions.
          </p>
          <div className="login-motto">
            <span>Monitor</span>
            <span>Analyze</span>
            <span>Improve</span>
          </div>
        </div>
        <p className="muted small-text">Authorized WIL personnel only.</p>
      </div>

      <div className="login-panel">
        <div className="login-card">
          <div className="login-brand">
            <span className="brand-mark">WIL</span>
            <div>
              <h1>WILlytics</h1>
              <p>Sign in to continue</p>
            </div>
          </div>

          {error && <div className="alert error" role="alert">{error}</div>}

          <form onSubmit={handleSubmit} noValidate>
            <div className="field">
              <label htmlFor="username">Username</label>
              <input
                id="username"
                name="username"
                autoComplete="username"
                value={username}
                onChange={(event) => setUsername(event.target.value)}
                aria-invalid={Boolean(fieldErrors.username)}
              />
              {fieldErrors.username && <span className="field-error">{fieldErrors.username}</span>}
            </div>

            <div className="field">
              <label htmlFor="password">Password</label>
              <input
                id="password"
                name="password"
                type="password"
                autoComplete="current-password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                aria-invalid={Boolean(fieldErrors.password)}
              />
              {fieldErrors.password && <span className="field-error">{fieldErrors.password}</span>}
            </div>

            <button type="submit" className="button primary full" disabled={submitting}>
              {submitting ? 'Signing in...' : 'Log in'}
            </button>
          </form>

          <p className="login-note">
            <Link to="/forgot-password">Forgot your password?</Link>
          </p>

          <p className="login-note">Access is restricted to authorized WIL personnel.</p>
        </div>
      </div>
    </section>
  )
}
