import { Link } from 'react-router-dom'

export default function BrandLogo({ to = '/app', showTagline = true }) {
  return (
    <Link className="brand" to={to} aria-label="WILlytics home">
      <span className="brand-mark">WIL</span>
      <span className="sidebar-brand-text">
        <span className="brand-name">WILlytics</span>
        {showTagline && <span className="brand-tagline">Monitor · Analyze · Improve</span>}
      </span>
    </Link>
  )
}
