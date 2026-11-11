export function SocialOrbitLogo({ size = 36, showWordmark = false, className = '' }) {
  const iconSize = size;
  const height = iconSize;

  return (
    <div className={`socialorbit-brand ${className}`} style={{ display: 'inline-flex', alignItems: 'center', gap: '10px' }}>
      <svg
        width={iconSize}
        height={height}
        viewBox="0 0 48 48"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        className="socialorbit-logo-svg"
        role="img"
        aria-label="SocialOrbit Logo"
      >
        {/* Outer Circular Glow / Boundary Ring */}
        <circle
          cx="24"
          cy="24"
          r="21.5"
          stroke="#111827"
          strokeWidth="1.25"
          strokeDasharray="2 3"
          opacity="0.35"
        />

        {/* Primary Elliptical Orbit (Tilted -28deg) */}
        <ellipse
          cx="24"
          cy="24"
          rx="20"
          ry="7.5"
          transform="rotate(-28 24 24)"
          stroke="#111827"
          strokeWidth="2.2"
        />

        {/* Secondary Elliptical Orbit (Tilted +38deg, Intersecting) */}
        <ellipse
          cx="24"
          cy="24"
          rx="19"
          ry="7"
          transform="rotate(38 24 24)"
          stroke="#374151"
          strokeWidth="1.75"
        />

        {/* Core Planetary Hub (Central Unified Platform) */}
        <circle cx="24" cy="24" r="5.5" fill="#111827" />
        <circle cx="24" cy="24" r="2.2" fill="#ffffff" />

        {/* Orbital Social Nodes (Connected Channels revolving in orbit) */}
        {/* Node 1: On primary orbit (top-right) */}
        <circle cx="39.5" cy="15.5" r="3.2" fill="#111827" />
        <circle cx="39.5" cy="15.5" r="1.3" fill="#ffffff" />

        {/* Node 2: On primary orbit (bottom-left) */}
        <circle cx="8.5" cy="32.5" r="2.6" fill="#374151" />

        {/* Node 3: On secondary orbit (top-left) */}
        <circle cx="11.5" cy="14" r="3" fill="#111827" />
        <circle cx="11.5" cy="14" r="1.2" fill="#ffffff" />

        {/* Node 4: On secondary orbit (bottom-right) */}
        <circle cx="36.5" cy="34" r="2.6" fill="#374151" />
      </svg>

      {showWordmark && (
        <span
          className="socialorbit-wordmark"
          style={{
            display: 'inline-flex',
            alignItems: 'baseline',
            fontWeight: 700,
            fontSize: `${Math.round(size * 0.58)}px`,
            letterSpacing: '-0.03em',
            color: '#111827',
            fontFamily: '-apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif',
            userSelect: 'none',
          }}
        >
          <span>Social</span>
          <span style={{ color: '#4b5563', fontWeight: 600, marginLeft: '1px' }}>Orbit</span>
        </span>
      )}
    </div>
  );
}

export default SocialOrbitLogo;
