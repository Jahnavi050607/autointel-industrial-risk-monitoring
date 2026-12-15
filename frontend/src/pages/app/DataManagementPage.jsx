import { useRef, useState } from 'react'
import { CheckCircle2, Database, Eye, FileUp, Link2, RefreshCw, UploadCloud, XCircle, AlertTriangle } from 'lucide-react'
import RiskBadge from '../../components/RiskBadge'
import { Button, DataTable, ErrorState, LoadingSkeleton, Modal, Notice, PageHeader, Panel, Select, SyntheticBadge } from '../../components/app/ui'
import { useApi } from '../../hooks/useApi'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { errorMessage } from '../../services/api'
import { datasetApi } from '../../services/endpoints'
import { date, num } from '../../utils/format'

export default function DataManagementPage() {
  const { can } = useAuth()
  const toast = useToast()
  const list = useApi(() => datasetApi.list(), [])
  const uploads = useApi(() => datasetApi.uploads(), [])
  const runs = useApi(() => datasetApi.runs(), [])
  const [previewKey, setPreviewKey] = useState(null)
  const [refreshing, setRefreshing] = useState(false)
  const reloadAll = () => { list.reload(); uploads.reload(); runs.reload() }

  const refresh = async () => {
    setRefreshing(true)
    try {
      const r = await datasetApi.refresh()
      if (r.status === 'success') toast.success('Datasets refreshed', r.message)
      else toast.error('Processing failed', r.message)
      reloadAll()
    } catch (e) {
      toast.error('Refresh failed', errorMessage(e))
    } finally {
      setRefreshing(false)
    }
  }
  const d = list.data
  return (
    <>
      <PageHeader label="Data management" icon={Database} title="Factory datasets" description="Upload CSV files, check their quality and see how the datasets link together. Invalid files are rejected and never replace good data."
        actions={can('manager') && <Button variant="primary" icon={RefreshCw} onClick={refresh} disabled={refreshing}>{refreshing ? 'Processing...' : 'Refresh datasets'}</Button>} />
      {list.error && <ErrorState message={list.error} onRetry={list.reload} />}
      {list.loading && !d && <LoadingSkeleton rows={6} />}
      {d && (
        <>
          {d.last_run && (
            <Notice tone={d.last_run.status === 'success' ? 'info' : 'error'} icon={d.last_run.status === 'success' ? CheckCircle2 : XCircle}>
              Processing status: <b>{d.last_run.status}</b>. {d.last_run.message} ({d.last_run.duration_seconds}s, {date(d.last_run.created_at, true)})
            </Notice>
          )}
          <Panel title="Datasets" subtitle={`Loaded ${date(d.loaded_at, true)}. Files live in backend/data.`}>
            <div className="grid gap-3 md:grid-cols-2">
              {d.datasets.map((ds) => (
                <div key={ds.key} className="rounded-2xl border border-line bg-surface p-4">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <p className="font-bold text-ink">{ds.label}</p>
                    <div className="flex items-center gap-1.5">
                      {!ds.missing_file && <SyntheticBadge synthetic={ds.synthetic} />}
                      <RiskBadge level={ds.missing_file || !ds.valid ? 'high' : ds.warnings.length ? 'medium' : 'low'}>
                        {ds.missing_file ? 'Missing' : !ds.valid ? 'Invalid' : ds.warnings.length ? `${ds.warnings.length} warning(s)` : 'Valid'}
                      </RiskBadge>
                    </div>
                  </div>
                  <p className="mt-1 text-xs text-soft">{ds.file ?? `Expected: ${ds.expected_file}`}</p>
                  <div className="mt-3 flex gap-4 text-sm">
                    <span><b className="text-ink">{num(ds.rows)}</b> <span className="text-muted">rows</span></span>
                    <span><b className="text-ink">{num(ds.missing_values)}</b> <span className="text-muted">missing values</span></span>
                    <span><b className="text-ink">{num(ds.duplicate_rows)}</b> <span className="text-muted">duplicates</span></span>
                  </div>
                  {[...ds.errors, ...ds.warnings].length > 0 && (
                    <ul className="mt-2 space-y-1 text-xs">
                      {ds.errors.map((e) => <li key={e.message} className="text-[var(--risk-high-line)]">• {e.message}</li>)}
                      {ds.warnings.map((w) => <li key={w.message} className="text-muted">• {w.message}</li>)}
                    </ul>
                  )}
                  {!ds.missing_file && <Button size="sm" className="mt-3" icon={Eye} onClick={() => setPreviewKey(ds.key)}>Preview & columns</Button>}
                </div>
              ))}
            </div>
            {d.unmatched_files.length > 0 && (
              <Notice tone="warning" icon={AlertTriangle}>
                Files not used: {d.unmatched_files.map((u) => `${u.file} (${u.reason})`).join('; ')}
              </Notice>
            )}
          </Panel>
          <div className="mt-5 grid gap-5 xl:grid-cols-2">
            {can('manager') ? <UploadPanel datasets={d.datasets} onDone={reloadAll} /> : (
              <Panel title="Upload CSV"><p className="text-sm text-muted">Uploading needs the manager or admin role.</p></Panel>
            )}
            <Panel title="Relationships" subtitle="Shared IDs between datasets and how many values match">
              <DataTable rows={d.relationships} dense pageSize={8} columns={[
                { key: 'key', label: 'Link', render: (v, r) => <span className="flex items-start gap-1.5"><Link2 size={13} className="mt-1 shrink-0 text-soft" /><span>{r.from.replace('_', ' ')} → {r.to.replace('_', ' ')}<br /><span className="text-xs text-soft">{v}</span></span></span> },
                { key: 'match_rate', label: 'Match', align: 'right', render: (v, r) => <RiskBadge level={r.status === 'linked' ? 'low' : r.status === 'partial' ? 'medium' : 'high'}>{v == null ? 'n/a' : `${Math.round(v * 100)}%`}</RiskBadge> },
              ]} />
            </Panel>
          </div>
          <div className="mt-5 grid gap-5 xl:grid-cols-2">
            <Panel title="Upload history">
              <DataTable rowKey="id" rows={uploads.data ?? []} dense pageSize={6} empty="No uploads yet." columns={[
                { key: 'original_filename', label: 'File' },
                { key: 'dataset_key', label: 'Dataset', render: (v) => v?.replace('_', ' ') ?? '—' },
                { key: 'rows', label: 'Rows', align: 'right' },
                { key: 'status', label: 'Result', render: (v, r) => <RiskBadge level={v === 'accepted' ? 'low' : 'high'}>{v}{r.errors ? ` · ${r.errors} errors` : ''}</RiskBadge> },
                { key: 'created_at', label: 'When', render: (v) => date(v, true) },
              ]} />
            </Panel>
            <Panel title="Processing runs">
              <DataTable rowKey="id" rows={runs.data ?? []} dense pageSize={6} empty="No runs yet." columns={[
                { key: 'created_at', label: 'When', render: (v) => date(v, true) },
                { key: 'status', label: 'Status', render: (v) => <RiskBadge level={v === 'success' ? 'low' : 'high'}>{v}</RiskBadge> },
                { key: 'message', label: 'Result' },
              ]} />
            </Panel>
          </div>
        </>
      )}
      <PreviewModal datasetKey={previewKey} dataset={d?.datasets.find((x) => x.key === previewKey)} onClose={() => setPreviewKey(null)} />
    </>
  )
}

