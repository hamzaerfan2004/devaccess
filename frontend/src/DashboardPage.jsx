import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from './AuthContext'
import { apiRequest } from './api'

export default function DashboardPage() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()

  const [scans, setScans] = useState([])
  const [status, setStatus] = useState('loading')
  const [error, setError] = useState('')

  useEffect(() => {
    async function loadScans() {
      try {
        const data = await apiRequest('/api/scans')
        setScans(data)
        setStatus('loaded')
      } catch (err) {
        setError(err.message || 'Unable to load your scan history.')
        setStatus('failed')
      }
    }

    loadScans()
  }, [])

  async function handleLogout() {
    try {
      await logout()
      navigate('/login', { replace: true })
    } catch (err) {
      setError('Unable to sign out. Please try again.')
    }
  }

  return (
    <main className="dashboard-page">
      <header className="dashboard-header">
        <Link to="/dashboard" className="logo">
          <span className="logo-icon">D</span>
          <span>DevAccess</span>
        </Link>

        <button type="button" onClick={handleLogout}>
          Sign out
        </button>
      </header>

      <section className="dashboard-content">
        <div className="dashboard-welcome">
          <div>
            <span className="eyebrow">YOUR WORKSPACE</span>
            <h1>Welcome, {user?.fullName || 'there'}.</h1>
            <p>Manage your website accessibility scans.</p>
          </div>

          <Link to="/scan" className="primary-button">
            Scan a website
          </Link>
        </div>

        <section className="dashboard-stats">
          <article className="dashboard-stat-card">
            <span>Total scans</span>
            <strong>
              {status === 'loaded' ? scans.length : '—'}
            </strong>
          </article>
        </section>

        <section className="dashboard-history">
          <div className="section-heading">
            <h2>Recent scans</h2>
            <span>Your previous accessibility assessments</span>
          </div>

          {status === 'loading' && (
            <p>Loading your scans...</p>
          )}

          {status === 'failed' && (
            <p className="error-message" role="alert">
              {error}
            </p>
          )}

          {status === 'loaded' && scans.length === 0 && (
            <div className="empty-state">
              <h3>No scans yet</h3>
              <p>
                Your completed website scans will appear here.
              </p>
              <Link to="/scan" className="primary-button">
                Run your first scan
              </Link>
            </div>
          )}

          {status === 'loaded' && scans.length > 0 && (
            <div className="findings-list">
              {scans.map((scan) => (
                <article
                  className="finding-card history-card"
                  key={scan.id}
                >
                  <h3>{scan.url}</h3>

                  <p>
                    Scanned: {new Date(scan.scannedAt).toLocaleString()}
                  </p>

                  <Link to="/scan" className="history-button">
                    Open scanner
                  </Link>
                </article>
              ))}
            </div>
          )}
        </section>
      </section>
    </main>
  )
}