import { useState, useEffect } from 'react';
import { workflowApi } from '../api';

export default function Dashboard() {
  const [stats, setStats] = useState(null);

  useEffect(() => {
    loadStats();
    const interval = setInterval(loadStats, 5000);
    return () => clearInterval(interval);
  }, []);

  const loadStats = async () => {
    try {
      const { data } = await workflowApi.list(0);
      const workflows = data.data.content || [];
      const total = data.data.totalElements || 0;
      const completed = workflows.filter((w) => w.status === 'COMPLETED').length;
      const failed = workflows.filter((w) => w.status === 'FAILED').length;
      const running = workflows.filter((w) => w.status === 'RUNNING' || w.status === 'RETRYING').length;
      const pending = workflows.filter((w) => w.status === 'PENDING').length;
      const rate = total > 0 ? ((completed / total) * 100).toFixed(1) : '0';
      setStats({ total, completed, failed, running, pending, rate });
    } catch {
      setStats({ total: 0, completed: 0, failed: 0, running: 0, pending: 0, rate: '0' });
    }
  };

  if (!stats) return <div className="empty-state"><p>Loading...</p></div>;

  return (
    <div>
      <div className="page-header">
        <h1>Dashboard</h1>
        <p>Real-time workflow execution metrics</p>
      </div>
      <div className="stats-grid">
        <div className="stat-card">
          <div className="label">Total Workflows</div>
          <div className="value">{stats.total}</div>
        </div>
        <div className="stat-card">
          <div className="label">Completed</div>
          <div className="value success">{stats.completed}</div>
        </div>
        <div className="stat-card">
          <div className="label">Failed</div>
          <div className="value danger">{stats.failed}</div>
        </div>
        <div className="stat-card">
          <div className="label">Running</div>
          <div className="value info">{stats.running}</div>
        </div>
        <div className="stat-card">
          <div className="label">Pending</div>
          <div className="value warning">{stats.pending}</div>
        </div>
        <div className="stat-card">
          <div className="label">Success Rate</div>
          <div className="value success">{stats.rate}%</div>
        </div>
      </div>
    </div>
  );
}
