export function StatusBadge({ status }) {
  const normalized = (status || 'DRAFT').toUpperCase();

  const styles = {
    DRAFT: 'status-draft',
    SCHEDULED: 'status-scheduled',
    PROCESSING: 'status-processing',
    PUBLISHED: 'status-published',
    FAILED: 'status-failed',
  };

  const labels = {
    DRAFT: 'Draft',
    SCHEDULED: 'Scheduled',
    PROCESSING: 'Processing',
    PUBLISHED: 'Published',
    FAILED: 'Failed',
  };

  const className = styles[normalized] || 'status-draft';
  const label = labels[normalized] || normalized;

  return (
    <span className={`status-badge ${className}`}>
      <span className="status-dot"></span>
      {label}
    </span>
  );
}
