import { useState, useEffect, useCallback, useRef } from 'react';
import {
  Share2,
  RefreshCw,
  AlertCircle,
  CheckCircle2,
  ExternalLink,
  Trash2,
  Info,
} from 'lucide-react';
import { socialApi } from '../api/socialApi';

export function AccountsPage() {
  const [accounts, setAccounts] = useState([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);
  const [connectingPlatform, setConnectingPlatform] = useState(null);
  const popupPollRef = useRef(null);
  const isSyncingRef = useRef(false);

  const supportedPlatforms = [
    {
      id: 'TWITTER',
      name: 'X (Twitter)',
      description: 'Publish tweets, threads and media directly to your X timeline.',
    },
    {
      id: 'LINKEDIN',
      name: 'LinkedIn',
      description: 'Share professional updates and articles to your profile or company page.',
    },
    {
      id: 'FACEBOOK',
      name: 'Facebook Pages',
      description: 'Post text, announcements and media to managed Facebook Pages.',
    },
    {
      id: 'INSTAGRAM',
      name: 'Instagram Business',
      description: 'Publish feed photos, reels and captions to business Instagram accounts.',
    },
    {
      id: 'YOUTUBE',
      name: 'YouTube',
      description: 'Upload shorts and video metadata to your YouTube channel.',
    },
  ];

  const fetchAccounts = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const data = await socialApi.getAccounts();
      setAccounts(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || 'Failed to load connected accounts');
    } finally {
      setIsLoading(false);
    }
  }, []);

  const syncAccounts = useCallback(async () => {
    if (isSyncingRef.current) return;
    isSyncingRef.current = true;
    setIsLoading(true);
    setError(null);
    try {
      const updated = await socialApi.syncAccounts();
      setAccounts(Array.isArray(updated) ? updated : []);
    } catch (err) {
      setError(err.message || 'Failed to synchronize social accounts');
    } finally {
      setIsLoading(false);
      isSyncingRef.current = false;
    }
  }, []);

  useEffect(() => {
    fetchAccounts();

    // Check for OAuth return parameters on mount
    const params = new URLSearchParams(window.location.search);
    const hasConnected = params.get('connected');
    const oauthError = params.get('error');

    if (hasConnected !== null || oauthError !== null) {
      const cleanUrl = window.location.pathname + (window.location.hash || '');
      window.history.replaceState({}, document.title, cleanUrl);

      if (oauthError) {
        setError('OAuth connection failed or was cancelled. Please try again.');
      } else if (hasConnected === 'true') {
        syncAccounts();
      }
    }

    return () => {
      if (popupPollRef.current) {
        clearInterval(popupPollRef.current);
        popupPollRef.current = null;
      }
    };
  }, [fetchAccounts, syncAccounts]);

  const handleConnect = async (platformId) => {
    setConnectingPlatform(platformId);
    setError(null);
    try {
      const response = await socialApi.getConnectUrl(platformId);
      if (response && response.authUrl) {
        const popup = window.open(
          response.authUrl,
          'SocialOrbit_OAuth',
          'width=600,height=700,status=no,toolbar=no,menubar=no'
        );

        if (!popup || popup.closed || typeof popup.closed === 'undefined') {
          setError(
            'Pop-up window was blocked by the browser. Please allow pop-ups for SocialOrbit to complete account connection.'
          );
          setConnectingPlatform(null);
          return;
        }

        if (popupPollRef.current) {
          clearInterval(popupPollRef.current);
        }

        popupPollRef.current = setInterval(() => {
          try {
            if (popup.closed) {
              clearInterval(popupPollRef.current);
              popupPollRef.current = null;
              setConnectingPlatform(null);
              syncAccounts();
            }
          } catch {
            // Ignore cross-origin access limitations while popup navigates external OAuth
          }
        }, 1000);
      } else {
        throw new Error('OAuth authorization URL was not returned by the backend.');
      }
    } catch (err) {
      setError(err.message || `Unable to initiate connection for ${platformId}.`);
      setConnectingPlatform(null);
    }
  };

  const handleDisconnect = async (id, accountName) => {
    if (!window.confirm(`Disconnect ${accountName}?`)) return;
    try {
      await socialApi.disconnectAccount(id);
      setAccounts((prev) => prev.filter((a) => a.id !== id));
    } catch (err) {
      setError(err.message || 'Failed to disconnect account');
    }
  };

  return (
    <div className="page-content">
      <div className="page-header-row">
        <div>
          <h2 className="page-heading">Social Media Integrations</h2>
          <p className="page-subheading">
            Connect verified accounts via Zernio unified OAuth infrastructure
          </p>
        </div>
        <button className="btn-ghost" onClick={fetchAccounts} title="Refresh accounts">
          <RefreshCw size={16} className={isLoading ? 'spinner' : ''} />
        </button>
      </div>

      <div className="info-banner">
        <Info size={18} />
        <div>
          <strong>Unified Social Infrastructure (Zernio):</strong> Account connections utilize native
          platform OAuth through Zernio. Real social connections require an active{' '}
          <code>ZERNIO_API_KEY</code> in the backend environment.
        </div>
      </div>

      {error && (
        <div className="error-banner">
          <AlertCircle size={16} />
          <span>{error}</span>
        </div>
      )}

      <div className="platforms-grid">
        {supportedPlatforms.map((platform) => {
          const connectedAccount = accounts.find(
            (acc) => acc.platform?.toUpperCase() === platform.id
          );
          const isConnected = !!connectedAccount;
          const isConnecting = connectingPlatform === platform.id;

          return (
            <div
              key={platform.id}
              className={`platform-card ${isConnected ? 'platform-card-connected' : ''}`}
            >
              <div className="platform-card-header">
                <div className="platform-brand">
                  <div className="platform-icon-circle">
                    <Share2 size={18} />
                  </div>
                  <div>
                    <h3 className="platform-name">{platform.name}</h3>
                    <span className="platform-id-pill">{platform.id}</span>
                  </div>
                </div>

                {isConnected ? (
                  <span className="connection-badge-active">
                    <CheckCircle2 size={14} />
                    <span>Connected</span>
                  </span>
                ) : (
                  <span className="connection-badge-inactive">Not Connected</span>
                )}
              </div>

              <p className="platform-description">{platform.description}</p>

              {isConnected && (
                <div className="connected-account-box">
                  <div className="connected-avatar">
                    {connectedAccount.accountName?.charAt(0) || 'A'}
                  </div>
                  <div className="connected-details">
                    <span className="connected-name">{connectedAccount.accountName}</span>
                    <span className="connected-date">
                      {connectedAccount.createdAt ? `Linked ${new Date(connectedAccount.createdAt).toLocaleDateString()}` : 'Connected'}
                    </span>
                  </div>
                </div>
              )}

              <div className="platform-card-footer">
                {isConnected ? (
                  <div style={{ display: 'flex', gap: '0.5rem', width: '100%' }}>
                    <button
                      className="btn-primary btn-sm"
                      style={{ flex: 1 }}
                      onClick={() => handleConnect(platform.id)}
                      disabled={isConnecting}
                      title={`Reconnect ${platform.name} via OAuth`}
                    >
                      {isConnecting ? (
                        <>
                          <RefreshCw size={14} className="spinner" />
                          <span>Connecting...</span>
                        </>
                      ) : (
                        <>
                          <RefreshCw size={14} />
                          <span>Reconnect</span>
                        </>
                      )}
                    </button>
                    <button
                      className="btn-danger-outline btn-sm"
                      onClick={() => handleDisconnect(connectedAccount.id, connectedAccount.accountName)}
                      title={`Disconnect ${platform.name}`}
                    >
                      <Trash2 size={14} />
                      <span>Disconnect</span>
                    </button>
                  </div>
                ) : (
                  <button
                    className="btn-primary btn-sm"
                    onClick={() => handleConnect(platform.id)}
                    disabled={isConnecting}
                  >
                    {isConnecting ? (
                      <>
                        <RefreshCw size={14} className="spinner" />
                        <span>Connecting...</span>
                      </>
                    ) : (
                      <>
                        <span>Connect</span>
                        <ExternalLink size={14} />
                      </>
                    )}
                  </button>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
