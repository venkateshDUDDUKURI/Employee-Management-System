import { useState, type FormEvent } from 'react'
import { keepPreviousData, useMutation, useQuery } from '@tanstack/react-query'
import { KeyRound, Pencil, Plus } from 'lucide-react'
import { useSearchParams } from 'react-router-dom'
import { api, ApiError, json } from '../api/client'
import { queries, useInvalidateManagement } from '../api/queries'
import { roleLabel } from '../components/Layout'
import { Dialog, Empty, Field, Loading, Notice, PageHeading, Pagination, StatusBadge, timestamp } from '../components/ui'
import type { Account, Role } from '../types/models'

type AccountAction = { kind: 'create' } | { kind: 'edit' | 'reset'; account: Account }
const roles: Role[] = ['ADMIN', 'HR', 'EMPLOYEE']

export function AccountsPage() {
  const [page, setPage] = useState(0)
  const [action, setAction] = useState<AccountAction | null>(null)
  const accounts = useQuery({ ...queries.accounts(page), placeholderData: keepPreviousData })
  const invalidate = useInvalidateManagement()
  const mutation = useMutation({
    mutationFn: ({ action, data }: { action: AccountAction; data: FormData }) => {
      const text = (key: string) => String(data.get(key) ?? '')
      if (action.kind === 'create') return api<Account | void>('/users', json('POST', {
        email: text('email').trim(), role: text('role'), employeeId: text('employeeId') ? Number(text('employeeId')) : null,
        temporaryPassword: text('temporaryPassword'),
      }))
      const path = '/users/' + action.account.id
      const version = action.account.version
      return action.kind === 'edit' ? api<Account | void>(path, json('PATCH', {
        role: text('role'), enabled: data.get('enabled') === 'on', version,
      })) : api<Account | void>(path + '/reset-password', json('POST', { temporaryPassword: text('temporaryPassword'), version }))
    },
    onSuccess: async () => { setAction(null); await invalidate() },
  })
  function open(next: AccountAction) { mutation.reset(); setAction(next) }
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (action && !mutation.isPending) mutation.mutate({ action, data: new FormData(event.currentTarget) })
  }
  return <>
    <PageHeading title="User accounts" description="Provision logins, assign roles, and manage account access."
      actions={<button className="button primary" onClick={() => open({ kind: 'create' })}><Plus size={18} />Add account</button>} />
    {accounts.isPending && <Loading label="Loading accounts" />}
    <Notice error={accounts.error} retry={() => void accounts.refetch()} />
    {accounts.data && <section className="panel">
      {accounts.data.content.length ? <>
        <div className="table-scroll"><table>
          <thead><tr><th>Login email</th><th>Role</th><th>Employee ID</th><th>Access</th><th>Actions</th></tr></thead>
          <tbody>{accounts.data.content.map((account) => <tr key={account.id}>
            <td><strong>{account.email}</strong>{account.mustChangePassword && <small className="cell-note">Password change required</small>}</td>
            <td>{roleLabel(account.role)}</td><td>{account.employeeId ?? '—'}</td>
            <td><StatusBadge status={account.enabled ? 'ENABLED' : 'DISABLED'} /></td>
            <td><div className="row-actions">
              <button type="button" className="button secondary icon-button" aria-label={'Edit ' + account.email} onClick={() => open({ kind: 'edit', account })}><Pencil size={16} /></button>
              <button type="button" className="button secondary icon-button" aria-label={'Reset password for ' + account.email} onClick={() => open({ kind: 'reset', account })}><KeyRound size={16} /></button>
            </div></td>
          </tr>)}</tbody>
        </table></div><Pagination data={accounts.data} change={setPage} />
      </> : <Empty title="No accounts found" />}
    </section>}
    {action && <Dialog title={{ create: 'Add account', edit: 'Edit account', reset: 'Reset password' }[action.kind]}
      close={() => { if (!mutation.isPending) setAction(null) }}>
      <form onSubmit={submit}>
        <Notice error={mutation.error} />
        {mutation.error instanceof ApiError && mutation.error.problem.code === 'STALE_VERSION' &&
          <button className="button secondary" type="button" onClick={() => { setAction(null); void accounts.refetch() }}>Reload accounts</button>}
        {action.kind === 'create' ? <Field id="email" label="Login email" error={mutation.error}><input id="email" name="email" type="email" maxLength={254} required /></Field>
          : <p>{action.account.email}</p>}
        {action.kind !== 'reset' && <Field id="role" label="Role" error={mutation.error}>
          <select id="role" name="role" defaultValue={action.kind === 'create' ? 'EMPLOYEE' : action.account.role}>
            {roles.map((role) => <option key={role} value={role}>{roleLabel(role)}</option>)}</select>
        </Field>}
        {action.kind === 'create' && <Field id="employeeId" label="Employee record ID (required for Employee role)" error={mutation.error}>
          <input id="employeeId" name="employeeId" type="number" min={1} step={1} aria-describedby="employee-id-help" />
          <small id="employee-id-help" className="muted">Find the record ID in the employee directory.</small>
        </Field>}
        {action.kind === 'edit' ? <label className="checkbox"><input name="enabled" type="checkbox" defaultChecked={action.account.enabled} />Allow sign-in</label>
          : <Field id="temporaryPassword" label="Temporary password" error={mutation.error}>
            <input id="temporaryPassword" name="temporaryPassword" type="password" minLength={12} maxLength={72} autoComplete="new-password" required />
          </Field>}
        {action.kind === 'reset' && <p className="muted">Resetting the password revokes active sessions and requires a password change at next sign-in.</p>}
        <div className="dialog-actions"><button type="button" className="button secondary" disabled={mutation.isPending} onClick={() => setAction(null)}>Cancel</button>
          <button className="button primary" disabled={mutation.isPending}>{mutation.isPending ? 'Saving…' : action.kind === 'reset' ? 'Set temporary password' : 'Save account'}</button></div>
      </form>
    </Dialog>}
  </>
}

