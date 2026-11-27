import { useEffect, useState } from 'react'
import { archiveKpi, createKpi, getKpis, updateKpi } from '../api/system'
import { listUsers } from '../api/users'
import Modal from '../components/Modal'
import PageHeader from '../components/PageHeader'
import useMetadata from '../hooks/useMetadata'

const TYPES = ['COUNT', 'PERCENTAGE', 'CURRENCY', 'MILESTONE']

const EMPTY_FORM = {
  name: '',
  cycleId: '',
  categoryId: '',
  type: 'COUNT',
  target: '',
  weight: '',
  unit: '',
  frequency: 'Monthly',
  description: '',
  ownerIds: [],
  milestones: [],
  dates: [],
}

export default function KpiBuilderPage() {
  const { cycles, categories } = useMetadata()
  const [kpis, setKpis] = useState([])
  const [owners, setOwners] = useState([])
  const [editing, setEditing] = useState(null)
  const [showForm, setShowForm] = useState(false)
  const [form, setForm] = useState(EMPTY_FORM)
  const [error, setError] = useState(null)
  const [success, setSuccess] = useState('')

  useEffect(() => {
    Promise.all([
      getKpis(),
      listUsers({ role: 'KPI_OWNER', active: 'true', page: 0, size: 100 }),
    ])
      .then(([kpiData, userData]) => {
        setKpis(kpiData)
        setOwners(userData.content)
      })
      .catch((err) => setError(err))
  }, [])

  function reload() {
    getKpis()
      .then(setKpis)
      .catch((err) => setError(err))
  }

  function openCreate() {
    setEditing(null)
    setShowForm(true)
    setForm({ ...EMPTY_FORM, cycleId: cycles[0]?.id || '', categoryId: categories[0]?.id || '' })
    setError(null)
    setSuccess('')
  }

  function openEdit(kpi) {
    setEditing(kpi)
    setShowForm(true)
    setForm({
      name: kpi.name,
      cycleId: kpi.cycleId,
      categoryId: kpi.categoryId,
      type: kpi.type,
      target: String(kpi.target),
      weight: kpi.weight == null ? '' : String(kpi.weight),
      unit: kpi.unit || '',
      frequency: kpi.frequency,
      description: kpi.description || '',
      ownerIds: kpi.ownerIds,
      milestones: [],
      dates: [],
    })
    setError(null)
    setSuccess('')
  }

  function setField(name, value) {
    setForm((current) => ({ ...current, [name]: value }))
  }

  function setMilestone(index, name, value) {
    setForm((current) => {
      const milestones = [...current.milestones]
      milestones[index] = { ...milestones[index], [name]: value }
      return { ...current, milestones }
    })
  }

  function setDate(index, value) {
    setForm((current) => {
      const dates = [...current.dates]
      dates[index] = { date: value }
      return { ...current, dates }
    })
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setError(null)
    setSuccess('')
    const payload = {
      cycleId: form.cycleId,
      categoryId: form.categoryId,
      name: form.name.trim(),
      description: form.description.trim() || null,
      type: form.type,
      target: Number(form.target),
      weight: form.weight === '' ? null : Number(form.weight),
      unit: form.unit.trim() || null,
      frequency: form.frequency.trim(),
      ownerIds: form.ownerIds,
      milestones: form.milestones
        .filter((milestone) => milestone.name.trim() && milestone.dueDate)
        .map((milestone) => ({
          name: milestone.name.trim(),
          dueDate: milestone.dueDate,
          weight: milestone.weight === '' ? null : Number(milestone.weight),
        })),
      scheduleDates: form.dates.map((item) => item.date).filter(Boolean),
    }
    try {
      if (editing) {
        await updateKpi(editing.id, payload)
        setSuccess('KPI updated. New milestones and check-in dates were appended.')
      } else {
        await createKpi(payload)
        setSuccess('KPI created.')
      }
      setEditing(null)
      setShowForm(false)
      setForm(EMPTY_FORM)
      reload()
    } catch (err) {
      setError(err)
    }
  }

  async function handleArchive(kpi) {
    if (!window.confirm(`Archive "${kpi.name}"?`)) return
    try {
      await archiveKpi(kpi.id)
      reload()
    } catch (err) {
      setError(err)
    }
  }

  return (
    <section className="page">
      <PageHeader
        eyebrow="KPI management"
        title="KPI Builder"
        description="Define targets, owners, milestones and check-in dates."
        actions={
          <button type="button" className="button primary" onClick={openCreate}>
            New KPI
          </button>
        }
      />

      {success && <div className="alert success">{success}</div>}
      {error && <div className="alert error">{error.message}</div>}

      <div className="table-wrap">
        <table className="data-table">
          <thead>
            <tr>
              <th>KPI</th>
              <th>Cycle</th>
              <th>Category</th>
              <th>Type</th>
              <th>Target</th>
              <th>Weight</th>
              <th>Owners</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {kpis.map((kpi) => (
              <tr key={kpi.id}>
                <td>{kpi.name}</td>
                <td>{kpi.cycleName}</td>
                <td>{kpi.categoryName}</td>
                <td>{kpi.type}</td>
                <td>{kpi.target}</td>
                <td>{kpi.weight ?? '—'}</td>
                <td>{kpi.ownerNames.join(', ')}</td>
                <td>
                  <div className="row-actions">
                    <button type="button" className="button link" onClick={() => openEdit(kpi)}>
                      Edit
                    </button>
                    <button type="button" className="button link danger" onClick={() => handleArchive(kpi)}>
                      Archive
                    </button>
                  </div>
                </td>
              </tr>
            ))}
            {kpis.length === 0 && (
              <tr>
                <td colSpan={8} className="empty-state">
                  No active KPIs yet.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      {showForm && (
        <Modal
          title={editing ? 'Edit KPI' : 'New KPI'}
          onClose={() => {
            setShowForm(false)
            setEditing(null)
          }}
          wide
        >
          <form onSubmit={handleSubmit}>
            <div className="form-grid">
              <div className="field">
                <label htmlFor="kpi-name">Name</label>
                <input
                  id="kpi-name"
                  value={form.name}
                  onChange={(event) => setField('name', event.target.value)}
                  aria-invalid={Boolean(error?.fieldErrors?.name)}
                />
                {error?.fieldErrors?.name && <span className="field-error">{error.fieldErrors.name}</span>}
              </div>
              <div className="field">
                <label htmlFor="kpi-type">Type</label>
                <select id="kpi-type" value={form.type} onChange={(event) => setField('type', event.target.value)}>
                  {TYPES.map((type) => (
                    <option key={type}>{type}</option>
                  ))}
                </select>
              </div>
              <div className="field">
                <label htmlFor="kpi-cycle">Cycle</label>
                <select
                  id="kpi-cycle"
                  value={form.cycleId}
                  onChange={(event) => setField('cycleId', event.target.value)}
                >
                  <option value="">Select cycle</option>
                  {cycles.map((cycle) => (
                    <option key={cycle.id} value={cycle.id}>
                      {cycle.name}
                    </option>
                  ))}
                </select>
              </div>
              <div className="field">
                <label htmlFor="kpi-category">Category</label>
                <select
                  id="kpi-category"
                  value={form.categoryId}
                  onChange={(event) => setField('categoryId', event.target.value)}
                >
                  <option value="">Select category</option>
                  {categories.map((category) => (
                    <option key={category.id} value={category.id}>
                      {category.name}
                    </option>
                  ))}
                </select>
              </div>
              <div className="field">
                <label htmlFor="kpi-target">Target</label>
                <input
                  id="kpi-target"
                  type="number"
                  step="0.0001"
                  value={form.target}
                  onChange={(event) => setField('target', event.target.value)}
                />
              </div>
              <div className="field">
                <label htmlFor="kpi-weight">Weight (%)</label>
                <input
                  id="kpi-weight"
                  type="number"
                  step="0.0001"
                  value={form.weight}
                  onChange={(event) => setField('weight', event.target.value)}
                />
              </div>
              <div className="field">
                <label htmlFor="kpi-unit">Unit</label>
                <input id="kpi-unit" value={form.unit} onChange={(event) => setField('unit', event.target.value)} />
              </div>
              <div className="field">
                <label htmlFor="kpi-frequency">Check-in frequency</label>
                <input
                  id="kpi-frequency"
                  value={form.frequency}
                  onChange={(event) => setField('frequency', event.target.value)}
                />
              </div>
              <div className="field span-2">
                <label htmlFor="kpi-owners">Owners</label>
                <select
                  id="kpi-owners"
                  multiple
                  size={4}
                  value={form.ownerIds}
                  onChange={(event) =>
                    setField(
                      'ownerIds',
                      Array.from(event.target.selectedOptions).map((option) => option.value),
                    )
                  }
                >
                  {owners.map((owner) => (
                    <option key={owner.id} value={owner.id}>
                      {owner.name} ({owner.username})
                    </option>
                  ))}
                </select>
                <span className="field-hint">Hold Ctrl/Cmd to select multiple owners.</span>
                {error?.fieldErrors?.ownerIds && <span className="field-error">{error.fieldErrors.ownerIds}</span>}
              </div>
              <div className="field span-2">
                <label htmlFor="kpi-description">Description</label>
                <textarea
                  id="kpi-description"
                  rows={2}
                  value={form.description}
                  onChange={(event) => setField('description', event.target.value)}
                />
              </div>
            </div>

            <h3>Milestones</h3>
            {form.milestones.map((milestone, index) => (
              <div className="repeat-row" key={index}>
                <input
                  aria-label={`Milestone ${index + 1} name`}
                  placeholder="Milestone name"
                  value={milestone.name}
                  onChange={(event) => setMilestone(index, 'name', event.target.value)}
                />
                <input
                  aria-label={`Milestone ${index + 1} due date`}
                  type="date"
                  value={milestone.dueDate}
                  onChange={(event) => setMilestone(index, 'dueDate', event.target.value)}
                />
                <input
                  aria-label={`Milestone ${index + 1} weight`}
                  type="number"
                  step="0.0001"
                  placeholder="Weight"
                  value={milestone.weight}
                  onChange={(event) => setMilestone(index, 'weight', event.target.value)}
                />
                <button
                  type="button"
                  className="button link danger"
                  onClick={() =>
                    setForm((current) => ({
                      ...current,
                      milestones: current.milestones.filter((_, itemIndex) => itemIndex !== index),
                    }))
                  }
                >
                  Remove
                </button>
              </div>
            ))}
            <button
              type="button"
              className="button secondary"
              onClick={() =>
                setForm((current) => ({
                  ...current,
                  milestones: [...current.milestones, { name: '', dueDate: '', weight: '' }],
                }))
              }
            >
              Add milestone
            </button>

            <h3>Check-in dates</h3>
            {form.dates.map((item, index) => (
              <div className="repeat-row" key={index}>
                <input
                  aria-label={`Check-in date ${index + 1}`}
                  type="date"
                  value={item.date}
                  onChange={(event) => setDate(index, event.target.value)}
                />
                <button
                  type="button"
                  className="button link danger"
                  onClick={() =>
                    setForm((current) => ({
                      ...current,
                      dates: current.dates.filter((_, itemIndex) => itemIndex !== index),
                    }))
                  }
                >
                  Remove
                </button>
              </div>
            ))}
            <button
              type="button"
              className="button secondary"
              onClick={() => setForm((current) => ({ ...current, dates: [...current.dates, { date: '' }] }))}
            >
              Add check-in date
            </button>
            {editing && <p className="field-hint">Editing appends new milestones and dates; existing ones are kept.</p>}

            <div className="form-actions">
              <button
                type="button"
                className="button secondary"
                onClick={() => {
                  setShowForm(false)
                  setEditing(null)
                }}
              >
                Cancel
              </button>
              <button type="submit" className="button primary">
                Save KPI
              </button>
            </div>
          </form>
        </Modal>
      )}
    </section>
  )
}
