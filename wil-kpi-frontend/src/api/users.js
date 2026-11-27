import { apiFetch } from './client'

export function listUsers({ q, role, active, page, size }) {
  const params = new URLSearchParams()
  if (q) params.set('q', q)
  if (role) params.set('role', role)
  if (active) params.set('active', active)
  params.set('page', String(page))
  params.set('size', String(size))
  return apiFetch(`/v1/users?${params.toString()}`)
}

export function createUser(payload) {
  return apiFetch('/v1/users', {
    method: 'POST',
    body: JSON.stringify(payload),
  })
}

export function updateUser(id, payload) {
  return apiFetch(`/v1/users/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })
}

export function deactivateUser(id) {
  return apiFetch(`/v1/users/${id}/deactivate`, {
    method: 'POST',
  })
}

export function activateUser(id) {
  return apiFetch(`/v1/users/${id}/activate`, {
    method: 'POST',
  })
}
