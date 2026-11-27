import { Link } from 'react-router-dom'

export default function NotFoundPage() {
  return (
    <section className="message-page">
      <div className="message-card">
        <span className="brand-mark">WIL</span>
        <p className="eyebrow">404</p>
        <h1>Page not found</h1>
        <p>The page you requested does not exist.</p>
        <Link to="/app" className="button primary">Back to dashboard</Link>
      </div>
    </section>
  )
}
