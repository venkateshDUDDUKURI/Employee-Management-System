import { useState, type FormEvent } from 'react'
import { useMutation, useQuery } from '@tanstack/react-query'
import { Building2, Pencil, Plus, Trash2 } from 'lucide-react'
import { ApiError, api, json } from '../api/client'
import { queries, useInvalidateManagement } from '../api/queries'
import { useAuth } from '../auth/AuthProvider'
import { Dialog, Empty, Field, Loading, Notice, PageHeading, dateLabel } from '../components/ui'
import type { Department } from '../types/models'

type Action = { type: 'create' } | { type: 'edit' | 'delete'; department: Department }

export function DepartmentsPage() {
  const { user } = useAuth()
  const departments = useQuery(queries.departments())
  const invalidate = useInvalidateManagement()
  const [action, setAction] = useState<Action | null>(null)
  const mutation = useMutation({
    mutationFn: ({ action, fields }: { action: Action; fields: { name: string; description: string } }) => {
      if (action.type === 'create') return api<Department | void>('/departments', json('POST', fields))
      const path = '/departments/' + action.department.id
      const version = action.department.version
      return action.type === 'edit' ? api<Department | void>(path, json('PUT', { ...fields, version }))
        : api<Department | void>(path + '?version=' + version, { method: 'DELETE' })
    },
    onSuccess: async () => { setAction(null); await invalidate() },
  })
  function open(next: Action) { mutation.reset(); setAction(next) }
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!action || mutation.isPending) return
    const form = new FormData(event.currentTarget)
    mutation.mutate({ action, fields: { name: String(form.get('name') ?? '').trim(), description: String(form.get('description') ?? '').trim() } })
  }
  return <>
    <PageHeading title="Departments" description="View your organization’s teams and their responsibilities."
      actions={user?.role === 'ADMIN' && <button className="button primary" type="button" onClick={() => open({ type: 'create' })}><Plus size={18} />Add department</button>} />
    {departments.isPending && <Loading label="Loading departments" />}
    <Notice error={departments.error} retry={() => void departments.refetch()} />
    {departments.data && <section className="panel">
      {departments.data.length ? <div className="table-scroll"><table>
        <thead><tr><th>Department</th><th>Description</th><th>Updated</th>{user?.role === 'ADMIN' && <th>Actions</th>}</tr></thead>
        <tbody>{departments.data.map((department) => <tr key={department.id}>
          <td><strong className="inline-icon"><Building2 size={17} />{department.name}</strong></td>
          <td>{department.description ?? '—'}</td><td>{dateLabel(department.updatedAt)}</td>
          {user?.role === 'ADMIN' && <td><div className="row-actions">
            <button className="button secondary icon-button" type="button" aria-label={'Edit ' + department.name} onClick={() => open({ type: 'edit', department })}><Pencil size={16} /></button>
            <button className="button danger-outline icon-button" type="button" aria-label={'Delete ' + department.name} onClick={() => open({ type: 'delete', department })}><Trash2 size={16} /></button>
          </div></td>}
        </tr>)}</tbody>
      </table></div> : <Empty title="No departments yet" />}
    </section>}
    {action && <Dialog title={action.type === 'create' ? 'Add department' : action.type === 'edit' ? 'Edit department' : 'Delete department'}
      close={() => { if (!mutation.isPending) setAction(null) }}>
      <form onSubmit={submit}>
        <Notice error={mutation.error} />
        {mutation.error instanceof ApiError && mutation.error.problem.code === 'STALE_VERSION' &&
          <button className="button secondary" type="button" onClick={() => { setAction(null); void departments.refetch() }}>Reload departments</button>}
        {action.type === 'delete' ? <p>Delete {action.department.name}? Departments with assigned employees cannot be deleted.</p> : <>
          <Field id="name" label="Department name" error={mutation.error}><input id="name" name="name" required maxLength={100} defaultValue={action.type === 'edit' ? action.department.name : undefined} /></Field>
          <Field id="description" label="Description (optional)" error={mutation.error}><textarea id="description" name="description" rows={4} maxLength={500}
            defaultValue={action.type === 'edit' ? action.department.description ?? '' : ''} /></Field>
        </>}
        <div className="dialog-actions"><button className="button secondary" type="button" disabled={mutation.isPending} onClick={() => setAction(null)}>Cancel</button>
          <button className={`button ${action.type === 'delete' ? 'danger' : 'primary'}`} disabled={mutation.isPending}>
            {mutation.isPending ? 'Saving…' : action.type === 'delete' ? 'Delete department' : 'Save department'}</button>
        </div>
      </form>
    </Dialog>}
  </>
}
