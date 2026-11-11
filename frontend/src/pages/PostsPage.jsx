import { useState, useEffect, useCallback } from 'react';
import {
  Plus,
  RefreshCw,
  Search,
  Trash2,
  Send,
  AlertCircle,
  FileText,
  Clock,
  Sparkles,
  Loader2,
} from 'lucide-react';
import { postApi } from '../api/postApi';
import { StatusBadge } from '../components/StatusBadge';

export function PostsPage({ onOpenCreateModal, onOpenAiModal }) {
  const [posts, setPosts] = useState([]);
  const [filterStatus, setFilterStatus] = useState('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);
  const [actionInProgress, setActionInProgress] = useState(null);

  const fetchPosts = useCallback(async (clearError = true) => {
    setIsLoading(true);
    if (clearError) {
      setError(null);
    }
    try {
      const data = await postApi.getPosts(filterStatus === 'ALL' ? '' : filterStatus);
      const postList = Array.isArray(data) ? data : data.content || [];
      setPosts(postList);
    } catch (err) {
      setError(err.message || 'Failed to retrieve posts from backend');
    } finally {
      setIsLoading(false);
    }
  }, [filterStatus]);

  useEffect(() => {
    fetchPosts();
  }, [fetchPosts]);

  const handleDelete = async (id) => {
    if (!window.confirm('Are you sure you want to delete this post?')) return;
    setActionInProgress(id);
    setError(null);
    try {
      await postApi.deletePost(id);
      setPosts((prev) => prev.filter((p) => p.id !== id));
    } catch (err) {
      setError(err.message || 'Failed to delete post');
    } finally {
      setActionInProgress(null);
    }
  };

  const handlePublishNow = async (id) => {
    setActionInProgress(id);
    setError(null);
    try {
      const updated = await postApi.publishNow(id);
      setPosts((prev) => prev.map((p) => (p.id === id ? updated : p)));
    } catch (err) {
      setError(err.message || 'Publishing failed. Please check Zernio configuration.');
      await fetchPosts(false);
    } finally {
      setActionInProgress(null);
    }
  };

  const handleSyncStatus = async (id) => {
    setActionInProgress(id);
    setError(null);
    try {
      const updated = await postApi.syncPostStatus(id);
      setPosts((prev) => prev.map((p) => (p.id === id ? updated : p)));
    } catch (err) {
      setError(err.message || 'Status sync failed.');
      await fetchPosts(false);
    } finally {
      setActionInProgress(null);
    }
  };

  const filteredPosts = posts.filter((post) => {
    if (!searchQuery) return true;
    return post.content?.toLowerCase().includes(searchQuery.toLowerCase());
  });

  const statuses = [
    { id: 'ALL', label: 'All Posts' },
    { id: 'DRAFT', label: 'Drafts' },
    { id: 'SCHEDULED', label: 'Scheduled' },
    { id: 'PROCESSING', label: 'Processing' },
    { id: 'PUBLISHED', label: 'Published' },
    { id: 'FAILED', label: 'Failed' },
  ];

  return (
    <div className="page-content">
      {/* Top Header Bar */}
      <div className="page-header-row">
        <div>
          <h2 className="page-heading">Content Library</h2>
          <p className="page-subheading">Create, schedule and inspect multi-platform posts</p>
        </div>
        <div className="page-actions-group">
          <button className="btn-secondary" onClick={onOpenAiModal}>
            <Sparkles size={16} />
            <span>Generate Caption</span>
          </button>
          <button className="btn-primary" onClick={onOpenCreateModal}>
            <Plus size={16} />
            <span>New Post</span>
          </button>
        </div>
      </div>

      {/* Filter and Search Bar */}
      <div className="posts-filter-bar">
        <div className="status-tabs">
          {statuses.map((tab) => (
            <button
              key={tab.id}
              className={`status-tab-btn ${filterStatus === tab.id ? 'active' : ''}`}
              onClick={() => setFilterStatus(tab.id)}
            >
              {tab.label}
            </button>
          ))}
        </div>

        <div className="search-and-refresh">
          <div className="search-input-box">
            <Search size={16} className="search-icon" />
            <input
              type="text"
              placeholder="Filter by keyword..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              className="search-input"
            />
          </div>
          <button className="btn-ghost" onClick={fetchPosts} title="Refresh posts">
            <RefreshCw size={16} className={isLoading ? 'spinner' : ''} />
          </button>
        </div>
      </div>

      {error && (
        <div className="error-banner">
          <AlertCircle size={16} />
          <span>{error}</span>
        </div>
      )}

      {/* Posts List */}
      <div className="posts-container">
        {isLoading ? (
          <div className="loading-card">
            <RefreshCw size={24} className="spinner" />
            <p>Loading posts...</p>
          </div>
        ) : filteredPosts.length === 0 ? (
          <div className="empty-card">
            <FileText size={40} className="empty-icon" />
            <h3>No posts found</h3>
            <p>
              {filterStatus !== 'ALL'
                ? `No posts found with status '${filterStatus}'.`
                : 'Your content library is currently empty. Start drafting your first post!'}
            </p>
            <button className="btn-primary" onClick={onOpenCreateModal}>
              <Plus size={16} />
              <span>Compose Post</span>
            </button>
          </div>
        ) : (
          <div className="posts-grid">
            {filteredPosts.map((post) => (
              <div key={post.id} className="post-card">
                <div className="post-card-header">
                  <StatusBadge status={post.status} />
                  <div className="post-card-dates">
                    {post.scheduledAt && (
                      <span className="post-time-indicator" title="Scheduled time">
                        <Clock size={12} />
                        {new Date(post.scheduledAt).toLocaleString(undefined, {
                          month: 'short',
                          day: 'numeric',
                          hour: '2-digit',
                          minute: '2-digit',
                        })}
                      </span>
                    )}
                    {post.publishedAt && (
                      <span className="post-time-indicator" title="Published time">
                        Published {new Date(post.publishedAt).toLocaleDateString()}
                      </span>
                    )}
                  </div>
                </div>

                <div className="post-card-body">
                  <p className="post-content-text">{post.content}</p>
                  {post.mediaUrl && (
                    <div className="post-media-preview">
                      <span className="media-url-pill">Media: {post.mediaUrl}</span>
                    </div>
                  )}
                </div>

                {post.status === 'FAILED' && post.errorMessage && (
                  <div className="post-error-banner">
                    <AlertCircle size={14} />
                    <span>{post.errorMessage}</span>
                  </div>
                )}

                <div className="post-card-footer">
                  <div className="target-platforms-list">
                    {post.targetPlatforms ? (
                      post.targetPlatforms.split(',').filter(Boolean).map((p) => (
                        <span key={p} className="platform-tag">
                          {p.trim()}
                        </span>
                      ))
                    ) : (
                      <span className="platform-tag-none">No platform chosen</span>
                    )}
                  </div>

                  <div className="post-actions-buttons">
                    {post.status === 'PROCESSING' ? (
                      <button
                        className="btn-action-publish"
                        onClick={() => handleSyncStatus(post.id)}
                        disabled={actionInProgress === post.id}
                        title="Check latest status from Zernio"
                      >
                        {actionInProgress === post.id ? (
                          <>
                            <Loader2 size={14} className="spinner" />
                            <span>Syncing...</span>
                          </>
                        ) : (
                          <>
                            <RefreshCw size={14} />
                            <span>Sync Status</span>
                          </>
                        )}
                      </button>
                    ) : post.status !== 'PUBLISHED' ? (
                      <button
                        className="btn-action-publish"
                        onClick={() => handlePublishNow(post.id)}
                        disabled={actionInProgress === post.id}
                        title="Publish immediately via Zernio"
                      >
                        {actionInProgress === post.id ? (
                          <>
                            <Loader2 size={14} className="spinner" />
                            <span>Publishing...</span>
                          </>
                        ) : (
                          <>
                            <Send size={14} />
                            <span>Publish</span>
                          </>
                        )}
                      </button>
                    ) : null}
                    <button
                      className="btn-action-delete"
                      onClick={() => handleDelete(post.id)}
                      disabled={actionInProgress === post.id}
                      title="Delete post"
                    >
                      <Trash2 size={14} />
                    </button>
                  </div>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
