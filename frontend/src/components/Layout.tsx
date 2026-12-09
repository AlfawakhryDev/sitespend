import { NavLink, Outlet } from 'react-router-dom'
import { roleName } from '../lib/format'
import { useSession } from '../lib/session'

export function Layout({ pendingCount }: { pendingCount: number }) {
  const { session, signOut } = useSession()
  const user = session!.user
  const reviewer = user.role !== 'SITE_MANAGER'
  return (
    <div className="shell">
      <aside className="sidebar">
        <div className="brand"><span className="brand-mark" aria-hidden />SiteSpend</div>
        <div className="company">
          <strong>{user.companyName}</strong>
          {user.fullName}, {roleName[user.role]}
        </div>
        <nav className="nav" aria-label="Main">
          <NavLink to="/" end>Overview</NavLink>
          <NavLink to="/projects">Projects</NavLink>
          <NavLink to="/expenses">Expenses</NavLink>
          {reviewer && (
            <NavLink to="/approvals">
              Approvals {pendingCount > 0 && <span className="badge">{pendingCount}</span>}
            </NavLink>
          )}
          <NavLink to="/ask">Ask</NavLink>
          <NavLink to="/team">Team</NavLink>
        </nav>
        <div className="sidebar-foot">
          {user.demoCompany && <span>You're in the shared demo company.</span>}
          <button className="ghost" onClick={signOut}>Sign out</button>
        </div>
      </aside>
      <main className="main">
        <Outlet />
      </main>
    </div>
  )
}
