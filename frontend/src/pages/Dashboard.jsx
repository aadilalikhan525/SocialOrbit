import { useState, useEffect, useCallback } from 'react';
import {
  FileText,
  Clock,
  CheckCircle,
  Share2,
  Sparkles,
  Plus,
  ArrowUpRight,
  AlertTriangle,
  RefreshCw,
} from 'lucide-react';
import { postApi } from '../api/postApi';
import { socialApi } from '../api/socialApi';
import { StatusBadge } from '../components/StatusBadge';

export function Dashboard({ onNavigate, onOpenCreateModal, onOpenAiModal }) {
  const [posts, setPosts] = useState([]);
  const [accounts, setAccounts] = useState([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);

  const fetchDashboardData = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      // Parallel fetch with graceful fallbacks
      const [postsRes, accountsRes] = await Promise.allSettled([
        postApi.getPosts(),
        socialApi.getAccounts(),
      ]);

      if (postsRes.status === 'fulfilled' && postsRes.value) {
        setPosts(Array.isArray(postsRes.value) ? postsRes.value : postsRes.value.content || []);
      }

      if (accountsRes.status === 'fulfilled' && accountsRes.value) {
        setAccounts(Array.isArray(accountsRes.value) ? accountsRes.value : []);
      }
    } catch (err) {
      setError(err.message || 'Failed to load dashboard data');
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchDashboardData();
  }, [fetchDashboardData]);

  const totalPosts = posts.length;
  const scheduledCount = posts.filter((p) => p.status === 'SCHEDULED').length;
  const publishedCount = posts.filter((p) => p.status === 'PUBLISHED').length;
  const draftsCount = posts.filter((p) => p.status === 'DRAFT').length;
  const failedCount = posts.filter((p) => p.status === 'FAILED').length;

  const recentPosts = posts.slice(0, 5);
  const upcomingPosts = posts
    .filter((p) => p.status === 'SCHEDULED' && p.scheduledAt)
    .sort((a, b) => new Date(a.scheduledAt) - new Date(b.scheduledAt))
    .slice(0, 3);

  return (
    <div className="page-content">
      {/* Metric Cards Row */}
      <div className="metrics-grid">
        <div className="metric-card">
          <div className="metric-header">
            <span className="metric-label">Total Posts</span>
            <div className="metric-icon-box">
              <FileText size={18} />
            </div>
          </div>
          <div className="metric-value">{totalPosts}</div>
          <div className="metric-footer">
            <span className="metric-subtext">{draftsCount} draft(s) in progress</span>
          </div>
        </div>

        <div className="metric-card">
          <div className="metric-header">
            <span className="metric-label">Scheduled Queue</span>
            <div className="metric-icon-box">
              <Clock size={18} />
            </div>
          </div>
          <div className="metric-value">{scheduledCount}</div>
          <div className="metric-footer">
            <span className="metric-subtext">Awaiting publication dispatcher</span>
          </div>
        </div>

        <div className="metric-card">
          <div className="metric-header">
            <span className="metric-label">Published</span>
            <div className="metric-icon-box">
              <CheckCircle size={18} />
            </div>
          </div>
          <div className="metric-value">{publishedCount}</div>
          <div className="metric-footer">
            <span className="metric-subtext">Confirmed via Zernio</span>
          </div>
        </div>

        <div className="metric-card">
          <div className="metric-header">
            <span className="metric-label">Social Accounts</span>
            <div className="metric-icon-box">
              <Share2 size={18} />
            </div>
          </div>
          <div className="metric-value">{accounts.length}</div>
          <div className="metric-footer">
            <span className="metric-subtext">Live OAuth connections</span>
          </div>
        </div>
      </div>

      {error && (
        <div className="error-banner">
          <AlertTriangle size={16} />
          <span>{error}</span>
        </div>
      )}

      {failedCount > 0 && (
        <div className="alert-banner-warning">
          <AlertTriangle size={18} />
          <span>
            {failedCount} post(s) encountered publishing failures. Review the error details in the Posts section.
          </span>
          <button className="banner-link-btn" onClick={() => onNavigate('posts')}>
            View Failed Posts
          </button>
        </div>
      )}

      {/* Quick Action Bar */}
      <div className="quick-actions-bar">
        <div className="action-bar-title">Quick Actions</div>
        <div className="action-buttons-group">
          <button className="btn-primary" onClick={onOpenCreateModal}>
            <Plus size={16} />
            <span>Create New Post</span>
          </button>
          <button className="btn-secondary" onClick={onOpenAiModal}>
            <Sparkles size={16} />
            <span>AI Caption Assistant</span>
          </button>
          <button className="btn-secondary" onClick={() => onNavigate('accounts')}>
            <Share2 size={16} />
            <span>Connect Accounts</span>
          </button>
          <button className="btn-ghost" onClick={fetchDashboardData} title="Refresh Dashboard">
            <RefreshCw size={16} className={isLoading ? 'spinner' : ''} />
          </button>
        </div>
      </div>

      {/* Main Grid: Recent Posts & Side Column */}
      <div className="dashboard-grid">
        {/* Recent Posts Panel */}
        <div className="dashboard-panel">
          <div className="panel-header">
            <div>
              <h3 className="panel-title">Recent Posts</h3>
              <p className="panel-subtitle">Latest content drafts and publishing activity</p>
            </div>
            <button className="panel-link-btn" onClick={() => onNavigate('posts')}>
              <span>View All</span>
              <ArrowUpRight size={14} />
            </button>
          </div>

          <div className="panel-body">
            {isLoading ? (
              <div className="loading-state">
                <RefreshCw size={20} className="spinner" />
                <span>Loading latest posts...</span>
              </div>
            ) : recentPosts.length === 0 ? (
              <div className="empty-state">
                <FileText size={32} className="empty-icon" />
                <h4>No posts created yet</h4>
                <p>Start by drafting your first post or generating ideas with Gemini AI.</p>
                <button className="btn-primary" onClick={onOpenCreateModal}>
                  <Plus size={14} />
                  <span>Create First Post</span>
                </button>
              </div>
            ) : (
              <div className="posts-compact-list">
                {recentPosts.map((post) => (
                  <div key={post.id} className="compact-post-item">
                    <div className="compact-post-main">
                      <div className="compact-post-header">
                        <StatusBadge status={post.status} />
                        <span className="post-date">
                          {post.createdAt ? new Date(post.createdAt).toLocaleDateString(undefined, {
                            month: 'short',
                            day: 'numeric',
                            hour: '2-digit',
                            minute: '2-digit',
                          }) : 'Recent'}
                        </span>
                      </div>
                      <p className="compact-post-content">{post.content}</p>
                      {post.targetPlatforms && (
                        <div className="compact-post-platforms">
                          {post.targetPlatforms.split(',').filter(Boolean).map((plat) => (
                            <span key={plat} className="platform-tag">
                              {plat.trim()}
                            </span>
                          ))}
                        </div>
                      )}
                      {post.status === 'FAILED' && post.errorMessage && (
                        <div className="post-error-note">Error: {post.errorMessage}</div>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>

        {/* Side Column: Upcoming Schedule & Connected Accounts */}
        <div className="dashboard-side-col">
          {/* Upcoming Schedule Panel */}
          <div className="dashboard-panel">
            <div className="panel-header">
              <h3 className="panel-title">Upcoming Schedule</h3>
              <button className="panel-link-btn" onClick={() => onNavigate('calendar')}>
                <span>Calendar</span>
                <ArrowUpRight size={14} />
              </button>
            </div>
            <div className="panel-body">
              {upcomingPosts.length === 0 ? (
                <div className="empty-side-state">
                  <Clock size={24} className="empty-icon" />
                  <p>No posts scheduled for release.</p>
                </div>
              ) : (
                <div className="upcoming-list">
                  {upcomingPosts.map((p) => (
                    <div key={p.id} className="upcoming-item">
                      <div className="upcoming-time">
                        <Clock size={14} />
                        <span>{new Date(p.scheduledAt).toLocaleString()}</span>
                      </div>
                      <p className="upcoming-content">{p.content}</p>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>

          {/* Connected Channels Panel */}
          <div className="dashboard-panel">
            <div className="panel-header">
              <h3 className="panel-title">Connected Channels</h3>
              <button className="panel-link-btn" onClick={() => onNavigate('accounts')}>
                <span>Manage</span>
                <ArrowUpRight size={14} />
              </button>
            </div>
            <div className="panel-body">
              {accounts.length === 0 ? (
                <div className="empty-side-state">
                  <Share2 size={24} className="empty-icon" />
                  <p>No social accounts linked yet.</p>
                  <button className="btn-secondary btn-sm" onClick={() => onNavigate('accounts')}>
                    Connect Channel
                  </button>
                </div>
              ) : (
                <div className="accounts-mini-list">
                  {accounts.map((acc) => (
                    <div key={acc.id} className="account-mini-item">
                      <div className="account-avatar-placeholder">
                        {acc.platform?.charAt(0) || 'S'}
                      </div>
                      <div className="account-mini-info">
                        <span className="account-mini-name">{acc.accountName}</span>
                        <span className="account-mini-platform">{acc.platform}</span>
                      </div>
                      <span className="account-connected-indicator"></span>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
