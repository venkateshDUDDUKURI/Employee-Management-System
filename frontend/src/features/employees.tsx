import { useEffect, useState, type FormEvent } from 'react'
import { keepPreviousData, useMutation, useQuery } from '@tanstack/react-query'
import { Archive, ArrowDownUp, ArrowRight, Plus, Search } from 'lucide-react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { api, ApiError, json } from '../api/client'
import { queries, useInvalidateManagement } from '../api/queries'
import { useAuth } from '../auth/AuthProvider'
import { Avatar, Dialog, Empty, Field, Loading, Notice, PageHeading, Pagination, StatusBadge, dateLabel, personName, timestamp } from '../components/ui'
import type { EmployeeDetail, EmployeeFields, EmploymentStatus } from '../types/models'

export function EmployeesPage() {
  const { user } = useAuth()
  const [parameters, setParameters] = useSearchParams()
  const search = parameters.get('search') ?? ''
  const [draft, setDraft] = useState(search)
  const sort = parameters.get('sort') ?? 'lastName,asc'
  useEffect(() => { setDraft(search) }, [search])
  useEffect(() => {
    if (draft.trim() === search) return
    const timer = setTimeout(() => setParameters((current) => {
      const next = new URLSearchParams(current)
      if (draft.trim()) next.set('search', draft.trim())
      else next.delete('search')
      next.delete('page')
      return next
    }, { replace: true }), 300)
    return () => clearTimeout(timer)
  }, [draft, search, setParameters])

  const change = (key: string, value: string) => {
    const next = new URLSearchParams(parameters)
    if (value) next.set(key, value)
    else next.delete(key)
    if (key !== 'page') next.delete('page')
    setParameters(next)
  }
  const departments = useQuery(queries.departments())
  const records = useQuery({ ...queries.employees(parameters.toString()), placeholderData: keepPreviousData })
  const sortable = (label: string, property: string) => <th scope="col" aria-sort={sort.startsWith(property + ',') ? (sort.endsWith(',asc') ? 'ascending' : 'descending') : undefined}>
    <button className="sort-button" type="button" onClick={() => change('sort', property + (sort === property + ',asc' ? ',desc' : ',asc'))}>{label}<ArrowDownUp size={13} /></button>
  </th>
  useEffect(() => {
    const page = records.data
    if (!records.isPlaceholderData && page && page.page > 0 && page.page >= page.totalPages) {
      setParameters((current) => {
        const next = new URLSearchParams(current)
        next.set('page', String(Math.max(0, page.totalPages - 1)))
        return next
      }, { replace: true })
    }
  }, [records.data, records.isPlaceholderData, setParameters])
  return <>
    <PageHeading title="Employees" description="Search the directory and manage employee records."
      actions={<Link className="button primary" to="/employees/new"><Plus size={18} />Add employee</Link>} />
    <section className="panel">
      <div className="toolbar">
        <label className="search-control"><Search size={18} /><input type="search" aria-label="Search employees" placeholder="Search name, email, code, or job title"
          maxLength={150} value={draft} onChange={(event) => setDraft(event.target.value)} /></label>
        <select aria-label="Filter department" value={parameters.get('departmentId') ?? ''} onChange={(event) => change('departmentId', event.target.value)}>
          <option value="">All departments</option>{departments.data?.map((department) => <option key={department.id} value={department.id}>{department.name}</option>)}
        </select>
        <select aria-label="Filter status" value={parameters.get('status') ?? ''} onChange={(event) => change('status', event.target.value)}>
          <option value="">All current statuses</option><option value="ACTIVE">Active</option><option value="INACTIVE">Inactive</option>
          {user?.role === 'ADMIN' && <option value="ARCHIVED">Archived</option>}
        </select>
      </div>
      <Notice error={departments.error} retry={() => void departments.refetch()} />
      <Notice error={records.error} retry={() => void records.refetch()} />
      {records.isPending && <Loading label="Loading employees" />}
      {records.data && (records.data.content.length ? <>
        <div className="table-scroll" aria-busy={records.isFetching}><table>
          <thead><tr>{sortable('Employee', 'lastName')}{sortable('Job title', 'jobTitle')}<th>Department</th>{sortable('Hire date', 'hireDate')}{sortable('Status', 'status')}<th><span className="sr-only">Actions</span></th></tr></thead>
          <tbody>{records.data.content.map((person) => <tr key={person.id}>
            <td><Link className="person-cell" to={'/employees/' + person.id}><Avatar first={person.firstName} last={person.lastName} />
              <span>{personName(person)}<small>{person.employeeCode} · {person.email}</small></span></Link></td>
            <td>{person.jobTitle}</td><td>{person.department.name}</td><td>{dateLabel(person.hireDate)}</td><td><StatusBadge status={person.status} /></td>
            <td><Link className="text-link" aria-label={'View ' + personName(person)} to={'/employees/' + person.id}><ArrowRight size={17} /></Link></td>
          </tr>)}</tbody>
        </table></div>
        <Pagination data={records.data} change={(page) => change('page', String(page))} />
      </> : <Empty title="No employees found">Adjust the search or filters to see more results.</Empty>)}
    </section>
  </>
}

