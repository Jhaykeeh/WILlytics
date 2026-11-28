export default function AuthLayout({ subtitle, children, note }) {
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
        </div>
        <p className="muted small-text">Authorized WIL personnel only.</p>
      </div>

      <div className="login-panel">
        <div className="login-card">
          <div className="login-brand">
            <span className="brand-mark">WIL</span>
            <div>
              <h1>WILlytics</h1>
              <p>{subtitle}</p>
            </div>
          </div>

          {children}

          {note && <p className="login-note">{note}</p>}
        </div>
      </div>
    </section>
  )
}
