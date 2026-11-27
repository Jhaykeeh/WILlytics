import { Link } from 'react-router-dom'
import useAuth from '../auth/useAuth'
import PageHeader from '../components/PageHeader'

const LINKS = {
  ADMINISTRATOR: [
    { to: '/app/users', title: 'User Management', text: 'Create accounts and assign roles.' },
    { to: '/app/kpi-builder', title: 'KPI Management', text: 'Define KPIs, owners, targets and cycles.' },
    { to: '/app/monitoring', title: 'KPI Monitoring', text: 'Track status and overdue check-ins.' },
    { to: '/app/analytics', title: 'Performance Analytics', text: 'Review trends and performance gaps.' },
    { to: '/app/recommendations', title: 'Recommendations', text: 'Review system-generated suggestions.' },
    { to: '/app/action-plans', title: 'Action Plans', text: 'Track approved interventions.' },
  ],
  KPI_OWNER: [
    { to: '/app/my-checkins', title: 'My Check-ins', text: 'Submit updates and supporting evidence.' },
    { to: '/app/assigned-kpis', title: 'Assigned KPIs', text: 'Review your targets and deadlines.' },
    { to: '/app/monitoring', title: 'KPI Monitoring', text: 'Track status for your assigned KPIs.' },
    { to: '/app/analytics', title: 'Performance Analytics', text: 'Review trends and progress gaps.' },
    { to: '/app/recommendations', title: 'Recommendations', text: 'See suggested improvements.' },
  ],
  LEADERSHIP: [
    { to: '/app/monitoring', title: 'KPI Monitoring', text: 'Review current KPI health.' },
    { to: '/app/analytics', title: 'Performance Analytics', text: 'Review trends across the portfolio.' },
    { to: '/app/recommendations', title: 'Recommendations', text: 'See where intervention is needed.' },
    { to: '/app/action-plans', title: 'Action Plans', text: 'Follow approved improvement work.' },
    { to: '/app/reports', title: 'Reports', text: 'Open read-only reports and exports.' },
  ],
}

export default function HomePage() {
  const { user } = useAuth()
  const links = LINKS[user?.role] || []

  return (
    <section className="page">
      <PageHeader
        eyebrow="Workspace"
        title={`Welcome, ${user?.name || user?.username}`}
        description="Choose a section to continue."
      />

      {user?.mustChangePassword && (
        <div className="alert warning" role="status">
          Password change is required. <Link to="/app/change-password">Change password now</Link>.
        </div>
      )}

      <div className="cards">
        {links.map((link) => (
          <Link key={link.to} to={link.to} className="card card-link">
            <h2>{link.title}</h2>
            <p>{link.text}</p>
          </Link>
        ))}
      </div>
    </section>
  )
}
