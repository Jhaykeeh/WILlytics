import { LayoutGrid, List, RefreshCw, Search } from 'lucide-react'
import { useEffect, useState } from 'react'
import { getMonitoring } from '../api/system'
import EmptyState from '../components/EmptyState'
import PageHeader from '../components/PageHeader'
import ProgressBar from '../components/ProgressBar'
import StatusBadge from '../components/StatusBadge'
import useApiData from '../hooks/useApiData'
import useMetadata from '../hooks/useMetadata'

const STATUSES = ['ON_TRACK', 'AT_RISK', 'OFF_TRACK', 'NO_DATA']
const STATUS_ORDER = { OFF_TRACK: 0, NO_DATA: 1, AT_RISK: 2, ON_TRACK: 3 }
const PAGE_SIZE = 10

function label(status) {
  return status.replaceAll('_', ' ')
}

function progressTone(status) {
  if (status === 'OFF_TRACK' || status === 'NO_DATA') return 'danger'
  if (status === 'AT_RISK') return 'warning'
  return ''
}

export default function MonitoringPage() {
  const { cycles, categories } = useMetadata()
  const [filters, setFilters] = useState({ cycleId: '', categoryId: '', status: '', q: '' })
  const [sort, setSort] = useState('status')
  const [view, setView] = useState('table')
  const [page, setPage] = useState(1)
  const { data, error, loading, reload } = useApiData(
    () =>
      getMonitoring({
        cycleId: filters.cycleId,
        categoryId: filters.categoryId,
        status: filters.status,
      }),
    [filters.cycleId, filters.categoryId, filters.status],
  )

  useEffect(() => {
    setPage(1)
  }, [filters.q, filters.cycleId, filters.categoryId, filters.status, sort])

  function setField(name, value) {
    setFilters((current) => ({ ...current, [name]: value }))
  }

  const items = (data || [])
    .filter((item) => {
      const query = filters.q.trim().toLowerCase()
      if (!query) return true
      return (
        item.kpiName.toLowerCase().includes(query) ||
        item.categoryName.toLowerCase().includes(query) ||
        item.ownerNames.join(' ').toLowerCase().includes(query)
      )
    })
    .sort((a, b) => {
      if (sort === 'progress') return Number(b.actualRate || 0) - Number(a.actualRate || 0)
      if (sort === 'name') return a.kpiName.localeCompare(b.kpiName)
      return STATUS_ORDER[a.status] - STATUS_ORDER[b.status]
    })
  const totalPages = Math.max(1, Math.ceil(items.length / PAGE_SIZE))
  const visible = items.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE)

  return (
    <section className="page">
      <PageHeader
        eyebrow="Monitoring"
        title="KPI Monitoring"
        description="Status is computed from verified progress against each cycle schedule."
        actions={
          <button type="button" className="button secondary" onClick={reload}>
            <RefreshCw size={15} />
            Refresh
          </button>
        }
      />

      {error && <div className="alert error">{error.message}</div>}

      <div className="toolbar">
        <div className="search-box">
          <Search size={15} />
          <input
            type="search"
            placeholder="Search KPI, category or owner"
            value={filters.q}
            onChange={(event) => setField('q', event.target.value)}
            aria-label="Search monitoring rows"
          />
        </div>
        <div className="field compact">
          <label htmlFor="monitor-cycle">Cycle</label>
          <select id="monitor-cycle" value={filters.cycleId} onChange={(event) => setField('cycleId', event.target.value)}>
            <option value="">All cycles</option>
            {cycles.map((cycle) => (
              <option key={cycle.id} value={cycle.id}>
                {cycle.name}
              </option>
            ))}
          </select>
        </div>
        <div className="field compact">
          <label htmlFor="monitor-category">Category</label>
          <select
            id="monitor-category"
            value={filters.categoryId}
            onChange={(event) => setField('categoryId', event.target.value)}
          >
            <option value="">All categories</option>
            {categories.map((category) => (
              <option key={category.id} value={category.id}>
                {category.name}
              </option>
            ))}
          </select>
        </div>
        <div className="field compact">
          <label htmlFor="monitor-status">Status</label>
          <select id="monitor-status" value={filters.status} onChange={(event) => setField('status', event.target.value)}>
            <option value="">All statuses</option>
            {STATUSES.map((status) => (
              <option key={status} value={status}>
                {label(status)}
              </option>
            ))}
          </select>
        </div>
        <div className="field compact">
          <label htmlFor="monitor-sort">Sort</label>
          <select id="monitor-sort" value={sort} onChange={(event) => setSort(event.target.value)}>
            <option value="status">Priority</option>
            <option value="progress">Highest progress</option>
            <option value="name">KPI name</option>
          </select>
        </div>
        <div className="segmented" aria-label="View mode">
          <button
            type="button"
            className={view === 'table' ? 'active' : ''}
            onClick={() => setView('table')}
            aria-label="Table view"
          >
            <List size={15} />
          </button>
          <button
            type="button"
            className={view === 'cards' ? 'active' : ''}
            onClick={() => setView('cards')}
            aria-label="Card view"
          >
            <LayoutGrid size={15} />
          </button>
        </div>
      </div>

      <p className="muted small-text">
        {loading && !data ? 'Loading monitoring...' : `${items.length} KPI${items.length === 1 ? '' : 's'} in view`}
      </p>

      {view === 'table' ? (
        <div className="table-wrap top-gap">
          <table className="data-table">
            <thead>
              <tr>
                <th>KPI</th>
                <th>Category</th>
                <th>Status</th>
                <th>Progress</th>
                <th>Expected</th>
                <th>Actual</th>
                <th>Flags</th>
                <th>Owners</th>
              </tr>
            </thead>
            <tbody>
              {visible.map((item) => (
                <tr key={item.kpiId}>
                  <td>
                    {item.kpiName}
                    <span className="muted small-text">{item.cycleName}</span>
                  </td>
                  <td>{item.categoryName}</td>
                  <td>
                    <StatusBadge status={item.status} />
                  </td>
                  <td style={{ minWidth: 140 }}>
                    <ProgressBar value={item.actualRate} tone={progressTone(item.status)} />
                  </td>
                  <td className="numeric">{item.expectedRate}%</td>
                  <td className="numeric">{item.actualRate == null ? '—' : `${item.actualRate}%`}</td>
                  <td>
                    <div className="flag-list">
                      {item.overdue && <span className="badge status-danger">Overdue</span>}
                      {item.noData && <span className="badge status-inactive">No data</span>}
                      {item.completed && <span className="badge status-active">Completed</span>}
                      {item.missed && <span className="badge status-warning">Missed</span>}
                    </div>
                  </td>
                  <td>{item.ownerNames.join(', ') || '—'}</td>
                </tr>
              ))}
              {visible.length === 0 && (
                <tr>
                  <td colSpan={8} className="empty-state">
                    No KPIs match these filters.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      ) : (
        <div className="cards top-gap">
          {visible.map((item) => (
            <div className="card" key={item.kpiId}>
              <div className="card-header">
                <h3>{item.kpiName}</h3>
                <StatusBadge status={item.status} />
              </div>
              <p className="muted small-text">
                {item.categoryName} · {item.cycleName}
              </p>
              <div className="progress-label">
                <span>Actual {item.actualRate == null ? '—' : `${item.actualRate}%`}</span>
                <span>Expected {item.expectedRate}%</span>
              </div>
              <ProgressBar value={item.actualRate} tone={progressTone(item.status)} />
              <p className="muted small-text top-gap">Owners: {item.ownerNames.join(', ') || '—'}</p>
            </div>
          ))}
          {visible.length === 0 && (
            <div className="card">
              <EmptyState title="No KPIs match" message="Adjust the filters to see more results." />
            </div>
          )}
        </div>
      )}

      {items.length > PAGE_SIZE && (
        <div className="pagination">
          <span>
            Page {page} of {totalPages}
          </span>
          <div className="toolbar-actions">
            <button type="button" className="button secondary" disabled={page === 1} onClick={() => setPage(page - 1)}>
              Previous
            </button>
            <button
              type="button"
              className="button secondary"
              disabled={page === totalPages}
              onClick={() => setPage(page + 1)}
            >
              Next
            </button>
          </div>
        </div>
      )}
    </section>
  )
}
