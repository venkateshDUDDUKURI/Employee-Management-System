export type Role = 'ADMIN' | 'HR' | 'EMPLOYEE'
export type EmploymentStatus = 'ACTIVE' | 'INACTIVE' | 'ARCHIVED'

export interface Identity {
  id: number
  email: string
  role: Role
  employeeId: number | null
  mustChangePassword: boolean
}

export interface Access {
  accessToken: string
  expiresIn: number
  user: Identity
}

export interface Envelope<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface DepartmentRef { id: number; name: string }
export interface Department extends DepartmentRef {
  description: string | null
  createdAt: string
  updatedAt: string
  version: number
}

export interface EmployeeSummary {
  id: number
  employeeCode: string
  firstName: string
  lastName: string
  email: string
  jobTitle: string
  department: DepartmentRef
  hireDate: string
  status: EmploymentStatus
  version: number
}

export interface EmployeeDetail extends EmployeeSummary {
  phone: string | null
  salary: number
  currency: 'INR'
  createdAt: string
  updatedAt: string
}

export interface EmployeeFields {
  firstName: string
  lastName: string
  email: string
  phone: string | null
  jobTitle: string
  departmentId: number
  hireDate: string
  salary: number
}

export interface DashboardSummary {
  totalEmployees: number
  activeEmployees: number
  inactiveEmployees: number
  archivedEmployees?: number
  totalDepartments: number
  employeesByDepartment: (DepartmentRef & { employeeCount: number })[]
  recentHires: EmployeeSummary[]
}

export interface Account extends Identity {
  enabled: boolean
  version: number
}

export interface AuditEvent {
  id: number
  actorUserId: number | null
  action: string
  entityType: string
  entityId: number | null
  summary: string
  requestId: string
  createdAt: string
}

export interface Problem {
  title?: string
  detail?: string
  code?: string
  requestId?: string
  fieldErrors?: { field: string; message: string }[]
}