function UploadPanel({ datasets, onDone }) {
  const toast = useToast()
  const input = useRef(null)
  const [file, setFile] = useState(null)
  const [kind, setKind] = useState('')
  const [progress, setProgress] = useState(null)
  const [result, setResult] = useState(null)
  const [err, setErr] = useState('')
  const [drag, setDrag] = useState(false)

  const pick = (f) => {
    setResult(null)
    setErr('')
    if (!f) return
    if (!f.name.toLowerCase().endsWith('.csv')) { setErr('Please choose a .csv file.'); return }
    if (f.size > 20 * 1024 * 1024) { setErr('File is larger than 20 MB.'); return }
    setFile(f)
  }
  const upload = async () => {
    setProgress(0)
    setErr('')
    try {
      const r = await datasetApi.upload(file, kind || null, (e) => setProgress(Math.round((e.loaded / (e.total || 1)) * 100)))
      setResult(r)
      if (r.status === 'accepted') toast.success(`${r.label} updated`, `${r.report.rows} rows accepted and processed.`)
      else toast.error('File rejected', 'See the validation report below.')
      onDone()
    } catch (e) {
      setErr(errorMessage(e))
    } finally {
      setProgress(null)
    }
  }
  return (
    <Panel title="Upload CSV" subtitle="The dataset type is detected from the columns, or choose it yourself.">
      <div
        onDragOver={(e) => { e.preventDefault(); setDrag(true) }}
        onDragLeave={() => setDrag(false)}
        onDrop={(e) => { e.preventDefault(); setDrag(false); pick(e.dataTransfer.files[0]) }}
        className={`flex flex-col items-center gap-2 rounded-2xl border-2 border-dashed p-6 text-center transition ${drag ? 'border-[var(--c2)] bg-surface-strong' : 'border-line'}`}
      >
        <UploadCloud size={28} className="text-[var(--label)]" aria-hidden="true" />
        <p className="text-sm font-semibold text-ink">{file ? file.name : 'Drag a CSV file here'}</p>
        <p className="text-xs text-soft">{file ? `${(file.size / 1024).toFixed(1)} KB` : 'or'}</p>
        <input ref={input} type="file" accept=".csv,text/csv" className="sr-only" id="csv-file" onChange={(e) => pick(e.target.files[0])} />
        <Button size="sm" icon={FileUp} onClick={() => input.current?.click()}>Choose file</Button>
      </div>
      <div className="mt-3 flex flex-col gap-3 sm:flex-row sm:items-end">
        <Select id="ds-kind" label="Dataset type" className="flex-1" value={kind} onChange={(e) => setKind(e.target.value)}>
          <option value="">Detect automatically</option>
          {datasets.map((d) => <option key={d.key} value={d.key}>{d.label}</option>)}
        </Select>
        <Button variant="primary" icon={UploadCloud} disabled={!file || progress != null} onClick={upload}>{progress != null ? `Uploading ${progress}%` : 'Upload & validate'}</Button>
      </div>
      {err && <p role="alert" className="risk-high mt-3 rounded-xl px-3 py-2 text-sm">{err}</p>}
      {result && (
        <div className="mt-4 rounded-2xl border border-line bg-surface p-4 text-sm">
          <p className="font-bold text-ink">
            {result.status === 'accepted' ? '✓ Accepted' : '✗ Rejected'} as {result.label} · {num(result.report.rows)} rows
          </p>
          {result.installed_as && <p className="text-xs text-soft">Now active as {result.installed_as}. The previous file was archived in backend/uploads/archive.</p>}
          <ul className="mt-2 space-y-1 text-xs">
            {result.report.errors.map((e) => <li key={e.message} className="text-[var(--risk-high-line)]">• {e.message}{e.examples?.length ? ` (e.g. ${e.examples.join(', ')})` : ''}</li>)}
            {result.report.warnings.map((w) => <li key={w.message} className="text-muted">• {w.message}</li>)}
            {!result.report.errors.length && !result.report.warnings.length && <li className="text-muted">No data-quality issues found.</li>}
          </ul>
        </div>
      )}
    </Panel>
  )
}

