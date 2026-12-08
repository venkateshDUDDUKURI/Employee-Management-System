import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { AuthProvider } from '../src/auth/AuthProvider'
import { App } from '../src/routes/App'
import { signOut } from '../src/api/client'
import type { Role } from '../src/types/models'

const response = (data: unknown, status = 200) => new Response(data === undefined ? null : JSON.stringify(data), { status })
const session = (role: Role) => ({
  accessToken: 'test-only-token', expiresIn: 900,
  user: { id: 1, email: 'tester@example.test', role, employeeId: null, mustChangePassword: false },
})

function mount(path: string) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(<QueryClientProvider client={client}>
    <MemoryRouter initialEntries={[path]}><AuthProvider><App /></AuthProvider></MemoryRouter>
  </QueryClientProvider>)
}

afterEach(async () => {
  await signOut().catch(() => undefined)
  vi.unstubAllGlobals()
})

describe('workspace', () => {
  it('validates the login form, toggles password visibility, and shows a generic denial', async () => {
    const fetch = vi.fn(async (path: string) => response(undefined, path.endsWith('/logout') ? 204 : 401))
    vi.stubGlobal('fetch', fetch)
    mount('/login')
    const user = userEvent.setup()
    const email = await screen.findByLabelText('Login email')
    const password = screen.getByLabelText('Password')
    await user.click(screen.getByRole('button', { name: 'Sign in' }))
    expect(email).toBeInvalid()
    expect(fetch.mock.calls.filter(([path]) => path.endsWith('/login'))).toHaveLength(0)
    await user.type(email, 'test@example.test')
    await user.type(password, 'synthetic-test-value')
    await user.click(screen.getByRole('button', { name: 'Show password' }))
    expect(password).toHaveAttribute('type', 'text')
    await user.click(screen.getByRole('button', { name: 'Sign in' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('The email or password is incorrect.')
  })

  it('guards administrator routes and hides links for HR', async () => {
    vi.stubGlobal('fetch', vi.fn(async (path: string) => path.endsWith('/refresh') ? response(session('HR')) : response(undefined, 204)))
    mount('/accounts')
    expect(await screen.findByRole('heading', { name: 'Access restricted' })).toBeVisible()
    const nav = within(screen.getByRole('navigation', { name: 'Main navigation' }))
    expect(nav.getByRole('link', { name: 'Employees' })).toBeVisible()
    expect(nav.queryByRole('link', { name: 'User accounts' })).toBeNull()
  })

  it('uses debounced search and department and status filters for the employee directory', async () => {
    const fetch = vi.fn(async (path: string) => {
      if (path.endsWith('/refresh')) return response(session('ADMIN'))
      if (path.endsWith('/departments')) return response([{ id: 3, name: 'Engineering', version: 0 }])
      if (path.includes('/employees?')) return response({ page: 0, size: 10, totalElements: 0, totalPages: 0, content: [] })
      return response(undefined, 204)
    })
    vi.stubGlobal('fetch', fetch)
    mount('/employees')
    const user = userEvent.setup()
    await user.type(await screen.findByRole('searchbox', { name: 'Search employees' }), 'Asha')
    await user.selectOptions(screen.getByRole('combobox', { name: 'Filter department' }), '3')
    await user.selectOptions(screen.getByRole('combobox', { name: 'Filter status' }), 'ARCHIVED')
    await vi.waitFor(() => expect(fetch.mock.calls.some(([path]) =>
      path.includes('search=Asha') && path.includes('departmentId=3') && path.includes('status=ARCHIVED'))).toBe(true))
    expect(await screen.findByText('No employees found')).toBeVisible()
  })

  it('offers a retry when the dashboard request fails', async () => {
    let attempts = 0
    vi.stubGlobal('fetch', vi.fn(async (path: string) => {
      if (path.endsWith('/refresh')) return response(session('ADMIN'))
      if (path.endsWith('/logout')) return response(undefined, 204)
      if (++attempts === 1) throw new TypeError('network failure')
      return response({ totalEmployees: 0, activeEmployees: 0, inactiveEmployees: 0, totalDepartments: 0,
        archivedEmployees: 0, employeesByDepartment: [], recentHires: [] })
    }))
    mount('/dashboard')
    expect(await screen.findByRole('alert')).toHaveTextContent('The server could not be reached.')
    await userEvent.click(screen.getByRole('button', { name: 'Try again' }))
    expect(await screen.findByText('No recent hires')).toBeVisible()
  })
})
