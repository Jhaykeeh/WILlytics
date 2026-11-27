import {
  Activity,
  BarChart3,
  Bell,
  ChevronLeft,
  ChevronRight,
  ClipboardList,
  FileBarChart,
  LayoutDashboard,
  Lightbulb,
  ListChecks,
  LogOut,
  Menu,
  Settings,
  Users,
  X,
} from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { getNotifications } from '../api/system'
import useAuth from '../auth/useAuth'
import BrandLogo from './BrandLogo'

const ROLE_LABELS = {
  ADMINISTRATOR: 'Administrator',
  KPI_OWNER: 'KPI Owner',
  LEADERSHIP: 'Leadership',
}

const NAV_SECTIONS = {
  ADMINISTRATOR: [
    {
      title: 'Overview',
      items: [
        { to: '/app', label: 'Dashboard', icon: LayoutDashboard, end: true },
        { to: '/app/kpi-builder', label: 'KPI Management', icon: ListChecks },
        { to: '/app/monitoring', label: 'KPI Monitoring', icon: Activity },
        { to: '/app/analytics', label: 'Performance Analytics', icon: BarChart3 },
      ],
    },
    {
      title: 'Operations',
      items: [
        { to: '/app/review', label: 'Check-in Review', icon: ClipboardList },
        { to: '/app/templates', label: 'KPI Templates', icon: FileBarChart },
        { to: '/app/recommendations', label: 'Recommendations', icon: Lightbulb },
        { to: '/app/action-plans', label: 'Action Plans', icon: ClipboardList },
      ],
    },
    {
      title: 'Governance',
      items: [
        { to: '/app/reports', label: 'Reports', icon: FileBarChart },
        { to: '/app/users', label: 'User Management', icon: Users },
        { to: '/app/alerts', label: 'Alerts', icon: Bell, badge: 'alerts' },
        { to: '/app/settings', label: 'Settings', icon: Settings },
      ],
    },
  ],
  KPI_OWNER: [
    {
      title: 'Overview',
      items: [
        { to: '/app', label: 'Dashboard', icon: LayoutDashboard, end: true },
        { to: '/app/monitoring', label: 'KPI Monitoring', icon: Activity },
        { to: '/app/analytics', label: 'Performance Analytics', icon: BarChart3 },
      ],
    },
    {
      title: 'My work',
      items: [
        { to: '/app/my-checkins', label: 'My Check-ins', icon: ClipboardList },
        { to: '/app/assigned-kpis', label: 'Assigned KPIs', icon: ListChecks },
        { to: '/app/recommendations', label: 'Recommendations', icon: Lightbulb },
        { to: '/app/action-plans', label: 'Action Plans', icon: ClipboardList },
      ],
    },
    {
      title: 'Insights',
      items: [
        { to: '/app/reports', label: 'Reports', icon: FileBarChart },
        { to: '/app/alerts', label: 'Alerts', icon: Bell, badge: 'alerts' },
        { to: '/app/settings', label: 'Settings', icon: Settings },
      ],
    },
  ],
  LEADERSHIP: [
    {
      title: 'Overview',
      items: [
        { to: '/app', label: 'Dashboard', icon: LayoutDashboard, end: true },
        { to: '/app/monitoring', label: 'KPI Monitoring', icon: Activity },
        { to: '/app/analytics', label: 'Performance Analytics', icon: BarChart3 },
      ],
    },
    {
      title: 'Insights',
      items: [
        { to: '/app/recommendations', label: 'Recommendations', icon: Lightbulb },
        { to: '/app/action-plans', label: 'Action Plans', icon: ClipboardList },
        { to: '/app/reports', label: 'Reports', icon: FileBarChart },
        { to: '/app/alerts', label: 'Alerts', icon: Bell, badge: 'alerts' },
        { to: '/app/settings', label: 'Settings', icon: Settings },
      ],
    },
  ],
}

const PAGE_TITLES = {
  '/app': 'Dashboard',
  '/app/home': 'Welcome',
  '/app/change-password': 'Change password',
  '/app/users': 'User Management',
  '/app/kpi-builder': 'KPI Management',
  '/app/templates': 'KPI Templates',
  '/app/review': 'Check-in Review',
  '/app/monitoring': 'KPI Monitoring',
  '/app/my-checkins': 'My Check-ins',
  '/app/assigned-kpis': 'Assigned KPIs',
  '/app/analytics': 'Performance Analytics',
  '/app/recommendations': 'Recommendations',
  '/app/action-plans': 'Action Plans',
  '/app/reports': 'Reports',
  '/app/alerts': 'Alerts',
  '/app/settings': 'Settings',
}

