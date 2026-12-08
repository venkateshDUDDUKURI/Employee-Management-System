import { queryOptions, useQueryClient } from '@tanstack/react-query'
import { api } from './client'
import type { Account, AuditEvent, DashboardSummary, Department, EmployeeDetail, EmployeeSummary, Envelope } from '../types/models'

export const queries = {
  dashboard: () => queryOptions({ queryKey: ['dashboard'], queryFn: ({ signal }) => api<DashboardSummary>('/dashboard/summary', { signal }) }),
  departments: () => queryOptions({ queryKey: ['departments'], queryFn: ({ signal }) => api<Department[]>('/departments', { signal }) }),
  employees: (parameters: string) => queryOptions({
    queryKey: ['employees', 'list', parameters],
    queryFn: ({ signal }) => api<Envelope<EmployeeSummary>>('/employees?' + parameters, { signal }),
  }),
  employee: (id: string) => queryOptions({
    queryKey: ['employees', 'detail', id], queryFn: ({ signal }) => api<EmployeeDetail>('/employees/' + id, { signal }),
  }),
  accounts: (page: number) => queryOptions({
    queryKey: ['accounts', page], queryFn: ({ signal }) => api<Envelope<Account>>('/users?page=' + page, { signal }),
  }),
  audit: (parameters: string) => queryOptions({
    queryKey: ['audit', parameters], queryFn: ({ signal }) => api<Envelope<AuditEvent>>('/audit-logs?' + parameters, { signal }),
  }),
}

export function useInvalidateManagement() {
  const client = useQueryClient()
  return () => Promise.all(['dashboard', 'departments', 'employees', 'accounts', 'audit']
    .map((section) => client.invalidateQueries({ queryKey: [section] })))
}
