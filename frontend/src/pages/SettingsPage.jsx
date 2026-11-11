import { useAuth } from '../context/AuthContext';
import { User, Shield, Database, Sparkles, Share2, LogOut, Server } from 'lucide-react';

export function SettingsPage() {
  const { user, logout } = useAuth();

  return (
    <div className="page-content">
      <div className="page-header-row">
        <div>
          <h2 className="page-heading">Settings & Environment</h2>
          <p className="page-subheading">Active account profile and architecture runtime status</p>
        </div>
      </div>

      <div className="settings-grid">
        {/* User Profile Card */}
        <div className="settings-card">
          <div className="settings-card-header">
            <User size={18} className="settings-icon" />
            <h3 className="settings-title">User Account</h3>
          </div>
          <div className="settings-card-body">
            <div className="settings-info-row">
              <span className="info-key">Full Name</span>
              <span className="info-val">{user?.fullName || 'Orbit User'}</span>
            </div>
            <div className="settings-info-row">
              <span className="info-key">Email Address</span>
              <span className="info-val">{user?.email || 'N/A'}</span>
            </div>
            <div className="settings-info-row">
              <span className="info-key">Account Role</span>
              <span className="info-val role-pill">{user?.role || 'USER'}</span>
            </div>
            <div className="settings-info-row">
              <span className="info-key">User ID</span>
              <span className="info-val code-font">#{user?.id || '1'}</span>
            </div>
          </div>
          <div className="settings-card-footer">
            <button className="btn-danger-outline" onClick={logout}>
              <LogOut size={16} />
              <span>Log Out of Session</span>
            </button>
          </div>
        </div>

        {/* Runtime Architecture Card */}
        <div className="settings-card">
          <div className="settings-card-header">
            <Server size={18} className="settings-icon" />
            <h3 className="settings-title">Architecture Stack</h3>
          </div>
          <div className="settings-card-body">
            <div className="stack-status-item">
              <div className="stack-icon-box">
                <Database size={16} />
              </div>
              <div className="stack-info">
                <span className="stack-name">Database</span>
                <span className="stack-desc">Neon PostgreSQL (Flyway migrations)</span>
              </div>
              <span className="stack-badge-active">Runtime</span>
            </div>

            <div className="stack-status-item">
              <div className="stack-icon-box">
                <Shield size={16} />
              </div>
              <div className="stack-info">
                <span className="stack-name">Security</span>
                <span className="stack-desc">Spring Security + Stateless JJWT</span>
              </div>
              <span className="stack-badge-active">Enforced</span>
            </div>

            <div className="stack-status-item">
              <div className="stack-icon-box">
                <Sparkles size={16} />
              </div>
              <div className="stack-info">
                <span className="stack-name">AI Copywriter</span>
                <span className="stack-desc">Google Gemini AI REST Engine</span>
              </div>
              <span className="stack-badge-active">Configurable</span>
            </div>

            <div className="stack-status-item">
              <div className="stack-icon-box">
                <Share2 size={16} />
              </div>
              <div className="stack-info">
                <span className="stack-name">Social Publishing</span>
                <span className="stack-desc">Zernio Unified Multi-Platform API</span>
              </div>
              <span className="stack-badge-active">Configurable</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
