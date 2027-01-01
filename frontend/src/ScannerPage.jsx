import { useState } from 'react'
import './App.css'
import { apiRequest } from './api'

function ScannerPage() {
  const [url, setUrl] = useState('')
  const [currentView, setCurrentView] = useState('scanner')
  const [scanHistory, setScanHistory] = useState([])
  const [historyStatus, setHistoryStatus] = useState('idle')
  const [scanResults, setScanResults] = useState(null)
  const [scanId, setScanId] = useState(null)
  const [scannedUrl, setScannedUrl] = useState('')
  const [scannedAt, setScannedAt] = useState('')
  const [scanStatus, setScanStatus] = useState('idle')
  const [errorMessage, setErrorMessage] = useState('')
  const [severityFilter, setSeverityFilter] = useState('all')
  const [explanations, setExplanations] = useState({})
  const totalAffectedElements = scanResults
    ? scanResults.violations.reduce(
      (total, finding) => total + finding.nodes.length,
      0
      )
    : 0
  const filteredViolations = scanResults
    ? severityFilter === 'all'
      ? scanResults.violations
      : scanResults.violations.filter(
        (finding) => finding.impact === severityFilter
        )
    : []

  async function loadScanHistory() {
    setHistoryStatus('loading')

    try {
      const data = await apiRequest('/api/scans')
      setScanHistory(data)
      setHistoryStatus('loaded')
    } catch (error) {
      console.error('History request failed:', error)
      setHistoryStatus('failed')
    }
  }

  async function loadScanDetails(scanId) {
    try {
      const data = await apiRequest(`/api/scans/${scanId}`)

      setScanId(data.id)
      setScanResults(data.scanResults.results)
      setScannedUrl(data.url)
      setScannedAt(data.scannedAt)
      setSeverityFilter('all')
      setCurrentView('scanner')
    } catch (error) {
      console.error('Scan details request failed:', error)
    }
  }

  async function handleScan(urlToScan = url) {
    if (!urlToScan.trim() || scanStatus === 'scanning') {
      return
    }

    setScanStatus('scanning')
    setErrorMessage('')
    setScanResults(null)
    setScanId(null)

    try {
      const data = await apiRequest('/api/scans', {
        method: 'POST',
        body: JSON.stringify({ url: urlToScan }),
      })

      if (data.scanResults?.status !== 'completed') {
        throw new Error(data.scanResults?.error || 'Scan failed')
      }

      setScanId(data.id)
      setScanResults(data.scanResults.results)
      setScannedUrl(data.url)
      setScannedAt(data.scannedAt)
      setScanStatus('completed')
    } catch (error) {
      console.error('Scan request failed:', error)

      setErrorMessage(
        error instanceof TypeError
          ? 'Unable to connect to DevAccess. Please check that the backend is running and try again.'
          : error.message || 'Something went wrong. Please try again.'
      )

      setScanStatus('failed')
    }
  }

  async function handleExplainFinding(ruleId, nodeIndex) {
    const key = `${ruleId}-${nodeIndex}`

    setExplanations((previous) => ({
      ...previous,
      [key]: { status: 'loading', text: '' },
    }))

    try {
      const data = await apiRequest(
        `/api/scans/${scanId}/findings/explanation`,
        {
          method: 'POST',
          body: JSON.stringify({ ruleId, nodeIndex }),
        }
      )

      setExplanations((previous) => ({
        ...previous,
        [key]: { status: 'success', data },
      }))
    } catch (error) {
      setExplanations((previous) => ({
        ...previous,
        [key]: { status: 'failed', text: error.message },
      }))
    }
  }

  return (
    <div className="app">
      <header className="header">
        <a className="logo" href="/">
          <span className="logo-icon">D</span>
          <span>DevAccess</span>
        </a>

        <nav className="navigation">
          <button
            type='button'
            className={currentView === 'scanner' ? 'active' : ''}
            onClick={() => setCurrentView('scanner')}
          >
            Scanner
          </button>

          <button
            type='button'
            className={currentView === 'history' ? 'active' : ''}
            onClick={() => {
              setCurrentView('history')
              loadScanHistory()
            }}
          >
            History
          </button>
          <button
            type='button'
            className={currentView === 'about' ? 'active' : ''}
            onClick={() => setCurrentView('about')}
          >
            About
          </button>
          <button
            type='button'
            className={currentView === 'privacy' ? 'active' : ''}
            onClick={() => setCurrentView('privacy')}
          >
            Privacy
          </button>
        </nav>
      </header>

      <main className="main-content">
        {currentView === 'scanner' && (
          <>
        <section className="intro">
          <span className="eyebrow">WEB ACCESSIBILITY ANALYSIS</span>
          <h1>Make your website more accessible.</h1>
          <p>
            Scan your website for accessibility issues and get
            actionable insights to improve the experience for everyone.
          </p>
        </section>

        <section className="scanner-card" id="scanner">
          <label htmlFor="website-url">Website URL</label>

          <div className="scan-form">
            <input
              id="website-url"
              type="url"
              placeholder="https://example.com"
              value={url}
              onChange={(event) => setUrl(event.target.value)}
            />
            <button
              type="button"
              onClick={() => handleScan()}
              disabled={!url.trim() || scanStatus === 'scanning'}
            >
              {scanStatus === 'scanning' ? (
                <>
                  <span className='spinner'></span>
                  Scanning...
                </>
              ) : (
                'Scan website')}
            </button>
          </div>

          <p className="helper-text">
            Enter a publicly accessible website URL to begin.
          </p>
          {errorMessage && (
            <p className='error-message' role='alert'>
              {errorMessage}
            </p>
          )}
        </section>

        <section className="results-section">
          <div className="section-heading">
            <h2>Accessibility overview</h2>
            <div className='overview-actions'>
              <span>
                {scanResults ? `Results for ${scannedUrl}` : 'No scan performed yet'}
              </span>

              {scanResults && (
                <>
                  <button
                    type='button'
                    onClick={() => window.print()}
                  >
                    Export PDF report
                  </button>

                  <button
                    type='button'
                    onClick={() => handleScan(scannedUrl)}
                    disabled={scanStatus === 'scanning'}
                  >
                    {scanStatus === 'scanning' ? 'Scanning...' : 'Rescan'}
                  </button>
                </>
              )}
            </div>
          </div>

          <div className="results-grid">
            <article className="result-card">
              <span className="result-label">Passed</span>
              <strong>{scanResults ? scanResults.passes.length : '-'}</strong>
              <span className="result-description">Rules passed</span>
            </article>

            <article className="result-card">
              <span className="result-label">Violations</span>
              <strong>{scanResults ? scanResults.violations.length : '-'}</strong>
              <span className="result-description">Rules with issues</span>
            </article>

            <article className="result-card">
              <span className="result-label">Incomplete</span>
              <strong>{scanResults ? scanResults.incomplete.length : '-'}</strong>
              <span className="result-description">Rules needing review</span>
            </article>

            <article className="result-card">
              <span className="result-label">Affected elements</span>
              <strong>{scanResults ? totalAffectedElements : '-'}</strong>
              <span className="result-description">Elements with violations</span>
            </article>
          </div>
        </section>
        {scanResults && (
          <section className="findings-section">
            <div className="section-heading">
              <h2>Accessibility findings</h2>
              <span>
                {filteredViolations.length} of {scanResults.violations.length} violations shown
              </span>
            </div>
            <div className='severity-filters'>
              {['all', 'critical', 'serious', 'moderate', 'minor'].map((severity) => (
                <button
                  key={severity}
                  type='button'
                  className={severityFilter === severity ? 'filter-button active' : 'filter-button'}
                  onClick={() => setSeverityFilter(severity)}
                >
                  {severity === 'all' ? 'All' : severity.charAt(0).toUpperCase() + severity.slice(1)}
                </button>
              ))}
            </div>

            <div className="findings-list">
              {filteredViolations.length === 0 ? (
                <p className='empty-state'>
                  No violations found for this severity.
                </p>
              ) : (
                filteredViolations.map((finding) => (
                <article className="finding-card" key={finding.ruleId}>
                  <div className="finding-header">
                    <h3>{finding.help}</h3>
                    <span className={`severity ${finding.impact}`}>
                      {finding.impact}
                    </span>
                  </div>

                  <p>{finding.description}</p>
                  <span className='affected-count'>
                    {finding.nodes.length} affected {finding.nodes.length === 1 ? 'element' : 'elements'}
                  </span>
                  <details className='finding-details'>
                    <summary>View affected elements</summary>

                    {finding.nodes.map((node, index) => (
                      <div className='node-details' key={`${finding.ruleId}-${index}`}>
                        <p><strong>CSS selector:</strong> {node.target.join(', ')}</p>

                        <p><strong>HTML:</strong></p>
                        <pre>{node.html}</pre>

                        <p><strong>Why it failed:</strong></p>
                        <pre>{node.failureSummary}</pre>
                        <button
                          type='button'
                          className='explain-button'
                          onClick={() => handleExplainFinding(finding.ruleId, index)}
                          disabled={explanations[`${finding.ruleId}-${index}`]?.status === 'loading'}
                        >
                          {explanations[`${finding.ruleId}-${index}`]?.status === 'loading'
                            ? 'Generating explanation...'
                            : 'Explain this issue'}
                        </button>
                        {explanations[`${finding.ruleId}-${index}`]?.status === 'success' && (
                          <div className="ai-explanation">
                            <section>
                              <h4>What is the problem?</h4>
                              <p>{explanations[`${finding.ruleId}-${index}`].data.problem}</p>
                            </section>

                            <section>
                              <h4>Why does it matter?</h4>
                              <p>{explanations[`${finding.ruleId}-${index}`].data.userImpact}</p>
                            </section>

                            <section>
                              <h4>Recommended fix</h4>
                              <p>{explanations[`${finding.ruleId}-${index}`].data.recommendedFix}</p>
                            </section>

                            <section>
                              <h4>Code example</h4>
                              <pre>
                                <code>{explanations[`${finding.ruleId}-${index}`].data.codeExample}</code>
                              </pre>
                            </section>

                            <section>
                              <h4>How to verify</h4>
                              <p>{explanations[`${finding.ruleId}-${index}`].data.verification}</p>
                            </section>
                          </div>
                        )}

                        {explanations[`${finding.ruleId}-${index}`]?.status === 'failed' && (
                          <p className="error-message">
                            {explanations[`${finding.ruleId}-${index}`].text}
                          </p>
                        )}
                      </div>
                    ))}
                  </details>
                </article>
                ))
            )}
          </div>
        </section>
      )}

      {scanResults && scanResults.passes.length > 0 && (
        <section className="findings-section">
          <div className="section-heading">
            <h2>Passed checks</h2>
            <span>{scanResults.passes.length} rules passed</span>
          </div>

          <div className="findings-list">
            {scanResults.passes.map((finding) => (
              <article className="finding-card" key={finding.ruleId}>
                <div className="finding-header">
                  <h3>{finding.help}</h3>
                  <span className="severity passed">Passed</span>
                </div>

                <p>{finding.description}</p>

                <details className="finding-details">
                  <summary>Learn more about this rule</summary>

                  <p>
                    <a href={finding.helpUrl} target="_blank" rel="noopener noreferrer">
                      View axe-core rule documentation
                    </a>
                  </p>
                </details>
              </article>
            ))}
          </div>
        </section>
      )}

      {scanResults && scanResults.incomplete.length > 0 && (
        <section className="findings-section">
          <div className="section-heading">
            <h2>Needs manual review</h2>
            <span>{scanResults.incomplete.length} checks to review</span>
          </div>

          <div className="findings-list">
            {scanResults.incomplete.map((finding) => (
              <article className="finding-card" key={finding.ruleId}>
                <div className="finding-header">
                  <h3>{finding.help}</h3>
                  <span className="severity incomplete">Review</span>
                </div>

                <p>{finding.description}</p>

                <span className="affected-count">
                  {finding.nodes.length} affected {finding.nodes.length === 1 ? 'element' : 'elements'}
                </span>

                <details className="finding-details">
                  <summary>View affected elements</summary>

                  {finding.nodes.map((node, index) => (
                    <div className="node-details" key={`${finding.ruleId}-${index}`}>
                      <p><strong>CSS selector:</strong> {node.target.join(', ')}</p>

                      <p><strong>HTML:</strong></p>
                      <pre>{node.html}</pre>

                      <p><strong>Why it needs review:</strong></p>
                      <pre>{node.failureSummary}</pre>
                    </div>
                  ))}
                </details>
              </article>
            ))}
          </div>
        </section>
      )}
      {scanResults && (
          <section className="print-report">
            <header className="report-header">
              <h1>DevAccess</h1>
              <h2>Website Accessibility Audit Report</h2>
              <p>Automated accessibility assessment — single-page scan</p>
            </header>

            <section className="report-metadata">
              <p><strong>Website:</strong> {scannedUrl}</p>
              <p>
                <strong>Scan date:</strong>{' '}
                {scannedAt ? new Date(scannedAt).toLocaleString() : 'Unavailable'}
              </p>
              <p><strong>Scan ID:</strong> {scanId}</p>
            </section>

            <h2>1. Accessibility overview</h2>

            <div className="report-summary">
              <div>
                <strong>{scanResults.passes.length} </strong>
                <span>Passed checks</span>
              </div>
              <div>
                <strong>{scanResults.violations.length} </strong>
                <span>Violations</span>
              </div>
              <div>
                <strong>{scanResults.incomplete.length} </strong>
                <span>Checks needing review</span>
              </div>
              <div>
                <strong>{totalAffectedElements} </strong>
                <span>Affected elements</span>
              </div>
            </div>

            <h2>2. Accessibility violations</h2>

            {scanResults.violations.length === 0 ? (
              <p>No automated violations were detected on this page.</p>
            ) : (
              scanResults.violations.map((finding) => (
                <article className="report-finding" key={finding.ruleId}>
                  <h3>{finding.help}</h3>
                  <p><strong>Severity:</strong> {finding.impact}</p>
                  <p><strong>Rule ID:</strong> {finding.ruleId}</p>
                  <p>{finding.description}</p>
                  <p>
                    <strong>Affected elements:</strong> {finding.nodes.length}
                  </p>

                  {finding.nodes.map((node, index) => {
                    const explanation =
                      explanations[`${finding.ruleId}-${index}`]

                    return (
                      <div className="report-node" key={`${finding.ruleId}-${index}`}>
                        <h4>Affected element {index + 1}</h4>
                        <p>
                          <strong>CSS selector:</strong>{' '}
                          {node.target.join(', ')}
                        </p>
                        <p><strong>HTML:</strong></p>
                        <pre>{node.html}</pre>
                        <p><strong>Why it failed:</strong></p>
                        <pre>{node.failureSummary}</pre>

                        {explanation?.status === 'success' ? (
                          <div className="report-ai">
                            <h4>AI-assisted explanation</h4>
                            <p><strong>Problem:</strong></p>
                            <p>{explanation.data.problem}</p>
                            <p><strong>User impact:</strong></p>
                            <p>{explanation.data.userImpact}</p>
                            <p><strong>Recommended fix:</strong></p>
                            <p>{explanation.data.recommendedFix}</p>
                            <p><strong>Code example:</strong></p>
                            <pre>{explanation.data.codeExample}</pre>
                            <p><strong>How to verify:</strong></p>
                            <p>{explanation.data.verification}</p>
                            <p><em>AI-generated guidance; review before implementation.</em></p>
                          </div>
                        ) : (
                          <p>
                            <strong>AI explanation:</strong> Not generated.
                            Manual review is recommended.
                          </p>
                        )}
                      </div>
                    )
                  })}
                </article>
              ))
            )}

            <h2>3. Checks requiring manual review</h2>

            {scanResults.incomplete.length === 0 ? (
              <p>No incomplete checks were returned by the automated scan.</p>
            ) : (
              scanResults.incomplete.map((finding) => (
                <article className="report-finding" key={finding.ruleId}>
                  <h3>{finding.help}</h3>
                  <p><strong>Rule ID:</strong> {finding.ruleId}</p>
                  <p>{finding.description}</p>
                  <p>
                    <strong>Affected elements:</strong> {finding.nodes.length}
                  </p>

                  {finding.nodes.map((node, index) => (
                    <div className="report-node" key={`${finding.ruleId}-${index}`}>
                      <h4>Element {index + 1}</h4>
                      <p>
                        <strong>CSS selector:</strong>{' '}
                        {node.target.join(', ')}
                      </p>
                      <p><strong>Why it needs review:</strong></p>
                      <pre>{node.failureSummary}</pre>
                    </div>
                  ))}
                </article>
              ))
            )}

            <h2>4. Scope and limitations</h2>

            <p>
              This report represents an automated accessibility scan of one
              publicly accessible webpage. It does not represent a complete
              audit of the entire website.
            </p>
            <p>
              Automated testing can identify certain accessibility issues but
              cannot detect every barrier. Some checks require manual
              assessment using assistive technologies and human judgement.
            </p>
            <p>
              AI-generated explanations and code examples are suggestions,
              not verified fixes. They should be reviewed and tested before
              implementation.
            </p>
            <p>
              This report is not an accessibility certification and does not
              guarantee compliance with WCAG or any other accessibility
              standard.
            </p>

            <footer className="report-footer">
              <p>Prepared using DevAccess</p>
              <p>Website accessibility analysis</p>
            </footer>
          </section>
      )}
      </>
        )}

                {currentView === 'history' && (
                  <section className="results-section">
                    <div className="section-heading">
                      <h2>Scan history</h2>
                      <span>Your previously completed scans</span>
                    </div>

                    {historyStatus === 'loading' && (
                      <p>Loading scan history...</p>
                    )}

                    {historyStatus === 'failed' && (
                      <p className="error-message">
                        Unable to load scan history. Please try again.
                      </p>
                    )}

                    {historyStatus === 'loaded' && scanHistory.length === 0 && (
                      <p className="empty-state">
                        No previous scans found. Scan a website to get started.
                    </p>
                    )}

                    {historyStatus === 'loaded' && scanHistory.length > 0 && (
                      <div className="findings-list">
                        {scanHistory.map((scan) => (
                          <article
                            className="finding-card history-card"
                            key={scan.id}
                          >
                            <h3>{scan.url}</h3>
                            <p>
                              Scanned: {new Date(scan.scannedAt).toLocaleString()}
                            </p>
                            <button
                              type='button'
                              className='history-button'
                              onClick={() => loadScanDetails(scan.id)}
                              >
                                View scan results
                            </button>
                          </article>
                        ))}
                      </div>
                      )}
                    </section>
                  )}
                  {currentView === 'about' && (
                    <section className="about-page">
                      <div className="about-hero">
                        <h1>Making the web more accessible</h1>
                        <p>
                          DevAccess helps identify accessibility issues on web pages
                          and makes them easier to understand and fix.
                        </p>
                      </div>
                      <div className="about-section">
                        <h2>What is DevAccess?</h2>
                          <p>
                            DevAccess is an AI-assisted web accessibility analysis tool
                            designed to make accessibility testing easier to understand.
                            It scans a webpage for selected accessibility issues and
                            provides explanations to help developers investigate and
                            resolve them.
                          </p>
                      </div>

                      <div className="about-section">
                        <h2>How does it work?</h2>
                          <div className="about-grid">
                            <div className="about-card">
                              <h3>1. Scan a webpage</h3>
                                <p>Enter a webpage URL to run an automated accessibility scan.</p>
                            </div>
                            <div className="about-card">
                              <h3>2. Understand the findings</h3>
                              <p>Review detected issues, their severity, and the elements affected.</p>
                            </div>
                            <div className="about-card">
                              <h3>3. Get AI-assisted guidance</h3>
                              <p>Generate explanations, recommended fixes, and code examples.</p>
                            </div>
                            <div className="about-card">
                              <h3>4. Export a report</h3>
                              <p>Generate a report to help document findings and recommended next steps.</p>
                            </div>
                          </div>
                      </div>

                      <div className="about-section">
                        <h2>Who is it for?</h2>
                          <p>
                            DevAccess is being developed for web developers, software
                            development agencies, freelancers, and businesses that want
                            to better understand accessibility issues in their websites.
                          </p>
                          <p>
                            DevAccess is intended exclusively for adults aged 18 or older.
                            You must meet this age requirement to create or use an account.
                          </p>
                      </div>

                      <div className="about-section">
                        <h2>Our approach to accessibility</h2>
                          <p>
                            Accessibility is an ongoing process, not a one-time scan.
                            Automated tools can identify certain issues, but they cannot
                            detect every accessibility barrier. Manual testing and
                            appropriate assistive technology checks are also important.
                          </p>
                          <p>
                            DevAccess provides guidance to support accessibility
                            improvements. Its reports are not accessibility certifications
                            or guarantees of WCAG compliance.
                          </p>
                      </div>
                      <div className="about-section contact-section">
                        <h2>Have a website that needs attention?</h2>
                        <p>
                          Whether you're a developer, agency, or business, get in touch
                          to discuss how DevAccess can help you identify accessibility issues.
                        </p>
                        <a href="mailto:devaccess.business@gmail.com">
                          Contact DevAccess
                        </a>
                        <p className="contact-email">
                          devaccess.business@gmail.com
                        </p>
                      </div>
                    </section>
                  )}
                  {currentView === 'privacy' && (
                    <section className="privacy-page">
                      <div className="privacy-hero">
                        <h1>Privacy & Data Handling</h1>
                        <p>
                          We believe users should understand how their information
                          is collected, used, and processed when using DevAccess.
                        </p>
                        <p className="privacy-updated">
                          Last updated: 3 December 2026
                        </p>
                      </div>
                      <div className="privacy-section">
                        <h2>1. Information We Collect</h2>
                        <p>
                          When you use DevAccess, you provide a webpage URL for
                          accessibility analysis. We process information associated
                          with the scan, including accessibility findings, affected
                          HTML snippets, element selectors, and scan timestamps.
                        </p>
                        <p>
                          DevAccess is available only to people aged 18 or older. During
                          registration, your date of birth is used to check this requirement.
                          The date of birth is not saved in your account record; the account
                          stores an 18+ eligibility category. This check relies on the date
                          of birth supplied by the applicant; DevAccess does not currently
                          use an independent identity or age-verification provider.
                        </p>
                      </div>

                      <div className="privacy-section">
                        <h2>2. How We Use Your Information</h2>
                        <p>
                          We use submitted URLs and scan information to perform
                          automated accessibility analysis, display scan results,
                          maintain scan history, and generate accessibility reports.
                        </p>
                        <p>
                          If you request an AI explanation for a finding, relevant
                          accessibility information is processed to generate
                          recommendations and example fixes.
                        </p>
                      </div>

                      <div className="privacy-section">
                        <h2>3. Data Storage</h2>
                        <p>
                          DevAccess currently stores submitted webpage URLs, scan
                          timestamps, and automated scan results in a PostgreSQL
                          database. AI-generated explanations are returned to the
                          application but are not currently saved in the scan database.
                        </p>
                      </div>
                      <div className="privacy-section">
                        <h2>4. Third-Party AI Processing</h2>
                        <p>
                          DevAccess uses Google's Gemini API to generate AI-assisted
                          explanations for selected accessibility findings.
                        </p>
                        <p>
                          When you request an explanation, relevant finding information
                          is sent to Google for processing. This may include accessibility
                          rule descriptions, severity information, affected HTML snippets,
                          element selectors, and technical details about the detected issue.
                        </p>
                        <p>
                          The full webpage URL is not included in the prompt currently
                          constructed by DevAccess. However, information contained in
                          affected HTML snippets may originate from the webpage being scanned.
                        </p>
                        <p>
                          Google's processing of this information is also subject to
                          Google's applicable terms and privacy practices for its API services.
                        </p>
                      </div>

                      <div className="privacy-section">
                        <h2>5. AI Model, Free-Tier Usage and Limitations</h2>

                        <p>
                          DevAccess currently uses Google's Gemini API with the
                          gemini-3.5-flash-lite model. The API is currently accessed
                          through Google's free usage tier.
                        </p>

                        <p>
                          Google's published Gemini API pricing terms state that
                          content submitted through the free tier may be used to
                          improve Google's products and services. This means that
                          information sent by DevAccess for AI processing may be
                          subject to Google's applicable data-use practices.
                        </p>

                        <p>
                          The free tier is subject to usage limits and restricted
                          availability. Requests may fail or become temporarily
                          unavailable if applicable limits are reached or the
                          service experiences interruptions.
                        </p>

                        <p>
                          AI-generated explanations may contain inaccurate,
                          incomplete, or unsuitable recommendations. Suggested
                          code fixes are not guaranteed to resolve an accessibility
                          issue and should be reviewed and tested before use.
                        </p>

                        <p>
                          DevAccess does not guarantee uninterrupted AI availability,
                          the accuracy of AI-generated content, or compliance with
                          accessibility standards based solely on AI explanations.
                        </p>

                        <p>
                          We may change the AI model or usage tier as the service
                          develops. This notice will be updated when relevant changes
                          affect how information is processed.
                        </p>
                      </div>

                      <div className="privacy-section">
                        <h2>6. Data Retention</h2>
                        <p>
                          Scan records are currently stored in our database to support
                          scan history and report access. We have not yet implemented
                          an automatic data-retention or deletion schedule.
                        </p>
                        <p>
                          If you have questions or concerns about information associated
                          with a scan, contact us at devaccess.business@gmail.com.
                        </p>
                      </div>

                      <div className="privacy-section">
                        <h2>7. Sensitive and Confidential Information</h2>
                        <p>
                          Please avoid scanning webpages that contain confidential,
                          personal, financial, medical, or other sensitive information
                          unless you are authorised to submit and process that information.
                        </p>
                        <p>
                          Affected HTML snippets and related accessibility information
                          may be sent to Google's Gemini API when an AI explanation is requested.
                        </p>
                      </div>
                      <div className="privacy-section">
                        <h2>8. Security</h2>
                        <p>
                          We take reasonable steps to operate DevAccess responsibly.
                          However, we have not yet completed a formal security audit.
                          Users should avoid submitting confidential or sensitive
                          information through the service.
                        </p>
                      </div>

                      <div className="privacy-section">
                        <h2>9. Contact Us</h2>
                        <p>
                          If you have questions about this Privacy & Data Handling
                          notice or how your information is processed, contact us:
                        </p>
                        <a href="mailto:devaccess.business@gmail.com">
                          devaccess.business@gmail.com
                        </a>
                      </div>
                    </section>
                  )}
      </main>

      <footer className="footer">
        <div className="footer-content">
          <p>DevAccess · Website accessibility analysis</p>

          <nav className="footer-links" aria-label="Footer navigation">
            <button type="button" onClick={() => setCurrentView('about')}>
              About
            </button>

            <button type="button" onClick={() => setCurrentView('privacy')}>
              Privacy
            </button>

            <a href="mailto:devaccess.business@gmail.com">
              Contact
            </a>
          </nav>
        </div>
      </footer>
    </div>
  )
}

export default ScannerPage
