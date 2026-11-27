import {
  Activity,
  AlertTriangle,
  ArrowUpRight,
  Clock3,
  RefreshCw,
  Target,
} from 'lucide-react'
import { Link } from 'react-router-dom'
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Line,
  LineChart,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import { getDashboard, getMonitoring, getMonitoringHistory } from '../api/system'
import ChartCard from '../components/ChartCard'
import EmptyState from '../components/EmptyState'
import MetricCard from '../components/MetricCard'
import PageHeader from '../components/PageHeader'
import StatusBadge from '../components/StatusBadge'
import useApiData from '../hooks/useApiData'

const STATUS_COLORS = {
  'On track': '#10B981',
  'At risk': '#F4B400',
  'Off track': '#DC2626',
  'No data': '#94A3B8',
}

function number(value) {
  return value == null ? null : Number(value)
}

function shortName(name, max = 14) {
  return name.length > max ? `${name.slice(0, max - 1)}…` : name
}

export default function DashboardPage() {
  const { data, error, loading, reload } = useApiData(
    () =>
      Promise.all([
        getDashboard(),
        getMonitoringHistory({ limit: 12 }),
        getMonitoring({}),
      ]).then(([dashboard, history, monitoring]) => ({ dashboard, history, monitoring })),
    [],
  )

  if (loading && !data) {
    return <div className="route-loading">Loading dashboard...</div>
  }

  if (error && !data) {
    return <div className="alert error">{error.message}</div>
  }

  const dashboard = data.dashboard
  const history = [...data.history].reverse()
  const statusData = [
    { name: 'On track', value: dashboard.onTrack },
    { name: 'At risk', value: dashboard.atRisk },
    { name: 'Off track', value: dashboard.offTrack },
    { name: 'No data', value: dashboard.noData },
  ].filter((item) => item.value > 0)
  const performanceData = data.monitoring.slice(0, 8).map((item) => ({
    name: shortName(item.kpiName),
    expected: number(item.expectedRate) || 0,
    actual: number(item.actualRate) || 0,
  }))
  const trendData = history.map((item) => ({
    name: new Date(item.evaluatedAt).toLocaleDateString(undefined, {
      month: 'short',
      day: 'numeric',
    }),
    expected: number(item.expectedRate) || 0,
    actual: number(item.actualRate) || 0,
  }))

  return (
    <section className="page">
      <PageHeader
        eyebrow="Overview"
        title="Dashboard"
        description="A live view of KPI health, verified progress and recent activity."
        actions={
          <>
            <button type="button" className="button secondary" onClick={reload}>
              <RefreshCw size={15} />
              Refresh
            </button>
            <Link className="button primary" to="/app/monitoring">
              Open monitoring
              <ArrowUpRight size={15} />
            </Link>
          </>
        }
      />

      {error && <div className="alert error">{error.message}</div>}

      <div className="stat-grid">
        <MetricCard
          title="Active KPIs"
          value={dashboard.totalKpis}
          meta="In scope"
          icon={<Target size={17} />}
        />
        <MetricCard
          title="Weighted achievement"
          value={`${dashboard.weightedAchievement}%`}
          meta="Verified"
          tone="positive"
          icon={<Activity size={17} />}
        />
        <MetricCard
          title="At risk / Off track"
          value={`${dashboard.atRisk} / ${dashboard.offTrack}`}
          meta="Need attention"
          tone="warning"
          icon={<AlertTriangle size={17} />}
        />
        <MetricCard
          title="Overdue check-ins"
          value={dashboard.overdue}
          meta="Action required"
          tone="danger"
          icon={<Clock3 size={17} />}
        />
      </div>

      <div className="chart-grid top-gap">
        <ChartCard title="Target vs actual" subtitle="Current cycle progress for the first eight KPIs.">
          {performanceData.length === 0 ? (
            <EmptyState title="No KPI data yet" message="Create a KPI and submit a check-in to see progress." />
          ) : (
            <div className="chart-container">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={performanceData} margin={{ top: 8, right: 8, left: -20, bottom: 0 }}>
                  <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#E5E7EB" />
                  <XAxis dataKey="name" tick={{ fontSize: 11, fill: '#64748B' }} axisLine={false} tickLine={false} />
                  <YAxis domain={[0, 100]} tick={{ fontSize: 11, fill: '#64748B' }} axisLine={false} tickLine={false} />
                  <Tooltip cursor={{ fill: '#F8FAFC' }} />
                  <Bar dataKey="expected" name="Expected %" fill="#0B3D2E" radius={[4, 4, 0, 0]} />
                  <Bar dataKey="actual" name="Actual %" fill="#10B981" radius={[4, 4, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          )}
        </ChartCard>

        <ChartCard title="Status distribution" subtitle="Computed from verified check-in data.">
          {statusData.length === 0 ? (
            <EmptyState title="No status data" message="Statuses appear once KPIs are monitored." />
          ) : (
            <>
              <div className="chart-container">
                <ResponsiveContainer width="100%" height="100%">
                  <PieChart>
                    <Pie
                      data={statusData}
                      dataKey="value"
                      nameKey="name"
                      innerRadius={60}
                      outerRadius={90}
                      paddingAngle={3}
                    >
                      {statusData.map((entry) => (
                        <Cell key={entry.name} fill={STATUS_COLORS[entry.name]} />
                      ))}
                    </Pie>
                    <Tooltip />
                  </PieChart>
                </ResponsiveContainer>
              </div>
              <div className="chart-legend">
                {statusData.map((entry) => (
                  <span key={entry.name}>
                    <i className="legend-dot" style={{ background: STATUS_COLORS[entry.name] }} />
                    {entry.name} · {entry.value}
                  </span>
                ))}
              </div>
            </>
          )}
        </ChartCard>
      </div>

      <div className="chart-grid top-gap">
        <ChartCard title="Performance trend" subtitle="Recent status evaluations from live monitoring history.">
          {trendData.length === 0 ? (
            <EmptyState title="No history yet" message="Trends appear after monitoring evaluates KPIs." />
          ) : (
            <div className="chart-container">
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={trendData} margin={{ top: 8, right: 8, left: -20, bottom: 0 }}>
                  <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#E5E7EB" />
                  <XAxis dataKey="name" tick={{ fontSize: 11, fill: '#64748B' }} axisLine={false} tickLine={false} />
                  <YAxis domain={[0, 100]} tick={{ fontSize: 11, fill: '#64748B' }} axisLine={false} tickLine={false} />
                  <Tooltip />
                  <Line type="monotone" dataKey="expected" name="Expected %" stroke="#0B3D2E" strokeWidth={2} dot={false} />
                  <Line type="monotone" dataKey="actual" name="Actual %" stroke="#10B981" strokeWidth={2} dot={false} />
                </LineChart>
              </ResponsiveContainer>
            </div>
          )}
        </ChartCard>

        <ChartCard title="Category health" subtitle="On-track count by KPI category.">
          <ul className="detail-list vertical">
            {dashboard.categories.map((category) => (
              <li key={category.categoryName}>
                <span>{category.categoryName}</span>
                <strong>
                  {category.total - category.atRisk}/{category.total}
                </strong>
              </li>
            ))}
            {dashboard.categories.length === 0 && (
              <li className="empty-state">No active KPIs.</li>
            )}
          </ul>
        </ChartCard>
      </div>

      <div className="card top-gap">
        <div className="card-header">
          <div>
            <h2>Recent check-ins</h2>
            <p className="muted small-text">Latest verified submissions across your scope.</p>
          </div>
          <Link className="button link" to="/app/reports">
            Open reports
          </Link>
        </div>
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>KPI</th>
                <th>Owner</th>
                <th>Value</th>
                <th>Completion</th>
                <th>Status</th>
              </tr>
            </thead>
            <tbody>
              {dashboard.recentCheckins.map((item) => (
                <tr key={item.id}>
                  <td>{item.kpiName}</td>
                  <td>{item.ownerName}</td>
                  <td>{item.currentValue}</td>
                  <td>{item.completionRate}%</td>
                  <td>
                    <StatusBadge status={item.state} />
                  </td>
                </tr>
              ))}
              {dashboard.recentCheckins.length === 0 && (
                <tr>
                  <td colSpan={5} className="empty-state">
                    No check-ins submitted yet.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
    </section>
  )
}
