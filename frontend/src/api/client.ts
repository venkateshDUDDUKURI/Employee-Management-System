import type { Access, Identity, Problem } from '../types/models'

export class ApiError extends Error {
  constructor(public status: number, public problem: Problem) {
    super(problem.detail ?? 'The request could not be completed.')
  }
}

const base = '/api/v1'
let access: Access | null = null
let generation = 0
let pending: Promise<Access | null> | null = null
const listeners = new Set<() => void>()

function setAccess(value: Access | null) {
  access = value
  listeners.forEach((listener) => listener())
}

export function subscribe(listener: () => void) {
  listeners.add(listener)
  return () => { listeners.delete(listener) }
}

export function currentIdentity(): Identity | null {
  return access?.user ?? null
}

async function send<T>(path: string, init: RequestInit = {}, token?: string, cookies = false): Promise<T> {
  const headers = new Headers(init.headers)
  headers.set('Accept', 'application/json, application/problem+json')
  if (init.body) headers.set('Content-Type', 'application/json')
  if (token) headers.set('Authorization', `Bearer ${token}`)
  let response: Response
  try {
    response = await fetch(base + path, { ...init, headers, credentials: cookies ? 'same-origin' : 'omit' })
  } catch (error) {
    if (init.signal?.aborted) throw error
    throw new ApiError(0, { detail: 'The server could not be reached. Check your connection and try again.' })
  }
  if (!response.ok) {
    const data: Problem = await response.json().catch(() => ({}))
    if (!data.detail && response.status >= 500) data.detail = 'The server is temporarily unavailable. Try again shortly.'
    throw new ApiError(response.status, data)
  }
  return response.status === 204 ? undefined as T : response.json() as Promise<T>
}

async function withCookieLock<T>(operation: () => Promise<T>): Promise<T> {
  return navigator.locks ? await navigator.locks.request('ems-auth-cookie', operation) : operation()
}

export function refreshSession() {
  if (pending) return pending
  const original = generation
  pending = withCookieLock(async () => {
    if (original !== generation) return null
    try {
      const result = await send<Access>('/auth/refresh', { method: 'POST' }, undefined, true)
      if (original !== generation) return null
      setAccess(result)
      return result
    } catch (error) {
      if (original === generation) setAccess(null)
      if (error instanceof ApiError && error.status === 401) return null
      throw error
    }
  }).finally(() => { pending = null })
  return pending
}

export async function signIn(email: string, password: string) {
  const original = ++generation
  const result = await withCookieLock(() => send<Access>('/auth/login', {
    method: 'POST', body: JSON.stringify({ email, password }),
  }, undefined, true))
  if (original === generation) setAccess(result)
}

export async function signOut() {
  ++generation
  setAccess(null)
  await withCookieLock(() => send<void>('/auth/logout', { method: 'POST' }, undefined, true))
}

export function changePassword(currentPassword: string, newPassword: string) {
  const original = generation
  return authenticated((token) => withCookieLock(async () => {
    if (generation !== original) throw new ApiError(401, { detail: 'The active session changed. Sign in again.' })
    await send<void>('/auth/change-password', json('POST', { currentPassword, newPassword }), token, true)
    ++generation
    setAccess(null)
  }))
}

async function authenticated<T>(request: (token?: string) => Promise<T>): Promise<T> {
  const prior = access?.accessToken
  const userId = access?.user.id
  const original = generation
  try {
    return await request(prior)
  } catch (error) {
    if (!(error instanceof ApiError) || error.status !== 401 || original !== generation || !prior) throw error
    const renewed = access?.accessToken !== prior ? access : await refreshSession()
    if (!renewed || renewed.user.id !== userId || original !== generation) throw error
    return request(renewed.accessToken)
  }
}

export function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  return authenticated((token) => send<T>(path, init, token))
}

export function json(method: string, input: unknown): RequestInit {
  return { method, body: JSON.stringify(input) }
}
