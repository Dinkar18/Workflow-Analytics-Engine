import { useState, useEffect, useCallback } from 'react';
import { useNavigate } from 'react-router-dom';
import { workflowApi } from '../api';
import toast from 'react-hot-toast';

const TEMPLATES = [
  { value: 'WEATHER', label: '🌤️ Weather Intelligence', desc: 'Fetch weather for 5 cities, compute hottest/coldest/rainiest' },
  { value: 'GITHUB', label: '💻 GitHub Repo Analyzer', desc: 'Analyze repos, languages, compute health scores', param: 'username' },
  { value: 'COUNTRY', label: '💱 Currency Analyzer', desc: 'Fetch live exchange rates, find strongest/weakest currencies vs USD & EUR' },
];

export default function Workflows() {
  const [workflows, setWorkflows] = useState([]);
  const [showModal, setShowModal] = useState(false);
  const [form, setForm] = useState({ title: '', template: 'WEATHER', param: '' });
  const [loading, setLoading] = useState(false);
  const navigate = useNavigate();

  const load = useCallback(async () => {
    try { const { data } = await workflowApi.list(0); setWorkflows(data.data.content || []); } catch {}
  }, []);

  useEffect(() => { load(); }, [load]);

  const selectedTemplate = TEMPLATES.find(t => t.value === form.template);

  const handleCreate = async (e) => {
    e.preventDefault();
    setLoading(true);
    const description = form.template === 'GITHUB' && form.param
      ? `template:${form.template.toLowerCase()}, username:${form.param}`
      : `template:${form.template.toLowerCase()}`;
    try {
      const { data } = await workflowApi.create({ title: form.title || selectedTemplate.label, description, template: form.template });
      toast.success('Pipeline created');
      setShowModal(false);
      setForm({ title: '', template: 'WEATHER', param: '' });
      load();
      navigate(`/workflows/${data.data.workflowId}`);
    } catch (err) { toast.error(err.response?.data?.message || 'Failed'); }
    finally { setLoading(false); }
  };

  return (
    <div>
      <div className="page-header">
        <h1>Data Pipelines</h1>
        <p>Create multi-source data pipelines that call real external APIs</p>
      </div>

      <div className="toolbar">
        <span>{workflows.length} pipeline(s)</span>
        <button className="btn btn-primary btn-sm" onClick={() => setShowModal(true)}>+ New Pipeline</button>
      </div>

      {workflows.length === 0 ? (
        <div className="empty-state"><p>No pipelines yet. Create one to get started!</p></div>
      ) : (
        <div className="workflow-table">
          <table>
            <thead><tr><th>Pipeline</th><th>Config</th><th>Status</th><th>Created</th><th></th></tr></thead>
            <tbody>
              {workflows.map((wf) => (
                <tr key={wf.workflowId} onClick={() => navigate(`/workflows/${wf.workflowId}`)} style={{ cursor: 'pointer' }}>
                  <td><strong>{wf.title}</strong></td>
                  <td style={{ fontSize: '12px', color: 'var(--muted)' }}>{wf.description}</td>
                  <td><span className={`badge badge-${wf.status.toLowerCase()}`}>{wf.status}</span></td>
                  <td style={{ fontSize: '13px' }}>{new Date(wf.createdAt).toLocaleString()}</td>
                  <td style={{ color: 'var(--muted)' }}>→</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {showModal && (
        <div className="modal-overlay" onClick={() => setShowModal(false)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <h2>Create Data Pipeline</h2>
            <form onSubmit={handleCreate}>
              <div className="form-group">
                <label>Pipeline Type</label>
                {TEMPLATES.map(t => (
                  <div key={t.value} onClick={() => setForm({ ...form, template: t.value })}
                    style={{ padding: '12px', border: `2px solid ${form.template === t.value ? 'var(--primary)' : 'var(--border)'}`, borderRadius: '8px', marginBottom: '8px', cursor: 'pointer', background: form.template === t.value ? '#f0f0ff' : 'white' }}>
                    <strong style={{ fontSize: '14px' }}>{t.label}</strong>
                    <div style={{ fontSize: '12px', color: 'var(--muted)', marginTop: '4px' }}>{t.desc}</div>
                  </div>
                ))}
              </div>
              {form.template === 'GITHUB' && (
                <div className="form-group">
                  <label>GitHub Username (optional, default: torvalds)</label>
                  <input value={form.param} onChange={(e) => setForm({ ...form, param: e.target.value })} placeholder="e.g. facebook, google, torvalds" />
                </div>
              )}
              <div className="form-group">
                <label>Name (optional)</label>
                <input value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} placeholder={selectedTemplate?.label} />
              </div>
              <button className="btn btn-primary" disabled={loading}>{loading ? 'Creating...' : 'Create Pipeline'}</button>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
