import { useEffect, useRef, useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import { AlertTriangle, Bot, CheckCircle2, MessageSquarePlus, RefreshCw, Send, Sparkles, Trash2, User, WifiOff } from 'lucide-react'
import { useSearchParams } from 'react-router-dom'
import AIOrb from '../../components/AIOrb'
import RiskBadge from '../../components/RiskBadge'
import { Button, ConfirmationDialog, EmptyState, LoadingSkeleton, Notice, PageHeader, Panel, Select } from '../../components/app/ui'
import { useApi } from '../../hooks/useApi'
import { useToast } from '../../context/ToastContext'
import { errorMessage } from '../../services/api'
import { aiApi, riskApi } from '../../services/endpoints'
import { date } from '../../utils/format'

const SUGGESTIONS = ['What are the top 3 risks right now?', 'Which machines need maintenance first?', 'Which orders might be delivered late and why?', 'What should Procurement do this week?']

export default function AssistantPage() {
  const status = useApi(() => aiApi.status(), [])
  const s = status.data
  return (
    <>
      <PageHeader label="AI recommendations" icon={Sparkles} title="AUTOINTEL Assistant" description="Explains detected risks and suggests actions using a local Llama model in Ollama. All facts and figures come from the backend; the AI cannot add its own." actions={<Button icon={RefreshCw} onClick={status.reload}>Check AI status</Button>} />
      {s && (
        <Notice tone={s.available && s.model_installed ? 'info' : 'warning'} icon={s.available && s.model_installed ? CheckCircle2 : WifiOff}>
          {s.available && s.model_installed ? (
            <>Ollama is connected and using <b>{s.model}</b>.</>
          ) : (
            <>
              <b>AI model unavailable.</b> {s.message} You can still use the page: recommendations come from built-in rules and chat answers summarise the data, both clearly labelled.
            </>
          )}
        </Notice>
      )}
      <div className="grid gap-5 xl:grid-cols-2">
        <RecommendationPanel />
        <ChatPanel />
      </div>
    </>
  )
}

function RecommendationPanel() {
  const [params, setParams] = useSearchParams()
  const risks = useApi(() => riskApi.list(), [])
  const options = (risks.data?.risks ?? []).filter((r) => r.severity !== 'low')
  const riskKey = params.get('risk') || ''
  const [rec, setRec] = useState(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const run = async (key, refresh = false) => {
    if (!key) return
    setBusy(true)
    setError('')
    try {
      setRec(await aiApi.recommend(key, refresh))
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    if (riskKey) run(riskKey)
    else setRec(null)
  }, [riskKey])

  return (
    <Panel title="Explain a risk" subtitle="Pick a detected risk to get causes, actions and responsible teams.">
      <Select id="risk-pick" label="Risk" value={riskKey} onChange={(e) => setParams(e.target.value ? { risk: e.target.value } : {})}>
        <option value="">Choose a medium or high risk</option>
        {options.map((r) => (
          <option key={r.key} value={r.key}>
            [{r.severity.toUpperCase()} {Math.round(r.score)}] {r.title}
          </option>
        ))}
      </Select>
      <div className="mt-5">
        {busy && (
          <div className="flex flex-col items-center gap-4 py-8 text-center">
            <AIOrb size={80} />
            <p className="text-sm text-muted">Generating recommendation. A local model can take up to a minute the first time.</p>
          </div>
        )}
        {error && <Notice tone="error" icon={AlertTriangle}>{error}</Notice>}
        {!busy && !rec && !error && <EmptyState icon={Bot} title="No risk selected" message="Choose a risk above, or open one from the AI Risk Detection page." />}
        {!busy && rec && (
          <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} className="flex flex-col gap-4">
            <div className="flex flex-wrap items-center gap-2">
              <RiskBadge level={rec.risk.severity} />
              <span className={`rounded-full px-2.5 py-1 text-[11px] font-bold ${rec.source === 'ollama' ? 'bg-[color-mix(in_srgb,var(--c3)_16%,transparent)] text-[var(--label)]' : 'risk-medium'}`}>
                {rec.source === 'ollama' ? `AI generated · ${rec.model}` : 'Rule-based fallback'}
              </span>
              {rec.cached && <span className="text-xs text-soft">Saved {date(rec.created_at, true)}</span>}
              <Button size="sm" className="ml-auto" icon={RefreshCw} onClick={() => run(riskKey, true)}>Regenerate</Button>
            </div>
            {rec.warnings.map((w) => (
              <Notice key={w} tone="warning" icon={AlertTriangle}>{w}</Notice>
            ))}
            <div className="rounded-2xl border border-line bg-surface p-4">
              <p className="text-xs font-bold tracking-wider text-soft uppercase">Verified facts from the backend</p>
              <p className="mt-1 text-sm text-ink">{rec.risk.reason}</p>
            </div>
            <Section title="Summary" text={rec.content.summary} />
            <Section title="Why it was identified" text={rec.content.why} />
            <ListSection title="Possible causes (not verified)" items={rec.content.causes} />
            <ListSection title="Corrective actions" items={rec.content.actions} />
            <ListSection title="Preventive actions" items={rec.content.preventive} />
            <div>
              <p className="mb-2 text-sm font-bold text-ink">Responsible departments</p>
              <div className="flex flex-wrap gap-2">
                {rec.content.departments.map((d) => (
                  <span key={d} className="icon-tile rounded-full px-3 py-1 text-xs font-bold">{d}</span>
                ))}
              </div>
            </div>
          </motion.div>
        )}
      </div>
    </Panel>
  )
}

const Section = ({ title, text }) =>
  text ? (
    <div>
      <p className="text-sm font-bold text-ink">{title}</p>
      <p className="mt-1 text-sm text-muted">{text}</p>
    </div>
  ) : null

const ListSection = ({ title, items }) =>
  items?.length ? (
    <div>
      <p className="text-sm font-bold text-ink">{title}</p>
      <ul className="mt-1 list-disc space-y-1 pl-5 text-sm text-muted">
        {items.map((x) => (
          <li key={x}>{x}</li>
        ))}
      </ul>
    </div>
  ) : null

function ChatPanel() {
  const toast = useToast()
  const convs = useApi(() => aiApi.conversations(), [])
  const [active, setActive] = useState(null)
  const [text, setText] = useState('')
  const [sending, setSending] = useState(false)
  const [confirmDelete, setConfirmDelete] = useState(false)
  const endRef = useRef(null)

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth', block: 'nearest' })
  }, [active, sending])

  const open = async (id) => {
    try {
      setActive(await aiApi.conversation(id))
    } catch (e) {
      toast.error('Could not open conversation', errorMessage(e))
    }
  }
  const start = async () => {
    const c = await aiApi.newConversation()
    setActive(c)
    convs.reload()
    return c
  }
  const send = async (message) => {
    const msg = (message ?? text).trim()
    if (!msg || sending) return
    setSending(true)
    setText('')
    try {
      const conv = active ?? (await start())
      setActive({ ...conv, messages: [...conv.messages, { id: 'pending', role: 'user', content: msg }] })
      const updated = await aiApi.send(conv.id, msg)
      setActive(updated)
      convs.reload()
    } catch (e) {
      toast.error('Message not sent', errorMessage(e))
      setText(msg)
    } finally {
      setSending(false)
    }
  }
  const remove = async () => {
    await aiApi.deleteConversation(active.id)
    setConfirmDelete(false)
    setActive(null)
    convs.reload()
  }

  return (
    <Panel title="Ask about your factory" subtitle="Follow-up questions keep the conversation context. History is saved."
      actions={
        <div className="flex gap-2">
          {active && <Button size="sm" variant="ghost" icon={Trash2} onClick={() => setConfirmDelete(true)} aria-label="Delete conversation" />}
          <Button size="sm" icon={MessageSquarePlus} onClick={() => setActive(null)}>New chat</Button>
        </div>
      }>
      {convs.data?.length > 0 && (
        <div className="mb-3 flex gap-2 overflow-x-auto pb-1">
          {convs.data.slice(0, 8).map((c) => (
            <button key={c.id} type="button" onClick={() => open(c.id)} className={`shrink-0 truncate rounded-xl border px-3 py-1.5 text-xs font-semibold ${active?.id === c.id ? 'border-[var(--c2)] text-ink' : 'border-line text-muted hover:text-ink'}`} style={{ maxWidth: 200 }}>
              {c.title}
            </button>
          ))}
        </div>
      )}
      <div className="flex h-[460px] flex-col rounded-2xl border border-line bg-[color-mix(in_srgb,var(--bg)_50%,transparent)]">
        <div className="flex-1 space-y-3 overflow-y-auto p-4" aria-live="polite">
          {!active?.messages?.length && (
            <div className="flex h-full flex-col items-center justify-center gap-3 text-center">
              <AIOrb size={64} />
              <p className="text-sm text-muted">Try one of these:</p>
              <div className="flex flex-wrap justify-center gap-2">
                {SUGGESTIONS.map((q) => (
                  <button key={q} type="button" onClick={() => send(q)} className="glass rounded-xl px-3 py-1.5 text-xs font-semibold text-ink">{q}</button>
                ))}
              </div>
            </div>
          )}
          {active?.messages?.map((m) => (
            <div key={m.id} className={`flex gap-2 ${m.role === 'user' ? 'flex-row-reverse' : ''}`}>
              <span className={`grid h-8 w-8 shrink-0 place-items-center rounded-xl ${m.role === 'user' ? 'glass text-ink' : 'bg-brand text-white'}`}>
                {m.role === 'user' ? <User size={15} /> : <Bot size={15} />}
              </span>
              <div className={`max-w-[85%] rounded-2xl px-4 py-2.5 text-sm whitespace-pre-wrap ${m.role === 'user' ? 'bg-brand text-white' : 'glass-strong text-ink'}`}>
                {m.content}
                {m.role === 'assistant' && (
                  <p className="mt-1.5 text-[10px] font-bold tracking-wide text-soft uppercase">{m.source === 'ollama' ? 'AI answer · check against the data' : 'Data summary (AI offline)'}</p>
                )}
                {m.warnings?.map((w) => (
                  <p key={w} className="risk-medium mt-1.5 rounded-lg px-2 py-1 text-[11px]">{w}</p>
                ))}
              </div>
            </div>
          ))}
          <AnimatePresence>
            {sending && (
              <motion.div initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} className="flex items-center gap-2" aria-label="Assistant is typing">
                <span className="bg-brand grid h-8 w-8 place-items-center rounded-xl text-white"><Bot size={15} /></span>
                <div className="glass-strong flex gap-1.5 rounded-2xl px-4 py-3">
                  {[0, 1, 2].map((i) => (
                    <span key={i} className="typing-dot h-2 w-2 rounded-full bg-[var(--c2)]" style={{ animationDelay: `${i * 0.15}s` }} />
                  ))}
                </div>
              </motion.div>
            )}
          </AnimatePresence>
          <div ref={endRef} />
        </div>
        <form onSubmit={(e) => { e.preventDefault(); send() }} className="flex gap-2 border-t border-line p-3">
          <label htmlFor="chat-input" className="sr-only">Message</label>
          <input id="chat-input" className="field" value={text} maxLength={4000} onChange={(e) => setText(e.target.value)} placeholder="Ask a question about risks, machines, orders..." disabled={sending} />
          <Button type="submit" variant="primary" icon={Send} disabled={sending || !text.trim()} aria-label="Send" />
        </form>
      </div>
      {convs.loading && !convs.data && <LoadingSkeleton rows={1} className="mt-3" />}
      <ConfirmationDialog open={confirmDelete} title="Delete this conversation?" message="The messages will be removed from the history. This cannot be undone." confirmLabel="Delete" tone="danger" onConfirm={remove} onCancel={() => setConfirmDelete(false)} />
    </Panel>
  )
}
