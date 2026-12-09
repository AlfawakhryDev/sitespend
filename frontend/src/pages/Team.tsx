import { useState, type FormEvent } from 'react'
import { api } from '../lib/api'
import { roleName, shortDate } from '../lib/format'
import { useLoad, useSession } from '../lib/session'
import type { CreatedInvite, Role } from '../lib/types'

export function Team() {
  const { session, token } = useSession()
  const isOwner = session!.user.role === 'OWNER'
  const { data, error, reload } = useLoad(api.team)
  const [email, setEmail] = useState('')
  const [role, setRole] = useState<Role>('SITE_MANAGER')
  const [created, setCreated] = useState<CreatedInvite | null>(null)
  const [formError, setFormError] = useState<string | null>(null)
  const [copied, setCopied] = useState(false)

  const link = created ? `${window.location.origin}/invite?token=${created.token}` : ''

  async function invite(e: FormEvent) {
    e.preventDefault()
    setFormError(null); setCopied(false)
    try {
      setCreated(await api.invite(token, email, role))
      setEmail('')
      reload()
    } catch (err) { setFormError(err instanceof Error ? err.message : 'Could not create the invite') }
  }

  async function copy() {
    try { await navigator.clipboard.writeText(link); setCopied(true) } catch { setCopied(false) }
  }

  return (
    <>
      <div className="page-head"><div><h1>Team</h1><p>{session!.user.companyName}</p></div></div>
      {error && <p className="error">{error}</p>}
      {isOwner && (
        <form className="panel" onSubmit={invite}>
          <div className="panel-head"><h2>Invite a teammate</h2></div>
          <div className="row">
            <input type="email" style={{ flex: 2, minWidth: 220 }} placeholder="name@company.com" value={email} onChange={(e) => setEmail(e.target.value)} required aria-label="Email" />
            <select style={{ flex: 1, minWidth: 160 }} value={role} onChange={(e) => setRole(e.target.value as Role)} aria-label="Role">
              <option value="SITE_MANAGER">Site manager: logs spend</option>
              <option value="FINANCE">Finance: approves spend</option>
            </select>
            <button type="submit" className="primary">Create invite link</button>
          </div>
          {formError && <p className="error" style={{ marginTop: 10 }}>{formError}</p>}
          {created && (
            <div className="demo" style={{ marginTop: 14 }}>
              <p>Send this link to <strong>{created.email}</strong>. It works once and expires on {shortDate(created.expiresAt)}. You won't see it again.</p>
              <div className="row" style={{ marginTop: 8 }}>
                <input readOnly value={link} style={{ flex: 1 }} onFocus={(e) => e.target.select()} aria-label="Invite link" />
                <button type="button" className="secondary" onClick={copy}>{copied ? 'Copied' : 'Copy link'}</button>
              </div>
            </div>
          )}
        </form>
      )}
      {data && (
        <section className="panel">
          <div className="panel-head"><h2>Members</h2></div>
          <table>
            <tbody>
              {data.members.map((m) => (
                <tr key={m.id}><td><strong>{m.fullName}</strong><div className="small muted">{m.email}</div></td><td className="num">{roleName[m.role]}</td></tr>
              ))}
            </tbody>
          </table>
          {data.invites.length > 0 && (
            <>
              <h3 style={{ margin: '18px 0 8px' }}>Waiting to join</h3>
              <table>
                <tbody>
                  {data.invites.map((i) => (
                    <tr key={i.id}>
                      <td>{i.email}<div className="small muted">{roleName[i.role]}, invited by {i.invitedBy}, expires {shortDate(i.expiresAt)}</div></td>
                      <td className="num">{isOwner && <button className="ghost" onClick={async () => { await api.revokeInvite(token, i.id); reload() }}>Cancel invite</button>}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </>
          )}
        </section>
      )}
    </>
  )
}
