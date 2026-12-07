import { API_BASE_URL, apiFetch } from './client'

export function getCycles() {
  return apiFetch('/v1/cycles')
}

export function getCategories() {
  return apiFetch('/v1/categories')
}

export function getRootCauseTags() {
  return apiFetch('/v1/root-cause-tags')
}

export function getKpis(params = {}) {
  return apiFetch(`/v1/kpis${toQuery(params)}`)
}

export function getKpi(id) {
  return apiFetch(`/v1/kpis/${id}`)
}

export function createKpi(payload) {
  return apiFetch('/v1/kpis', { method: 'POST', body: JSON.stringify(payload) })
}

export function updateKpi(id, payload) {
  return apiFetch(`/v1/kpis/${id}`, { method: 'PUT', body: JSON.stringify(payload) })
}

export function archiveKpi(id) {
  return apiFetch(`/v1/kpis/${id}/archive`, { method: 'POST' })
}

export function rolloverKpi(id, targetCycleId) {
  return apiFetch(`/v1/kpis/${id}/rollover`, {
    method: 'POST',
    body: JSON.stringify({ targetCycleId }),
  })
}

export function getMyCheckins() {
  return apiFetch('/v1/checkins/my')
}

export function submitCheckin(payload) {
  return apiFetch('/v1/checkins', { method: 'POST', body: JSON.stringify(payload) })
}

export function getCheckin(id) {
  return apiFetch(`/v1/checkins/${id}`)
}

export function getReviewQueue(state = 'SUBMITTED') {
  return apiFetch(`/v1/checkins/review?state=${encodeURIComponent(state)}`)
}

export function reviewCheckin(id, payload) {
  return apiFetch(`/v1/checkins/${id}/review`, { method: 'POST', body: JSON.stringify(payload) })
}

export function getMonitoring(params = {}) {
  return apiFetch(`/v1/monitoring${toQuery(params)}`)
}

export function getMonitoringHistory(params = {}) {
  return apiFetch(`/v1/monitoring/history${toQuery(params)}`)
}

export function getActionPlans() {
  return apiFetch('/v1/action-plans')
}

export function createActionPlan(payload) {
  return apiFetch('/v1/action-plans', { method: 'POST', body: JSON.stringify(payload) })
}

export function updateActionPlan(id, payload) {
  return apiFetch(`/v1/action-plans/${id}`, { method: 'PUT', body: JSON.stringify(payload) })
}

export function getAlertRules() {
  return apiFetch('/v1/alerts/rules')
}

export function updateAlertRules(payload) {
  return apiFetch('/v1/alerts/rules', { method: 'PUT', body: JSON.stringify(payload) })
}

export function runAlertCheck() {
  return apiFetch('/v1/alerts/run', { method: 'POST' })
}

export function getNotifications() {
  return apiFetch('/v1/alerts/notifications')
}

export function markNotificationRead(id) {
  return apiFetch(`/v1/alerts/notifications/${id}/read`, { method: 'POST' })
}

export function getDashboard() {
  return apiFetch('/v1/dashboard')
}

export function getReport(params = {}) {
  return apiFetch(`/v1/reports${toQuery(params)}`)
}

export async function downloadReport(params = {}) {
  const response = await fetch(`${API_BASE_URL}/v1/reports/export${toQuery(params)}`, {
    credentials: 'include',
    headers: { 'X-Requested-With': 'XMLHttpRequest' },
  })
  if (!response.ok) {
    throw new Error('Unable to export report')
  }
  const blob = await response.blob()
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = 'wil-kpi-report.csv'
  document.body.appendChild(anchor)
  anchor.click()
  anchor.remove()
  URL.revokeObjectURL(url)
}

export async function downloadReportPdf(params = {}) {
  const response = await fetch(`${API_BASE_URL}/v1/reports/export/pdf${toQuery(params)}`, {
    credentials: 'include',
    headers: { 'X-Requested-With': 'XMLHttpRequest' },
  })
  if (!response.ok) {
    let message = 'Unable to export PDF report'
    try {
      const payload = await response.json()
      if (payload?.message) {
        message = payload.message
      }
    } catch {
      // Response was not JSON; keep the default message.
    }
    throw new Error(message)
  }
  const blob = await response.blob()
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = `wil-kpi-report-${new Date().toLocaleDateString('en-CA')}.pdf`
  document.body.appendChild(anchor)
  anchor.click()
  anchor.remove()
  URL.revokeObjectURL(url)
}

function toQuery(params) {
  const query = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== '' && value !== null && value !== undefined) {
      query.set(key, String(value))
    }
  })
  const text = query.toString()
  return text ? `?${text}` : ''
}