function initials(name) {
  return (
    name
      .split(' ')
      .map((part) => part[0])
      .filter(Boolean)
      .slice(0, 2)
      .join('')
      .toUpperCase() || '?'
  )
}

export default function AppShell() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [collapsed, setCollapsed] = useState(
    () => localStorage.getItem('willytics.sidebarCollapsed') === 'true',
  )
  const [mobileOpen, setMobileOpen] = useState(false)
  const [unreadCount, setUnreadCount] = useState(0)
  const sections = NAV_SECTIONS[user?.role] || []
  const roleLabel = ROLE_LABELS[user?.role] || user?.role || 'User'
  const displayName = user?.name || user?.username || 'User'
  const pageTitle = PAGE_TITLES[location.pathname] || 'WILlytics'

  useEffect(() => {
    setMobileOpen(false)
  }, [location.pathname])

  useEffect(() => {
    getNotifications()
      .then((items) => setUnreadCount(items.filter((item) => item.state === 'UNREAD').length))
      .catch(() => {})
  }, [])

  async function handleLogout() {
    await logout()
    navigate('/login', { replace: true })
  }

  function toggleSidebar() {
    setCollapsed((current) => {
      const next = !current
      localStorage.setItem('willytics.sidebarCollapsed', String(next))
      return next
    })
  }

  return (
    <div className={`app-shell${collapsed ? ' sidebar-collapsed' : ''}`}>
      <div
        className={`sidebar-backdrop${mobileOpen ? ' mobile-open' : ''}`}
        onClick={() => setMobileOpen(false)}
      />
      <aside className={`sidebar${mobileOpen ? ' mobile-open' : ''}`}>
        <div className="brand-row">
          <BrandLogo />
          <button
            type="button"
            className="sidebar-toggle"
            aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            onClick={toggleSidebar}
          >
            {collapsed ? <ChevronRight size={16} /> : <ChevronLeft size={16} />}
          </button>
          <button
            type="button"
            className="sidebar-close"
            aria-label="Close navigation"
            onClick={() => setMobileOpen(false)}
          >
            <X size={16} />
          </button>
        </div>

        <nav className="nav" aria-label="Main navigation">
          {sections.map((section) => (
            <div className="nav-section" key={section.title}>
              <p className="nav-section-title">{section.title}</p>
              {section.items.map((item) => {
                const Icon = item.icon
                const badge = item.badge === 'alerts' && unreadCount > 0 ? unreadCount : null
                return (
                  <NavLink
                    key={item.to}
                    to={item.to}
                    end={item.end}
                    className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}
                  >
                    <span className="nav-icon">
                      <Icon size={17} />
                    </span>
                    <span className="nav-label">{item.label}</span>
                    {badge && <span className="nav-badge">{badge}</span>}
                  </NavLink>
                )
              })}
            </div>
          ))}
        </nav>

        <div className="sidebar-footer">
          <div className="sidebar-profile">
            <span className="profile-avatar">{initials(displayName)}</span>
            <span className="sidebar-profile-text">
              <strong>{displayName}</strong>
              <span>{roleLabel}</span>
            </span>
          </div>
        </div>
      </aside>

      <div className="main-column">
        <header className="topbar">
          <div className="topbar-title">
            <button
              type="button"
              className="icon-button mobile-menu-button"
              aria-label="Open navigation"
              onClick={() => setMobileOpen(true)}
            >
              <Menu size={17} />
            </button>
            <div>
              <h1>{pageTitle}</h1>
              <p className="muted small-text">WILlytics · {roleLabel}</p>
            </div>
          </div>

          <div className="topbar-actions">
            {user?.mustChangePassword && (
              <Link className="button link warning-text" to="/app/change-password">
                Change password
              </Link>
            )}
            <Link className="icon-button notification-button" to="/app/alerts" aria-label="Notifications">
              <Bell size={17} />
              {unreadCount > 0 && <span className="notification-dot" />}
            </Link>
            <div className="topbar-user">
              <strong>{displayName}</strong>
              <span className="role-badge">{roleLabel}</span>
            </div>
            <button type="button" className="icon-button" aria-label="Log out" onClick={handleLogout}>
              <LogOut size={17} />
            </button>
          </div>
        </header>

        <main className="content">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
