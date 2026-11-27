import { apiFetch } from './client'

export function login(credentials) {
  return apiFetch('/v1/auth/login', {
    method: 'POST',
    body: JSON.stringify(credentials),
  })
}

export function changePassword(passwords) {
  return apiFetch('/v1/auth/change-password', {
    method: 'POST',
    body: JSON.stringify(passwords),
  })
}

export function logout() {
  return apiFetch('/v1/auth/logout', {
    method: 'POST',
  })
}

export function getCurrentUser() {
  return apiFetch('/v1/auth/me')
}
