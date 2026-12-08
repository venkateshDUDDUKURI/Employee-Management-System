import { useQuery } from '@tanstack/react-query'
import { Archive, ArrowUpRight, Building2, UserCheck, UserMinus, Users } from 'lucide-react'
import { Link } from 'react-router-dom'
import { queries } from '../api/queries'
import { Avatar, Empty, Loading, Notice, PageHeading, StatusBadge, dateLabel, personName } from '../components/ui'

export function DashboardPage() {
  const query = useQuery(queries.dashboard())
  const data = query.data
  const cards = data ? [
    { label: 'Total employees', value: data.totalEmployees, icon: Users, tone: 'blue' },
    { label: 'Active employees', value: data.activeEmployees, icon: UserCheck, tone: 'green' },
    { label: 'Inactive employees', value: data.inactiveEmployees, icon: UserMinus, tone: 'amber' },
    { label: 'Departments', value: data.totalDepartments, icon: Building2, tone: 'purple' },
  ] : []
  const maximum = Math.max(1, ...(data?.employeesByDepartment.map((item) => item.employeeCount) ?? []))
  return <>
    <PageHeading title="Overview" description="Track headcount, departments, and new hires." actions={<Link className="button secondary" to="/employees">Employee directory <ArrowUpRight size={17} /></Link>} />
    {query.isPending && <Loading label="Loading overview" />}
    <Notice error={query.error} retry={() => void query.refetch()} />
    {data && <>
      <div className="metrics">{cards.map(({ label, value, icon: Icon, tone }) => <article className="panel metric" key={label}>
        <span className={`metric-icon ${tone}`}><Icon size={20} /></span><span className="metric-value">{value.toLocaleString('en-IN')}</span><span className="metric-label">{label}</span>
      </article>)}</div>
      <div className="overview-grid">
        <section className="panel"><div className="section-title"><div><h2>Employees by department</h2><p>Active and inactive employees</p></div></div>
          {data.employeesByDepartment.length ? <div className="chart" role="list">{data.employeesByDepartment.map((item) =>
            <div className="chart-row" key={item.id} role="listitem">
              <div><span>{item.name}</span><strong>{item.employeeCount}</strong></div>
              <progress value={item.employeeCount} max={maximum} aria-label={item.name + ' headcount'} />
            </div>)}</div> : <Empty title="No departments yet" />}
        </section>
        <section className="panel"><div className="section-title"><div><h2>Recent hires</h2><p>Most recent start dates</p></div><Link className="text-link" to="/employees?sort=hireDate,desc">View all</Link></div>
          {data.recentHires.length ? <div className="table-scroll"><table><thead><tr><th>Employee</th><th>Hire date</th><th>Status</th></tr></thead>
            <tbody>{data.recentHires.map((person) => <tr key={person.id}>
              <td><Link className="person-cell" to={'/employees/' + person.id}><Avatar first={person.firstName} last={person.lastName} />
                <span>{personName(person)}<small>{person.department.name}</small></span></Link></td>
              <td>{dateLabel(person.hireDate)}</td><td><StatusBadge status={person.status} /></td>
            </tr>)}</tbody>
          </table></div> : <Empty title="No recent hires" />}
        </section>
      </div>
      {data.archivedEmployees !== undefined && <Link to="/employees?status=ARCHIVED" className="archive-link"><Archive size={17} />
        {data.archivedEmployees} archived {data.archivedEmployees === 1 ? 'employee' : 'employees'}<ArrowUpRight size={15} /></Link>}
    </>}
  </>
}
