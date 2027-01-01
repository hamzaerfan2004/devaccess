import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from './AuthContext'

function getLatestEligibleBirthDate() {
  const today = new Date()
  const year = today.getFullYear() - 18
  const month = today.getMonth()
  const lastDayOfMonth = new Date(year, month + 1, 0).getDate()
  const day = Math.min(today.getDate(), lastDayOfMonth)

  return `${year}-${String(month + 1).padStart(2, '0')}-${String(day).padStart(2, '0')}`
}

export default function RegisterPage() {
  const { register } = useAuth()

  const [fullName, setFullName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [dateOfBirth, setDateOfBirth] = useState('')
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [submitting, setSubmitting] = useState(false)

  async function handleSubmit(event) {
    event.preventDefault()
    setError('')
    setSuccess('')

    if (password.length < 12 || password.length > 72) {
      setError('Password must be between 12 and 72 characters.')
      return
    }

    if (dateOfBirth > getLatestEligibleBirthDate()) {
      setError('You must be at least 18 years old to register.')
      return
    }

    setSubmitting(true)

    try {
      const result = await register({
        fullName: fullName.trim(),
        email: email.trim(),
        password,
        dateOfBirth,
      })

      setSuccess(
        `Your account has been created and a verification email has been sent to ${result.email}. Please check your inbox and spam folder, then click the verification link before signing in.`
      )
    } catch (err) {
      setError(err.message || 'Registration failed. Please try again.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <main className="auth-page">
      <section className="auth-card">
        <h1>Create your DevAccess account</h1>
        <p>Get started with website accessibility analysis.</p>

        {success ? (
          <div role="status">
            <p>{success}</p>
            <p>
              <Link to="/login">Continue to sign in</Link>
            </p>
          </div>
        ) : (
          <form onSubmit={handleSubmit}>
            <label htmlFor="fullName">Full name</label>
            <input
              id="fullName"
              type="text"
              value={fullName}
              onChange={(event) => setFullName(event.target.value)}
              maxLength={100}
              autoComplete="name"
              required
            />

            <label htmlFor="email">Email address</label>
            <input
              id="email"
              type="email"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              maxLength={255}
              autoComplete="email"
              required
            />

            <label htmlFor="password">Password</label>
            <input
              id="password"
              type="password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              minLength={12}
              maxLength={72}
              autoComplete="new-password"
              required
            />
            <small>Use between 12 and 72 characters.</small>

            <label htmlFor="dateOfBirth">Date of birth</label>
            <input
              id="dateOfBirth"
              type="date"
              value={dateOfBirth}
              onChange={(event) => setDateOfBirth(event.target.value)}
              max={getLatestEligibleBirthDate()}
              required
            />
            <small>DevAccess is available only to people aged 18 or older.</small>

            {error && <p role="alert" className="auth-error">{error}</p>}

            <button type="submit" disabled={submitting}>
              {submitting ? 'Creating account...' : 'Create account'}
            </button>
          </form>
        )}

        <p>
          Already have an account? <Link to="/login">Sign in</Link>
        </p>
      </section>
    </main>
  )
}
