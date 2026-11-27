export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api'

const CSRF_HEADER_NAME = 'X-Requested-With'
const SAFE_METHODS = new Set(['GET', 'HEAD', 'OPTIONS', 'TRACE'])

export class ApiError extends Error {
  constructor(status, payload = {}) {
    super(payload.message || 'The request could not be completed.')
    this.name = 'ApiError'
    this.status = status
    this.code = payload.code || 'UNKNOWN'
    this.fieldErrors = payload.fieldErrors || {}
  }
}

export async function apiFetch(path, options = {}) {
  const method = options.method || 'GET'
  const headers = new Headers(options.headers)

  if (!SAFE_METHODS.has(method.toUpperCase())) {
    headers.set(CSRF_HEADER_NAME, 'XMLHttpRequest')
  }

  if (options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    method,
    headers,
    credentials: 'include',
  })

  if (response.status === 204) {
    return null
  }

  const text = await response.text()
  let payload = null

  if (text) {
    try {
      payload = JSON.parse(text)
    } catch {
      payload = null
    }
  }

  if (!response.ok) {
    throw new ApiError(response.status, payload)
  }

  return payload
}
