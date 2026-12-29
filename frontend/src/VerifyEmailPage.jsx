import { useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { apiRequest } from './api'

export default function VerifyEmailPage() {
  const [searchParams] = useSearchParams()
  const token = searchParams.get('token')

  const [status, setStatus] = useState(token ? 'idle' : 'error')
  const [message, setMessage] = useState(
    token ? '' : 'The verification link is missing its token. Please use the complete link from your email.'
  )

  async function handleVerify() {
    if (!token) {
      setStatus('error')
      setMessage('The verification link is missing its token.')
      return
    }

    setStatus('loading')
    setMessage('')

    try {
      const result = await apiRequest(
        `/api/auth/verify-email?token=${encodeURIComponent(token)}`,
        { method: 'POST' }
      )

      setStatus('success')
      setMessage(result.message || 'Your email has been verified.')
    } catch (error) {
      setStatus('error')
      setMessage(
        error.message === 'Invalid or expired verification link.'
          ? 'This verification link has already been used or has expired. If you have already verified your email, you can log in.'
          : error.message || 'Email verification failed. The link may have expired.'
      )
    }
  }

  return (
    <main className="auth-page">
      <section className="auth-card">
        <h1>Verify your email</h1>

        {status === 'idle' && (
          <>
            <p>Confirm your email address to activate your DevAccess account.</p>
            <button
              type="button"
              className="primary-button verify-button"
              onClick={handleVerify}
            >
              Verify email address
            </button>
          </>
        )}

        {status === 'loading' && <p>Verifying your email...</p>}

        {status === 'success' && (
          <div role="status">
            <p>{message}</p>
            <Link to="/login">Continue to sign in</Link>
          </div>
        )}

        {status === 'error' && (
          <div role="alert">
            <p>{message}</p>
            <Link to="/register">Return to registration</Link>
          </div>
        )}
      </section>
    </main>
  )
}
