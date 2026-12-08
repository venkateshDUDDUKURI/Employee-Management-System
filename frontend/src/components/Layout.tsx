import { useEffect, useRef, useState } from 'react'
import { Archive, Building2, ChevronRight, CircleUserRound, ClipboardList, KeyRound, LayoutGrid, LogOut, Menu, ShieldCheck, Users, X } from 'lucide-react'
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom'
import { signOut } from '../api/client'
import { useAuth } from '../auth/AuthProvider'
import type { Role } from '../types/models'
import { Avatar } from './ui'

const managers = ['ADMIN', 'HR'] as const
const navigation = [
  { path: '/dashboard', label: 'Overview', icon: LayoutGrid, roles: managers },
  { path: '/employees', label: 'Employees', icon: Users, roles: managers },
  { path: '/departments', label: 'Departments', icon: Building2, roles: ['ADMIN', 'HR', 'EMPLOYEE'] },
  { path: '/accounts', label: 'User accounts', icon: ShieldCheck, roles: ['ADMIN'] },
  { path: '/audit', label: 'Audit log', icon: ClipboardList, roles: ['ADMIN'] },
  { path: '/profile', label: 'My profile', icon: CircleUserRound, roles: ['ADMIN', 'HR', 'EMPLOYEE'] },
]

export function roleLabel(role: Role) {
  return { ADMIN: 'Administrator', HR: 'Human resources', EMPLOYEE: 'Employee' }[role]
}

export function Brand() {
  return <div className="brand"><span className="brand-icon"><Building2 size={21} /></span>
    <span>PeopleDesk<small>EMPLOYEE MANAGEMENT</small></span></div>
}

export function Layout() {
  const { user } = useAuth()
  const location = useLocation()
  const [menuPath, setMenuPath] = useState<string | null>(null)
  const open = menuPath === location.pathname
  const mobileMenu = useRef<HTMLDialogElement>(null)
  const menuButton = useRef<HTMLButtonElement>(null)
  const main = useRef<HTMLElement>(null)
  useEffect(() => {
    const dialog = mobileMenu.current
    if (open && !dialog?.open) dialog?.showModal()
    if (!open && dialog?.open) dialog.close()
  }, [open])
  useEffect(() => { main.current?.focus() }, [location.pathname])
  if (!user) return null
  const links = navigation.filter((link) => (link.roles as readonly string[]).includes(user.role))
  const title = navigation.find((link) => location.pathname.startsWith(link.path))?.label ?? 'Account settings'
  const localName = user.email.split('@')[0]
  const close = () => { setMenuPath(null); menuButton.current?.focus() }
  const sidebar = (mobile: boolean) => <>
    <div className="sidebar-brand"><Brand />{mobile && <button type="button" className="button icon-button mobile-close" aria-label="Close navigation" onClick={close}><X size={21} /></button>}</div>
    <nav aria-label={mobile ? 'Mobile navigation' : 'Main navigation'} className="side-nav">
      {links.map(({ path, label, icon: Icon }) => <NavLink key={path} to={path} onClick={mobile ? close : undefined}><Icon size={19} />{label}</NavLink>)}
    </nav>
    <div className="side-footer">
      <Link to="/change-password" onClick={mobile ? close : undefined}><KeyRound size={18} />Change password</Link>
      <button type="button" onClick={() => void signOut().catch(() => undefined)}><LogOut size={18} />Sign out</button>
    </div>
  </>
  return <div className="app-shell">
    <a className="skip-link" href="#main">Skip to content</a>
    <aside className="sidebar">{sidebar(false)}</aside>
    <dialog className="mobile-drawer" ref={mobileMenu} aria-label="Navigation menu" onCancel={(event) => { event.preventDefault(); close() }}>
      {open && sidebar(true)}
    </dialog>
    <div className="workspace">
      <div className="topbar">
        <div className="breadcrumbs"><button ref={menuButton} className="button secondary icon-button menu-toggle" type="button"
          aria-label="Open navigation" aria-expanded={open} onClick={() => setMenuPath(location.pathname)}><Menu size={21} /></button>
          <span>Workspace</span><ChevronRight size={14} /><strong>{title}</strong></div>
        <div className="top-user"><Avatar first={localName} /><span>{user.email}<small>{roleLabel(user.role)}</small></span></div>
      </div>
      <main id="main" tabIndex={-1} ref={main}><Outlet /></main>
    </div>
  </div>
}

export function MissingPage({ forbidden = false }: { forbidden?: boolean }) {
  const { user } = useAuth()
  return <section className="panel route-message"><Archive size={32} /><p className="label">{forbidden ? '403' : '404'}</p>
    <h1>{forbidden ? 'Access restricted' : 'Page not found'}</h1>
    <p>{forbidden ? 'Your role does not have access to this page.' : 'Check the address or return to your workspace.'}</p>
    <Link className="button primary" to={user?.role === 'EMPLOYEE' ? '/profile' : '/dashboard'}>Return to workspace</Link>
  </section>
}
