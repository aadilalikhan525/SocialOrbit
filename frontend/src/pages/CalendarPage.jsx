import { useState, useEffect, useCallback } from 'react';
import { Calendar, Clock, Plus, RefreshCw, AlertCircle } from 'lucide-react';
import { postApi } from '../api/postApi';
import { StatusBadge } from '../components/StatusBadge';

export function CalendarPage({ onOpenCreateModal }) {
  const [scheduledPosts, setScheduledPosts] = useState([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);

  const fetchScheduled = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const data = await postApi.getPosts('SCHEDULED');
      const list = Array.isArray(data) ? data : data.content || [];
      const sorted = list.sort((a, b) => new Date(a.scheduledAt) - new Date(b.scheduledAt));
      setScheduledPosts(sorted);
    } catch (err) {
      setError(err.message || 'Failed to load scheduled queue');
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchScheduled();
  }, [fetchScheduled]);

  return (
    <div className="page-content">
      <div className="page-header-row">
        <div>
          <h2 className="page-heading">Publishing Calendar</h2>
          <p className="page-subheading">Chronological queue of upcoming automated releases</p>
        </div>
        <div className="page-actions-group">
          <button className="btn-ghost" onClick={fetchScheduled} title="Refresh calendar">
            <RefreshCw size={16} className={isLoading ? 'spinner' : ''} />
          </button>
          <button className="btn-primary" onClick={onOpenCreateModal}>
            <Plus size={16} />
            <span>Schedule Post</span>
          </button>
        </div>
      </div>

      {error && (
        <div className="error-banner">
          <AlertCircle size={16} />
          <span>{error}</span>
        </div>
      )}

      {isLoading ? (
        <div className="loading-card">
          <RefreshCw size={24} className="spinner" />
          <p>Loading scheduled calendar...</p>
        </div>
      ) : scheduledPosts.length === 0 ? (
        <div className="empty-card">
          <Calendar size={40} className="empty-icon" />
          <h3>No posts scheduled</h3>
          <p>
            When you schedule content with a future timestamp, it will appear here in chronological
            order and trigger automatically via the Spring scheduler.
          </p>
          <button className="btn-primary" onClick={onOpenCreateModal}>
            <Plus size={16} />
            <span>Schedule First Post</span>
          </button>
        </div>
      ) : (
        <div className="timeline-container">
          {scheduledPosts.map((post, idx) => {
            const dateObj = new Date(post.scheduledAt);
            const dateStr = dateObj.toLocaleDateString(undefined, {
              weekday: 'short',
              month: 'short',
              day: 'numeric',
              year: 'numeric',
            });
            const timeStr = dateObj.toLocaleTimeString(undefined, {
              hour: '2-digit',
              minute: '2-digit',
            });

            return (
              <div key={post.id || idx} className="timeline-node">
                <div className="timeline-marker">
                  <div className="marker-dot"></div>
                  <div className="marker-line"></div>
                </div>

                <div className="timeline-content-card">
                  <div className="timeline-header">
                    <div className="timeline-datetime">
                      <Clock size={15} />
                      <span className="timeline-date">{dateStr}</span>
                      <span className="timeline-time">{timeStr}</span>
                    </div>
                    <StatusBadge status={post.status} />
                  </div>

                  <p className="timeline-text">{post.content}</p>

                  <div className="timeline-footer">
                    <div className="target-platforms-list">
                      {post.targetPlatforms ? (
                        post.targetPlatforms.split(',').filter(Boolean).map((p) => (
                          <span key={p} className="platform-tag">
                            {p.trim()}
                          </span>
                        ))
                      ) : (
                        <span className="platform-tag-none">Direct Release</span>
                      )}
                    </div>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
