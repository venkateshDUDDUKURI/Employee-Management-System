import { afterEach, expect, it, vi } from 'vitest'
import { api, ApiError, currentIdentity, signIn, signOut } from '../src/api/client'

function access(accessToken: string) {
  return new Response(JSON.stringify({
    accessToken, expiresIn: 900, user: { id: 1, role: 'ADMIN', email: 'admin@example.test', mustChangePassword: false, employeeId: null },
  }))
}

afterEach(async () => {
  await signOut().catch(() => undefined)
  vi.unstubAllGlobals()
})

it('refreshes once for concurrent 401 responses and retries each request once', async () => {
  const fetch = vi.fn(async (path: string, init: RequestInit) => {
    if (path.endsWith('/login')) return access('old')
    if (path.endsWith('/refresh')) return access('new')
    if (path.endsWith('/logout')) return new Response(null, { status: 204 })
    return new Headers(init.headers).get('Authorization') === 'Bearer new'
      ? new Response('{"ok":true}') : new Response('{}', { status: 401 })
  })
  vi.stubGlobal('fetch', fetch)
  await signIn('admin@example.test', 'synthetic-test-value')
  const result = await Promise.all([api('/employees'), api('/departments')])
  expect(result).toEqual([{ ok: true }, { ok: true }])
  expect(fetch.mock.calls.filter(([path]) => path.endsWith('/refresh'))).toHaveLength(1)
  const bearerCalls = fetch.mock.calls.filter(([path]) => !path.includes('/auth/'))
  expect(bearerCalls).toHaveLength(4)
  expect(bearerCalls.every(([, init]) => init.credentials === 'omit')).toBe(true)
})

it('does not refresh on forbidden responses and clears identity when refresh fails', async () => {
  const fetch = vi.fn(async (path: string) => {
    if (path.endsWith('/login')) return access('old')
    if (path.endsWith('/logout')) return new Response(null, { status: 204 })
    return new Response('{}', { status: path.endsWith('/users') ? 403 : 401 })
  })
  vi.stubGlobal('fetch', fetch)
  await signIn('admin@example.test', 'synthetic-test-value')
  await expect(api('/users')).rejects.toMatchObject({ status: 403 })
  expect(fetch.mock.calls.some(([path]) => path.endsWith('/refresh'))).toBe(false)
  await expect(api('/employees')).rejects.toBeInstanceOf(ApiError)
  expect(currentIdentity()).toBeNull()
})
