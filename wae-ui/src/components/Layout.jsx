import { Outlet, NavLink, useNavigate } from 'react-router-dom';

export default function Layout() {
  const navigate = useNavigate();
  const email = localStorage.getItem('email');

  const logout = () => {
    localStorage.clear();
    navigate('/login');
  };

  return (
    <div className="layout">
      <nav className="navbar">
        <div className="navbar-inner">
          <a className="navbar-brand" href="/">⚡ WAE</a>
          <div className="navbar-links">
            <NavLink to="/" end>Dashboard</NavLink>
            <NavLink to="/workflows">Workflows</NavLink>
            <span style={{ color: '#64748b', fontSize: '13px' }}>{email}</span>
            <button onClick={logout}>Logout</button>
          </div>
        </div>
      </nav>
      <main className="main-content">
        <div className="container">
          <Outlet />
        </div>
      </main>
    </div>
  );
}