function EmployeeFacts({ person, loginEmail }: { person: EmployeeDetail; loginEmail?: string }) {
  const facts = [
    ['Employee code', person.employeeCode], ['Record ID', String(person.id)], ['Contact email', person.email],
    ...(loginEmail ? [['Login email', loginEmail]] : []),
    ['Phone', person.phone ?? 'Not provided'], ['Department', person.department.name],
    ['Hire date', dateLabel(person.hireDate)],
    ['Salary', new Intl.NumberFormat('en-IN', { style: 'currency', currency: person.currency }).format(person.salary)],
    ['Record created (UTC)', timestamp(person.createdAt)], ['Last updated (UTC)', timestamp(person.updatedAt)],
  ]
  return <article className="panel detail-panel"><div className="detail-header"><Avatar first={person.firstName} last={person.lastName} />
    <div><h2>{personName(person)}</h2><p>{person.jobTitle}</p></div><StatusBadge status={person.status} /></div>
    <dl className="facts">{facts.map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}</dl>
  </article>
}

export function EmployeeDetailPage({ profile = false }: { profile?: boolean }) {
  const { id = 'me' } = useParams()
  const { user } = useAuth()
  const employee = useQuery(queries.employee(profile ? 'me' : id))
  const invalidate = useInvalidateManagement()
  const [target, setTarget] = useState<EmploymentStatus | null>(null)
  const mutation = useMutation({
    mutationFn: ({ status, version }: { status: EmploymentStatus; version: number }) => status === 'ARCHIVED'
      ? api<EmployeeDetail | void>(`/employees/${id}?version=${version}`, { method: 'DELETE' })
      : api<EmployeeDetail | void>(`/employees/${id}/status`, json('PATCH', { status, version })),
    onSuccess: async () => { setTarget(null); await invalidate() },
  })
  const person = employee.data
  const targets: { label: string; status: EmploymentStatus }[] = []
  if (!profile && person) {
    if (person.status === 'ARCHIVED' && user?.role === 'ADMIN') {
      targets.push({ label: 'Reactivate', status: 'ACTIVE' }, { label: 'Restore as inactive', status: 'INACTIVE' })
    } else if (person.status !== 'ARCHIVED') {
      targets.push({ label: person.status === 'ACTIVE' ? 'Mark inactive' : 'Mark active', status: person.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE' })
      if (user?.role === 'ADMIN') targets.push({ label: 'Archive', status: 'ARCHIVED' })
    }
  }
  return <>
    <PageHeading title={profile ? 'My profile' : 'Employee details'} back={profile ? undefined : { to: '/employees', label: 'Employees' }} actions={person && !profile && <>
      {person.status !== 'ARCHIVED' && <Link className="button primary" to={`/employees/${id}/edit`}>Edit employee</Link>}
      {targets.map(({ label, status }) => <button type="button" key={status} className={`button ${status === 'ARCHIVED' ? 'danger-outline' : 'secondary'}`}
        onClick={() => { mutation.reset(); setTarget(status) }}>{status === 'ARCHIVED' && <Archive size={17} />}{label}</button>)}
    </>} />
    {employee.isPending && <Loading label="Loading profile" />}
    {profile && employee.error instanceof ApiError && employee.error.status === 404
      ? <section className="panel"><Empty title="No linked employee profile">This account signs in as {user?.email}.</Empty></section>
      : <Notice error={employee.error} retry={() => void employee.refetch()} />}
    {person && <EmployeeFacts person={person} loginEmail={profile ? user?.email : undefined} />}
    {person && target && <Dialog title={target === 'ARCHIVED' ? 'Archive employee' : 'Change employment status'} close={() => { if (!mutation.isPending) setTarget(null) }}>
      <p>{target === 'ARCHIVED' ? `Archive ${personName(person)} and disable any linked login?` : `Set ${personName(person)} to ${target.toLowerCase()}?`}</p>
      <Notice error={mutation.error} retry={mutation.error instanceof ApiError && mutation.error.status === 409
        ? () => { setTarget(null); void employee.refetch() } : undefined} />
      <div className="dialog-actions"><button className="button secondary" type="button" disabled={mutation.isPending} onClick={() => setTarget(null)}>Cancel</button>
        <button className={`button ${target === 'ARCHIVED' ? 'danger' : 'primary'}`} disabled={mutation.isPending} type="button"
          onClick={() => mutation.mutate({ status: target, version: person.version })}>{mutation.isPending ? 'Saving…' : target === 'ARCHIVED' ? 'Archive employee' : 'Confirm change'}</button>
      </div>
    </Dialog>}
  </>
}

function Editor({ person, reload }: { person?: EmployeeDetail; reload?: () => void }) {
  const navigate = useNavigate()
  const departments = useQuery(queries.departments())
  const [departmentId, setDepartmentId] = useState(String(person?.department.id ?? ''))
  const invalidate = useInvalidateManagement()
  const mutation = useMutation({
    mutationFn: (fields: EmployeeFields & { status: EmploymentStatus }) => {
      const { status, ...common } = fields
      return person ? api<EmployeeDetail>('/employees/' + person.id, json('PUT', { ...common, version: person.version }))
        : api<EmployeeDetail>('/employees', json('POST', { ...common, status }))
    },
    onSuccess: async (saved) => { await invalidate(); navigate('/employees/' + saved.id) },
  })
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (mutation.isPending) return
    const data = new FormData(event.currentTarget)
    const get = (field: string) => String(data.get(field) ?? '').trim()
    mutation.mutate({
      firstName: get('firstName'), lastName: get('lastName'), email: get('email'), phone: get('phone') || null,
      jobTitle: get('jobTitle'), departmentId: Number(get('departmentId')), hireDate: get('hireDate'),
      salary: Number(get('salary')), status: (get('status') || 'ACTIVE') as EmploymentStatus,
    })
  }
  const error = mutation.error
  const textFields = [
    { id: 'firstName', label: 'First name', value: person?.firstName, limit: 80, type: 'text', required: true },
    { id: 'lastName', label: 'Last name', value: person?.lastName, limit: 80, type: 'text', required: true },
    { id: 'email', label: 'Contact email', value: person?.email, limit: 254, type: 'email', required: true },
    { id: 'phone', label: 'Phone (optional)', value: person?.phone ?? undefined, limit: 30, type: 'tel', required: false },
    { id: 'jobTitle', label: 'Job title', value: person?.jobTitle, limit: 100, type: 'text', required: true },
  ]
  return <form className="panel form-panel" onSubmit={submit}>
    <Notice error={departments.error} retry={() => void departments.refetch()} />
    <Notice error={error} />
    {error instanceof ApiError && error.status === 409 && reload && <button type="button" className="button secondary" onClick={() => { mutation.reset(); reload() }}>Reload employee</button>}
    {departments.isPending && <Loading label="Loading departments" />}
    {departments.data?.length === 0 && <p className="muted">Create a department before adding employees.</p>}
    <div className="form-grid">
      {textFields.map(({ id, label, value, limit, type, required }) => <Field key={id} id={id} label={label} error={error}>
        <input id={id} name={id} defaultValue={value} maxLength={limit} type={type} required={required} /></Field>)}
      <Field id="departmentId" label="Department" error={error}><select id="departmentId" name="departmentId" required value={departmentId} onChange={(event) => setDepartmentId(event.target.value)}>
        <option value="">Select department</option>{departments.data?.map((department) => <option key={department.id} value={department.id}>{department.name}</option>)}
      </select></Field>
      <Field id="hireDate" label="Hire date" error={error}><input id="hireDate" name="hireDate" type="date" required
        max={new Date().toISOString().slice(0, 10)} defaultValue={person?.hireDate} /></Field>
      <Field id="salary" label="Salary (INR)" error={error}><input id="salary" name="salary" type="number" min="0" step="0.01"
        max="9999999999.99" required defaultValue={person?.salary} /></Field>
      {!person && <Field id="status" label="Employment status" error={error}><select id="status" name="status"><option value="ACTIVE">Active</option><option value="INACTIVE">Inactive</option></select></Field>}
    </div>
    <div className="form-actions"><Link className="button secondary" to={person ? '/employees/' + person.id : '/employees'}>Cancel</Link>
      <button className="button primary" disabled={mutation.isPending || !departments.data?.length}>{mutation.isPending ? 'Saving…' : 'Save employee'}</button></div>
  </form>
}

export function EmployeeFormPage() {
  const { id } = useParams()
  const employee = useQuery({ ...queries.employee(id ?? ''), enabled: !!id })
  const [revision, setRevision] = useState(0)
  return <>
    <PageHeading title={id ? 'Edit employee' : 'Add employee'} back={{ to: id ? '/employees/' + id : '/employees', label: id ? 'Employee details' : 'Employees' }} />
    {id && employee.isPending && <Loading label="Loading employee" />}
    <Notice error={employee.error} retry={() => void employee.refetch()} />
    {employee.data?.status === 'ARCHIVED' ? <Notice error={new Error('Restore this employee before editing the record.')} />
      : (!id || employee.data) && <Editor key={`${employee.data?.id ?? 'new'}-${revision}`} person={employee.data} reload={() => void employee.refetch().then((result) => {
        if (result.isSuccess) setRevision((value) => value + 1)
      })} />}
  </>
}