function PreviewModal({ datasetKey, dataset, onClose }) {
  const { data, loading, error } = useApi(() => (datasetKey ? datasetApi.preview(datasetKey) : Promise.resolve(null)), [datasetKey])
  return (
    <Modal open={Boolean(datasetKey)} onClose={onClose} title={`${dataset?.label ?? ''} preview`} wide>
      {loading && <LoadingSkeleton rows={3} />}
      {error && <Notice tone="error">{error}</Notice>}
      {data && !loading && (
        <>
          <h3 className="mb-2 text-sm font-bold text-ink">Column checks</h3>
          <DataTable rows={dataset?.column_report ?? []} dense pageSize={8} columns={[
            { key: 'column', label: 'Column' },
            { key: 'type', label: 'Type' },
            { key: 'required', label: 'Required', render: (v) => (v ? 'Yes' : 'No') },
            { key: 'missing', label: 'Missing', align: 'right' },
            { key: 'invalid', label: 'Invalid', align: 'right' },
            { key: 'date_format', label: 'Date format', render: (v) => v ?? '—' },
            { key: 'status', label: 'Status', render: (v) => <RiskBadge level={v === 'ok' ? 'low' : v === 'warning' ? 'medium' : 'high'}>{v}</RiskBadge> },
          ]} />
          <h3 className="mt-5 mb-2 text-sm font-bold text-ink">First {data.records.length} of {num(data.rows)} rows · {data.file}</h3>
          <DataTable rows={data.records} dense pageSize={10} columns={data.columns.map((c) => ({ key: c, label: c }))} />
        </>
      )}
    </Modal>
  )
}
