import { Menu, Plus, Sparkles, CheckCircle2 } from 'lucide-react';

export function Navbar({ currentTab, onOpenCreateModal, onOpenAiModal, setIsMobileOpen }) {
  const titles = {
    dashboard: 'Dashboard Overview',
    posts: 'Content & Posts',
    calendar: 'Publishing Calendar',
    accounts: 'Connected Accounts',
    ai: 'Gemini AI Assistant',
    settings: 'Settings & Status',
  };

  return (
    <header className="app-navbar">
      <div className="navbar-left">
        <button
          className="mobile-menu-btn"
          onClick={() => setIsMobileOpen(true)}
          aria-label="Open navigation menu"
        >
          <Menu size={20} />
        </button>
        <div>
          <h1 className="navbar-title">{titles[currentTab] || 'SocialOrbit'}</h1>
          <p className="navbar-subtitle">Full-stack multi-platform management</p>
        </div>
      </div>

      <div className="navbar-right">
        <div className="api-status-pill" title="Backend API operational">
          <CheckCircle2 size={14} className="status-icon" />
          <span>API Connected</span>
        </div>

        <button className="btn-secondary" onClick={onOpenAiModal}>
          <Sparkles size={16} />
          <span>AI Caption</span>
        </button>

        <button className="btn-primary" onClick={onOpenCreateModal}>
          <Plus size={16} />
          <span>Create Post</span>
        </button>
      </div>
    </header>
  );
}
