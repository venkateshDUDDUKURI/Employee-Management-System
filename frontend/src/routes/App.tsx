import { Navigate, Outlet, Route, Routes, useLocation } from 'react-router-dom'
import { useAuth } from '../auth/AuthProvider'
import { Layout, MissingPage } from '../components/Layout'
import { Loading } from '../components/ui'
import { AccountsPage, AuditPage } from '../features/administration'
import { DashboardPage } from '../features/dashboard'
import { DepartmentsPage } from '../features/departments'
import { EmployeeDetailPage, EmployeeFormPage, EmployeesPage } from '../features/employees'
import { ChangePasswordPage, LoginPage } from '../pages/AuthPages'
import type { Role } from '../types/models'

function SignedIn() {
  const { user, loading } = useAuth()
  const location = useLocation()
  if (loading) return <Loading label="Restoring session" />
  if (!user) return <Navigate to="/login" replace />
  if (user.mustChangePassword && location.pathname !== '/change-password') return <Navigate to="/change-password" replace />
  return <Layout />
}

function RequireRole({ allowed }: { allowed: Role[] }) {
  const { user } = useAuth()
  return user && allowed.includes(user.role) ? <Outlet /> : <Navigate to="/403" replace />
}

function Home() {
  const { user } = useAuth()
  return <Navigate to={user?.role === 'EMPLOYEE' ? '/profile' : '/dashboard'} replace />
}

export function App() {
  return <Routes>
    <Route path="/login" element={<LoginPage />} />
    <Route element={<SignedIn />}>
      <Route index element={<Home />} />
      <Route element={<RequireRole allowed={['ADMIN', 'HR']} />}>
        <Route path="/dashboard" element={<DashboardPage />} />
        <Route path="/employees" element={<EmployeesPage />} />
        <Route path="/employees/new" element={<EmployeeFormPage />} />
        <Route path="/employees/:id" element={<EmployeeDetailPage key="detail" />} />
        <Route path="/employees/:id/edit" element={<EmployeeFormPage />} />
      </Route>
      <Route element={<RequireRole allowed={['ADMIN']} />}>
        <Route path="/accounts" element={<AccountsPage />} />
        <Route path="/audit" element={<AuditPage />} />
      </Route>
      <Route path="/departments" element={<DepartmentsPage />} />
      <Route path="/profile" element={<EmployeeDetailPage key="profile" profile />} />
      <Route path="/change-password" element={<ChangePasswordPage />} />
      <Route path="/403" element={<MissingPage forbidden />} />
      <Route path="*" element={<MissingPage />} />
    </Route>
  </Routes>
}
