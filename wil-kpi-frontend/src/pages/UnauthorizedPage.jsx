import { Link } from 'react-router-dom'

export default function UnauthorizedPage() {
  return (
    <section className="message-page">
      <div className="message-card">
        <span className="brand-mark">WIL</span>
        <p className="eyebrow">403</p>
        <h1>Access denied</h1>
        <p>Your role does not have permission to view this page.</p>
        <Link to="/app" className="button primary">Back to dashboard</Link>
      </div>
    </section>
  )
}
