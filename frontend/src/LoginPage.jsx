import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from './AuthContext'
import { apiRequest } from './api'

export default function LoginPage() {
  const { login } = useAuth()
  const navigate = useNavigate()

  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [resendMessage, setResendMessage] = useState('')
  const [resendError, setResendError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [resending, setResending] = useState(false)

  async function handleSubmit(event) {
    event.preventDefault()
    setError('')
    setResendMessage('')
    setResendError('')
    setSubmitting(true)

    try {
      const user = await login(email, password)
      if (!user.emailVerified) {
        setError('Please verify your email address before continuing.')
        return
      }
      navigate('/dashboard', { replace: true })
    } catch (err) {
      setError(err.message || 'Unable to sign in. Check your details and ensure you meet DevAccess’s 18+ eligibility requirement. If your account is not verified, request a new verification email below.')
    } finally {
      setSubmitting(false)
    }
  }

  async function handleResendVerification() {
    setResendMessage('')
    setResendError('')
    if (!email.trim()) {
      setResendError('Enter your email address above first.')
      return
    }

    setResending(true)
    try {
      const result = await apiRequest('/api/auth/resend-verification', {
        method: 'POST',
        body: JSON.stringify({ email: email.trim() }),
      })
      setResendMessage(result.message)
    } catch (err) {
      setResendError(err.message || 'Unable to process the request. Please try again.')
    } finally {
      setResending(false)
    }
  }

  return (
    <main className="auth-page">
      <section className="auth-card">
        <h1>Welcome back</h1>
        <p>Sign in to your DevAccess account. DevAccess is available only to people aged 18 or older.</p>

        <form onSubmit={handleSubmit}>
          <label htmlFor="email">Email address</label>
          <input
            id="email"
            type="email"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            autoComplete="email"
            maxLength={255}
            required
          />

          <label htmlFor="password">Password</label>
          <input
            id="password"
            type="password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            autoComplete="current-password"
            maxLength={72}
            required
          />

          {error && <p role="alert" className="auth-error">{error}</p>}

          <button type="submit" disabled={submitting}>
            {submitting ? 'Signing in...' : 'Sign in'}
          </button>
        </form>

        <div>
          <button type="button" onClick={handleResendVerification} disabled={resending}>
            {resending ? 'Requesting...' : 'Resend verification email'}
          </button>
          {resendMessage && <p role="status">{resendMessage}</p>}
          {resendError && <p role="alert" className="auth-error">{resendError}</p>}
        </div>

        <p>
          Don't have an account? <Link to="/register">Create one</Link>
        </p>
      </section>
    </main>
  )
}