const auditActions = ['LOGIN_SUCCEEDED', 'LOGIN_FAILED', 'LOGIN_THROTTLED', 'REFRESH_REPLAY', 'EMPLOYEE_CREATED', 'EMPLOYEE_UPDATED',
  'EMPLOYEE_STATUS_CHANGED', 'DEPARTMENT_CREATED', 'DEPARTMENT_UPDATED', 'DEPARTMENT_DELETED', 'USER_CREATED', 'USER_UPDATED',
  'USER_DISABLED', 'PASSWORD_CHANGED', 'PASSWORD_RESET']
const humanize = (value: string) => value.toLowerCase().replaceAll('_', ' ').replace(/^./, (initial) => initial.toUpperCase())

export function AuditPage() {
  const [params, setParams] = useSearchParams()
  const history = useQuery({ ...queries.audit(params.toString()), placeholderData: keepPreviousData })
  function change(key: string, value: string) {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value)
    else next.delete(key)
    if (key !== 'page') next.delete('page')
    setParams(next)
  }
  return <>
    <PageHeading title="Audit log" description="Review sign-in activity and administrative changes." />
    <section className="panel">
      <div className="toolbar">
        <select aria-label="Filter entity type" value={params.get('entityType') ?? ''} onChange={(event) => change('entityType', event.target.value)}>
          <option value="">All entity types</option>{['AUTH', 'EMPLOYEE', 'DEPARTMENT', 'USER'].map((type) => <option key={type} value={type}>{humanize(type)}</option>)}
        </select>
        <select aria-label="Filter action" value={params.get('action') ?? ''} onChange={(event) => change('action', event.target.value)}>
          <option value="">All actions</option>{auditActions.map((action) => <option key={action} value={action}>{humanize(action)}</option>)}
        </select>
      </div>
      {history.isPending && <Loading label="Loading audit history" />}
      <Notice error={history.error} retry={() => void history.refetch()} />
      {history.data && (history.data.content.length ? <>
        <div className="table-scroll"><table><thead><tr><th>Time (UTC)</th><th>Action</th><th>Entity</th><th>Actor ID</th><th>Summary</th><th>Request ID</th></tr></thead>
          <tbody>{history.data.content.map((event) => <tr key={event.id}><td>{timestamp(event.createdAt)}</td>
            <td><strong>{humanize(event.action)}</strong></td><td>{humanize(event.entityType)}{event.entityId ? ' #' + event.entityId : ''}</td>
            <td>{event.actorUserId ?? '—'}</td><td>{event.summary}</td><td><code>{event.requestId}</code></td></tr>)}</tbody>
        </table></div><Pagination data={history.data} change={(value) => change('page', String(value))} />
      </> : <Empty title="No matching audit records" />)}
    </section>
  </>
}
