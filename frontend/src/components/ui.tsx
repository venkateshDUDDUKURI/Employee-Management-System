import { useEffect, useRef, type ReactNode } from 'react'
import { AlertCircle, ArrowLeft, ChevronLeft, ChevronRight, Inbox } from 'lucide-react'
import { Link } from 'react-router-dom'
import { ApiError } from '../api/client'
import type { Envelope } from '../types/models'

export function PageHeading({ title, description, actions, back }: {
  title: string; description?: string; actions?: ReactNode; back?: { to: string; label: string }
}) {
  return <header className="page-heading">
    <div>
      {back && <Link className="back-link" to={back.to}><ArrowLeft size={16} />{back.label}</Link>}
      <h1>{title}</h1>{description && <p>{description}</p>}
    </div>
    {actions && <div className="heading-actions">{actions}</div>}
  </header>
}

export function Notice({ error, retry }: { error: unknown; retry?: () => void }) {
  if (!error) return null
  const message = error instanceof Error ? error.message : 'An unexpected error occurred.'
  return <div className="notice" role="alert">
    <AlertCircle size={19} /><div>{message}
      {error instanceof ApiError && error.problem.requestId && <small>Request ID {error.problem.requestId}</small>}
    </div>
    {retry && <button className="button secondary small" type="button" onClick={retry}>Try again</button>}
  </div>
}

export function Loading({ label = 'Loading' }: { label?: string }) {
  return <div className="loading" role="status"><span className="spinner" aria-hidden="true" />{label}…</div>
}

export function Empty({ title, children }: { title: string; children?: ReactNode }) {
  return <div className="empty"><Inbox size={27} /><strong>{title}</strong>{children && <p>{children}</p>}</div>
}

export function StatusBadge({ status }: { status: string }) {
  return <span className={`badge ${status.toLowerCase()}`}>{status.charAt(0) + status.slice(1).toLowerCase()}</span>
}

export function Pagination({ data, change }: { data: Envelope<unknown>; change: (page: number) => void }) {
  if (data.totalElements === 0) return null
  return <nav className="pagination" aria-label="Pagination">
    <span>{data.page * data.size + 1}–{Math.min(data.page * data.size + data.content.length, data.totalElements)} of {data.totalElements}</span>
    <div><button className="button secondary icon-button" type="button" aria-label="Previous page"
      disabled={data.page === 0} onClick={() => change(data.page - 1)}><ChevronLeft size={17} /></button>
      <span>Page {data.page + 1} of {data.totalPages}</span>
      <button className="button secondary icon-button" type="button" aria-label="Next page"
        disabled={data.page + 1 >= data.totalPages} onClick={() => change(data.page + 1)}><ChevronRight size={17} /></button></div>
  </nav>
}

export function Dialog({ title, close, children }: { title: string; close: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null)
  const opener = useRef<HTMLElement | null>(null)
  useEffect(() => {
    const dialog = ref.current
    opener.current = document.activeElement as HTMLElement | null
    if (dialog && !dialog.open) dialog.showModal()
    return () => { dialog?.close(); opener.current?.focus() }
  }, [])
  return <dialog ref={ref} aria-labelledby="dialog-title" onCancel={(event) => { event.preventDefault(); close() }}>
    <h2 id="dialog-title">{title}</h2>{children}
  </dialog>
}

export function Field({ label, id, children, error }: { label: string; id: string; children: ReactNode; error?: unknown }) {
  const message = error instanceof ApiError ? error.problem.fieldErrors?.find((field) => field.field === id)?.message : undefined
  return <div className="field"><label htmlFor={id}>{label}</label>{children}
    {message && <small className="field-error" role="alert">{message}</small>}</div>
}

export function Avatar({ first, last = '' }: { first: string; last?: string }) {
  return <span className="avatar" aria-hidden="true">{(first[0] ?? '?').toUpperCase() + (last[0] ?? '').toUpperCase()}</span>
}

export function dateLabel(value: string) {
  const date = value.length === 10 ? new Date(value + 'T00:00:00Z') : new Date(value)
  return new Intl.DateTimeFormat('en-IN', { dateStyle: 'medium', timeZone: 'UTC' }).format(date)
}

export function timestamp(value: string) {
  return new Intl.DateTimeFormat('en-IN', { dateStyle: 'medium', timeStyle: 'short', timeZone: 'UTC' }).format(new Date(value))
}

export function personName(person: { firstName: string; lastName: string }) {
  return `${person.firstName} ${person.lastName}`
}
