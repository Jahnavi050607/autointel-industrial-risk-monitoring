import { useState } from 'react'
import { KeyRound, Users } from 'lucide-react'
import { Button, DataTable, ErrorState, Input, LoadingSkeleton, Modal, PageHeader, Panel } from '../../components/app/ui'
import { useApi } from '../../hooks/useApi'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { errorMessage } from '../../services/api'
import { authApi } from '../../services/endpoints'
import { date } from '../../utils/format'

export default function UsersPage() {
  const { user: me } = useAuth()
  const toast = useToast()
  const users = useApi(() => authApi.users(), [])
  const roles = useApi(() => authApi.roles(), [])
  const [resetFor, setResetFor] = useState(null)
  const [pw, setPw] = useState('')

  const update = async (u, body, msg) => {
    try {
      await authApi.updateUser(u.id, body)
      toast.success(msg)
      users.reload()
    } catch (e) {
      toast.error('Update failed', errorMessage(e))
    }
  }
  const pwError = pw && (pw.length < 8 || !/[A-Za-z]/.test(pw) || !/\d/.test(pw)) ? 'At least 8 characters with a letter and a number.' : null

  return (
    <>
      <PageHeader label="Administration" icon={Users} title="Users & roles" description="Control what each person can do. New sign-ups get the operator role." />
      <div className="grid gap-5 xl:grid-cols-[1fr_340px]">
        <Panel title="Users">
          {users.error && <ErrorState message={users.error} onRetry={users.reload} />}
          {users.loading && !users.data && <LoadingSkeleton rows={3} />}
          {users.data && (
            <DataTable rowKey="id" rows={users.data} columns={[
              { key: 'full_name', label: 'Name', render: (v, r) => <span>{v}{r.id === me.id && <span className="ml-1 text-xs text-soft">(you)</span>}<br /><span className="text-xs text-soft">{r.email}</span></span> },
              { key: 'department', label: 'Department', render: (v) => v ?? '—' },
              { key: 'role', label: 'Role', render: (v, r) => (
                <select aria-label={`Role for ${r.full_name}`} className="field py-1.5 text-xs" value={v} disabled={r.id === me.id} onChange={(e) => update(r, { role: e.target.value }, `Role changed to ${e.target.value}`)}>
                  {['viewer', 'operator', 'manager', 'admin'].map((x) => <option key={x}>{x}</option>)}
                </select>
              ) },
              { key: 'is_active', label: 'Active', render: (v, r) => (
                <Button size="sm" disabled={r.id === me.id} onClick={() => update(r, { is_active: !v }, v ? 'Account disabled' : 'Account enabled')}>{v ? 'Disable' : 'Enable'}</Button>
              ) },
              { key: 'id', label: 'Password', render: (_, r) => <Button size="sm" icon={KeyRound} onClick={() => { setResetFor(r); setPw('') }}>Reset</Button> },
              { key: 'created_at', label: 'Joined', render: (v) => date(v) },
            ]} />
          )}
        </Panel>
        <Panel title="Role permissions">
          <ul className="flex flex-col gap-3">
            {roles.data?.map((r) => (
              <li key={r.role} className="rounded-2xl border border-line bg-surface p-3">
                <p className="text-sm font-bold text-ink capitalize">{r.role}</p>
                <p className="text-xs text-muted">{r.permissions}</p>
              </li>
            ))}
          </ul>
        </Panel>
      </div>
      <Modal open={Boolean(resetFor)} onClose={() => setResetFor(null)} title={`Set a new password for ${resetFor?.full_name ?? ''}`}>
        <form onSubmit={async (e) => { e.preventDefault(); if (pwError || !pw) return; await update(resetFor, { password: pw }, 'Password updated'); setResetFor(null) }} className="flex flex-col gap-4">
          <Input id="new-pw" type="password" label="New password" value={pw} onChange={(e) => setPw(e.target.value)} error={pwError} autoComplete="new-password" />
          <p className="text-xs text-soft">Share it with the user securely. They should change it after signing in.</p>
          <Button type="submit" variant="primary" disabled={!pw || Boolean(pwError)}>Save password</Button>
        </form>
      </Modal>
    </>
  )
}
