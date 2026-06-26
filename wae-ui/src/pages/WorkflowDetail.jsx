import { useState, useEffect, useCallback } from 'react';
import { useParams, Link } from 'react-router-dom';
import { workflowApi } from '../api';
import toast from 'react-hot-toast';

const STATUS_ICON = { PENDING: '⬜', RUNNING: '🔄', COMPLETED: '✅', FAILED: '❌', RETRYING: '🔁' };
const STEP_ICONS = { FETCH_DATA: '📡', VALIDATE: '✔️', TRANSFORM: '⚙️', STORE: '💾', NOTIFY: '📧' };

export default function WorkflowDetail() {
  const { workflowId } = useParams();
  const [detail, setDetail] = useState(null);
  const [result, setResult] = useState(null);
  const [polling, setPolling] = useState(false);

  const load = useCallback(async () => {
    try {
      const { data } = await workflowApi.getDetail(workflowId);
      setDetail(data.data);
      setPolling(data.data.status === 'RUNNING' || data.data.status === 'RETRYING');
      if (data.data.status === 'COMPLETED') {
        try { const res = await workflowApi.getResult(workflowId); setResult(res.data.data); } catch {}
      }
    } catch {}
  }, [workflowId]);

  useEffect(() => { load(); }, [load]);
  useEffect(() => { if (!polling) return; const i = setInterval(load, 1000); return () => clearInterval(i); }, [polling, load]);

  const handleExecute = async () => {
    try { await workflowApi.execute(workflowId); toast.success('Pipeline started'); setPolling(true); setResult(null); setTimeout(load, 500); }
    catch (err) { toast.error(err.response?.data?.message || 'Failed'); }
  };

  const handleRetry = async () => {
    try { await workflowApi.retry(workflowId); toast.success('Retry started'); setPolling(true); setResult(null); setTimeout(load, 500); }
    catch (err) { toast.error(err.response?.data?.message || 'Failed'); }
  };

  if (!detail) return <div className="empty-state"><p>Loading...</p></div>;

  const completedSteps = detail.steps.filter(s => s.status === 'COMPLETED').length;
  const progressPct = detail.steps.length > 0 ? (completedSteps / detail.steps.length * 100) : 0;

  return (
    <div>
      <div className="page-header">
        <p><Link to="/workflows" style={{ color: 'var(--primary)', textDecoration: 'none' }}>← Back to Pipelines</Link></p>
        <h1>{detail.title}</h1>
        <p style={{ color: 'var(--muted)', fontSize: '13px' }}>{detail.description}</p>
      </div>

      <div style={{ display: 'flex', gap: '12px', alignItems: 'center', marginBottom: '24px' }}>
        <span className={`badge badge-${detail.status.toLowerCase()}`}>{detail.status}</span>
        {(detail.status === 'PENDING' || detail.status === 'COMPLETED') && (
          <button className="btn btn-success btn-sm" onClick={handleExecute}>▶ Run Pipeline</button>
        )}
        {detail.status === 'FAILED' && (
          <button className="btn btn-warning btn-sm" onClick={handleRetry}>🔁 Retry</button>
        )}
      </div>

      {/* Progress bar */}
      <div style={{ background: 'var(--border)', borderRadius: '8px', height: '8px', marginBottom: '24px', overflow: 'hidden' }}>
        <div style={{ background: detail.status === 'FAILED' ? 'var(--danger)' : 'var(--success)', height: '100%', width: `${progressPct}%`, transition: 'width 0.5s ease' }} />
      </div>

      {/* Steps */}
      <div style={{ display: 'flex', flexDirection: 'column', gap: '10px', marginBottom: '32px' }}>
        {detail.steps.map((step) => (
          <div key={step.stepOrder} style={{
            background: 'var(--card)', border: '1px solid var(--border)', borderRadius: '10px',
            padding: '16px 20px', display: 'flex', alignItems: 'center', gap: '14px',
            borderLeft: step.status === 'RUNNING' ? '4px solid var(--info)' : step.status === 'FAILED' ? '4px solid var(--danger)' : step.status === 'COMPLETED' ? '4px solid var(--success)' : '4px solid var(--border)'
          }}>
            <div style={{ fontSize: '20px' }}>{STATUS_ICON[step.status]}</div>
            <div style={{ flex: 1 }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
                <span>{STEP_ICONS[step.stepType]}</span>
                <strong style={{ fontSize: '14px' }}>{step.stepName}</strong>
              </div>
              {step.errorMessage && <div style={{ fontSize: '12px', color: 'var(--danger)', marginTop: '4px' }}>⚠️ {step.errorMessage}</div>}
            </div>
            {step.executionTimeMs != null && <span style={{ fontSize: '12px', color: 'var(--muted)' }}>{(step.executionTimeMs / 1000).toFixed(1)}s</span>}
            <span className={`badge badge-${step.status.toLowerCase()}`} style={{ fontSize: '11px' }}>{step.status}</span>
          </div>
        ))}
      </div>

      {/* Result */}
      {result && (
        <div style={{ background: 'var(--card)', border: '1px solid var(--border)', borderRadius: '12px', padding: '24px' }}>
          <h3 style={{ marginBottom: '16px' }}>📊 Pipeline Output</h3>

          {/* Insights summary */}
          {result.insights && (
            <div className="stats-grid" style={{ marginBottom: '20px' }}>
              {Object.entries(result.insights).map(([key, val]) => (
                <div className="stat-card" key={key}>
                  <div className="label">{key.replace(/([A-Z])/g, ' $1').trim()}</div>
                  <div className="value" style={{ fontSize: '22px' }}>{typeof val === 'number' ? val.toLocaleString() : val}</div>
                </div>
              ))}
            </div>
          )}

          {/* Data table */}
          {(result.cities || result.repos || result.countries) && (
            <div className="workflow-table" style={{ marginTop: '16px' }}>
              <table>
                <thead><tr>
                  {Object.keys((result.cities || result.repos || result.countries)[0] || {}).filter(k => k !== 'data' && k !== 'languages').map(k => (
                    <th key={k}>{k}</th>
                  ))}
                </tr></thead>
                <tbody>
                  {(result.cities || result.repos || result.countries).map((row, i) => (
                    <tr key={i}>
                      {Object.entries(row).filter(([k]) => k !== 'data' && k !== 'languages').map(([k, v]) => (
                        <td key={k} style={{ fontSize: '13px' }}>{typeof v === 'number' ? v.toLocaleString() : String(v).slice(0, 60)}</td>
                      ))}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
