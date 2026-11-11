import { useState } from 'react';
import {
  Sparkles,
  Share2,
  Calendar,
  FileText,
  BarChart3,
  Upload,
  ShieldCheck,
  CheckCircle2,
  ArrowRight,
  ExternalLink,
  Layers,
  Zap,
  Clock,
  ChevronRight,
  Check,
  Activity,
  Send,
  Eye,
} from 'lucide-react';
import { SocialOrbitLogo } from '../components/SocialOrbitLogo';

export function LandingPage({ onNavigate }) {
  const [previewTab, setPreviewTab] = useState('posts');

  const scrollToSection = (id) => {
    const element = document.getElementById(id);
    if (element) {
      element.scrollIntoView({ behavior: 'smooth' });
    }
  };

  const supportedPlatforms = [
    { name: 'X / Twitter', tag: 'TWITTER', desc: 'Direct tweet & thread publishing' },
    { name: 'LinkedIn', tag: 'LINKEDIN', desc: 'Professional articles & company updates' },
    { name: 'Instagram', tag: 'INSTAGRAM', desc: 'Visual media & Reels scheduling' },
    { name: 'Facebook', tag: 'FACEBOOK', desc: 'Page announcements & audience reach' },
    { name: 'YouTube', tag: 'YOUTUBE', desc: 'Shorts & video metadata distribution' },
  ];

  const features = [
    {
      icon: Sparkles,
      title: 'AI Content Generation',
      description:
        'Generate high-engagement captions, hashtags, and tone-tailored copy using built-in Google Gemini AI.',
    },
    {
      icon: Share2,
      title: 'Unified Social Accounts',
      description:
        'Connect verified channels through native multi-tenant Zernio OAuth without browser extensions or manual tokens.',
    },
    {
      icon: Calendar,
      title: 'Visual Post Scheduling',
      description:
        'Plan upcoming campaigns with an intuitive scheduling pipeline and coordinated multi-platform release times.',
    },
    {
      icon: FileText,
      title: 'Content Management',
      description:
        'Draft, edit, organize, and filter content across states: Draft, Scheduled, Published, and Action Required.',
    },
    {
      icon: Upload,
      title: 'Media Asset Integration',
      description:
        'Attach high-resolution visuals and media assets with platform-ready previews before scheduling.',
    },
    {
      icon: BarChart3,
      title: 'Live Operational Dashboard',
      description:
        'Monitor active channels, recent queue velocity, and account connectivity in a clean, charcoal-styled console.',
    },
  ];

  const steps = [
    {
      number: '01',
      title: 'Connect Your Accounts',
      desc: 'Authenticate your profiles on X/Twitter, LinkedIn, Facebook, Instagram, and YouTube via official OAuth.',
    },
    {
      number: '02',
      title: 'Draft with Gemini AI',
      desc: 'Compose posts manually or prompt Gemini AI for platform-calibrated captions, tone adjustments, and hashtags.',
    },
    {
      number: '03',
      title: 'Schedule & Publish',
      desc: 'Set precise publishing dates or queue drafts. SocialOrbit handles multi-channel delivery automatically.',
    },
  ];

  const whyChooseUs = [
    {
      icon: ShieldCheck,
      title: 'Enterprise Security & Isolation',
      desc: 'Strict multi-tenant profile isolation, JWT session tokens, and encrypted credentials stored in Neon PostgreSQL.',
    },
    {
      icon: Zap,
      title: 'Authentic OAuth Integrations',
      desc: 'Direct platform authorizations powered by Zernio. Zero fake data, zero scraping, and no fragile workarounds.',
    },
    {
      icon: Sparkles,
      title: 'Integrated Gemini Intelligence',
      desc: 'Direct Google Gemini API integration built into your workspace. No external AI subscriptions required.',
    },
    {
      icon: Layers,
      title: 'Distraction-Free SaaS UI',
      desc: 'Purpose-built with clean light backgrounds and charcoal-grey accents designed for speed and productivity.',
    },
  ];

  return (
    <div className="landing-page-root">
      {/* 1. Sticky Navigation */}
      <header className="landing-nav-header">
        <div className="landing-nav-container">
          <div
            className="landing-brand"
            onClick={() => window.scrollTo({ top: 0, behavior: 'smooth' })}
            style={{ cursor: 'pointer' }}
          >
            <SocialOrbitLogo size={36} showWordmark={true} />
            <span className="brand-tag">SaaS</span>
          </div>

          <nav className="landing-nav-links">
            <button
              type="button"
              className="landing-nav-link"
              onClick={() => window.scrollTo({ top: 0, behavior: 'smooth' })}
            >
              Home
            </button>
            <button
              type="button"
              className="landing-nav-link"
              onClick={() => scrollToSection('features')}
            >
              Features
            </button>
            <button
              type="button"
              className="landing-nav-link"
              onClick={() => scrollToSection('how-it-works')}
            >
              How It Works
            </button>
            <button
              type="button"
              className="landing-nav-link"
              onClick={() => scrollToSection('preview')}
            >
              Dashboard
            </button>
            <button
              type="button"
              className="landing-nav-link"
              onClick={() => scrollToSection('about')}
            >
              About
            </button>
          </nav>

          <div className="landing-nav-actions">
            <button
              type="button"
              className="btn-ghost landing-btn-signin"
              onClick={() => onNavigate('/login')}
            >
              Sign In
            </button>
            <button
              type="button"
              className="btn-primary landing-btn-getstarted"
              onClick={() => onNavigate('/register')}
            >
              <span>Get Started</span>
              <ArrowRight size={15} />
            </button>
          </div>
        </div>
      </header>

      {/* 2. Hero Section */}
      <section className="landing-hero-section">
        <div className="landing-hero-container">
          <div className="landing-hero-content">
            <div className="landing-hero-pill">
              <span className="landing-pill-dot" />
              <span>Social Media Management • Unified & AI-Powered</span>
            </div>

            <h1 className="landing-hero-title">
              Manage Your Social Media. <br />
              <span className="landing-title-highlight">All in One Place.</span>
            </h1>

            <p className="landing-hero-subtitle">
              SocialOrbit gives creators, agencies, and marketing teams a unified command center to
              draft, schedule, and publish content across X, LinkedIn, Instagram, Facebook, and
              YouTube with integrated Google Gemini AI assistance.
            </p>

            <div className="landing-hero-actions">
              <button
                type="button"
                className="btn-primary landing-hero-cta"
                onClick={() => onNavigate('/register')}
              >
                <span>Get Started Free</span>
                <ArrowRight size={18} />
              </button>
              <button
                type="button"
                className="btn-secondary landing-hero-secondary"
                onClick={() => scrollToSection('features')}
              >
                <span>Explore Features</span>
              </button>
            </div>

            <div className="landing-hero-trust-row">
              <div className="trust-item">
                <Check size={16} className="trust-icon" />
                <span>Real Zernio OAuth</span>
              </div>
              <div className="trust-item">
                <Check size={16} className="trust-icon" />
                <span>Google Gemini AI</span>
              </div>
              <div className="trust-item">
                <Check size={16} className="trust-icon" />
                <span>Neon PostgreSQL</span>
              </div>
            </div>
          </div>

          {/* Hero Dashboard Preview Card */}
          <div className="landing-hero-visual">
            <div className="landing-mock-browser">
              <div className="mock-browser-header">
                <div className="mock-browser-dots">
                  <span className="dot dot-red" />
                  <span className="dot dot-yellow" />
                  <span className="dot dot-green" />
                </div>
                <div className="mock-browser-address">
                  <span>app.socialorbit.io/dashboard</span>
                </div>
              </div>

              <div className="mock-dashboard-body">
                <div className="mock-summary-grid">
                  <div className="mock-metric-card">
                    <span className="mock-metric-label">Total Posts</span>
                    <span className="mock-metric-val">28</span>
                    <span className="mock-metric-sub">Across 5 channels</span>
                  </div>
                  <div className="mock-metric-card">
                    <span className="mock-metric-label">Scheduled</span>
                    <span className="mock-metric-val">12</span>
                    <span className="mock-metric-sub">Queued for release</span>
                  </div>
                  <div className="mock-metric-card">
                    <span className="mock-metric-label">Published</span>
                    <span className="mock-metric-val">16</span>
                    <span className="mock-metric-sub">100% success rate</span>
                  </div>
                  <div className="mock-metric-card">
                    <span className="mock-metric-label">Connected</span>
                    <span className="mock-metric-val">5/5</span>
                    <span className="mock-metric-sub">OAuth Active</span>
                  </div>
                </div>

                <div className="mock-composer-preview">
                  <div className="mock-composer-head">
                    <div className="mock-ai-tag">
                      <Sparkles size={13} />
                      <span>Gemini AI Generated</span>
                    </div>
                    <span className="badge badge-scheduled">SCHEDULED</span>
                  </div>
                  <p className="mock-composer-text">
                    "Excited to unveil our new open-source social orchestration pipeline! Automated
                    publishing, visual scheduling, and unified OAuth. #SaaS #Productivity"
                  </p>
                  <div className="mock-composer-meta">
                    <div className="mock-channel-tags">
                      <span className="channel-tag">X (Twitter)</span>
                      <span className="channel-tag">LinkedIn</span>
                    </div>
                    <span className="mock-time">Scheduled for Tomorrow, 10:00 AM</span>
                  </div>
                </div>

                <div className="mock-preview-disclaimer">
                  <Activity size={13} />
                  <span>Interactive demonstration preview • Real OAuth & AI runtime</span>
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* 3. Platform Badges Bar */}
      <section className="landing-platforms-bar">
        <div className="landing-section-container">
          <p className="platforms-bar-label">
            Seamless multi-platform integration powered by official OAuth
          </p>
          <div className="platforms-row">
            {supportedPlatforms.map((p) => (
              <div key={p.tag} className="platform-pill-badge">
                <span className="platform-pill-name">{p.name}</span>
                <span className="platform-pill-status">Verified</span>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* 4. Features Section */}
      <section id="features" className="landing-section landing-features-section">
        <div className="landing-section-container">
          <div className="landing-section-header">
            <span className="landing-section-eyebrow">Powerful Capabilities</span>
            <h2 className="landing-section-title">
              Everything You Need to Manage Social Media
            </h2>
            <p className="landing-section-subtitle">
              SocialOrbit replaces fragmented social tools with a unified platform for drafting,
              optimizing, and scheduling multi-channel posts.
            </p>
          </div>

          <div className="landing-features-grid">
            {features.map((f, i) => {
              const Icon = f.icon;
              return (
                <div key={i} className="landing-feature-card">
                  <div className="landing-feature-icon-wrapper">
                    <Icon size={24} className="landing-feature-icon" />
                  </div>
                  <h3 className="landing-feature-title">{f.title}</h3>
                  <p className="landing-feature-desc">{f.description}</p>
                </div>
              );
            })}
          </div>
        </div>
      </section>

      {/* 5. How It Works Section */}
      <section id="how-it-works" className="landing-section landing-how-section">
        <div className="landing-section-container">
          <div className="landing-section-header">
            <span className="landing-section-eyebrow">Simple 3-Step Workflow</span>
            <h2 className="landing-section-title">How SocialOrbit Works</h2>
            <p className="landing-section-subtitle">
              From authentication to automated scheduling, your complete social content pipeline is
              streamlined in minutes.
            </p>
          </div>

          <div className="landing-steps-grid">
            {steps.map((s, i) => (
              <div key={i} className="landing-step-card">
                <div className="landing-step-number">{s.number}</div>
                <h3 className="landing-step-title">{s.title}</h3>
                <p className="landing-step-desc">{s.desc}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* 6. Dashboard Preview Section */}
      <section id="preview" className="landing-section landing-preview-section">
        <div className="landing-section-container">
          <div className="landing-section-header">
            <span className="landing-section-eyebrow">Product Experience</span>
            <h2 className="landing-section-title">Clean, Focused Dashboard Preview</h2>
            <p className="landing-section-subtitle">
              An uncluttered SaaS environment designed with high-contrast charcoal accents to keep
              your team focused on content.
            </p>
          </div>

          <div className="landing-full-preview-box">
            {/* Preview Toolbar */}
            <div className="preview-toolbar">
              <div className="preview-tabs">
                <button
                  type="button"
                  className={`preview-tab-btn ${previewTab === 'posts' ? 'active' : ''}`}
                  onClick={() => setPreviewTab('posts')}
                >
                  <FileText size={15} />
                  <span>Recent Content</span>
                </button>
                <button
                  type="button"
                  className={`preview-tab-btn ${previewTab === 'channels' ? 'active' : ''}`}
                  onClick={() => setPreviewTab('channels')}
                >
                  <Share2 size={15} />
                  <span>Channel Accounts</span>
                </button>
                <button
                  type="button"
                  className={`preview-tab-btn ${previewTab === 'metrics' ? 'active' : ''}`}
                  onClick={() => setPreviewTab('metrics')}
                >
                  <BarChart3 size={15} />
                  <span>Sample Analytics</span>
                </button>
              </div>

              <div className="sample-data-badge">
                <span className="sample-dot" />
                <span>Sample Interface Data</span>
              </div>
            </div>

            {/* Preview Body */}
            <div className="preview-content-area">
              {previewTab === 'posts' && (
                <div className="preview-posts-list">
                  <div className="preview-post-item">
                    <div className="preview-post-header">
                      <span className="channel-tag">X (TWITTER)</span>
                      <span className="badge badge-published">PUBLISHED</span>
                    </div>
                    <p className="preview-post-text">
                      "Announcing our developer platform release: native API keys, scheduled social
                      post pipelines, and real OAuth integration!"
                    </p>
                    <div className="preview-post-footer">
                      <span>Published Yesterday • 248 Impressions</span>
                      <span className="footer-tag">Live on X</span>
                    </div>
                  </div>

                  <div className="preview-post-item">
                    <div className="preview-post-header">
                      <span className="channel-tag">LINKEDIN</span>
                      <span className="badge badge-scheduled">SCHEDULED</span>
                    </div>
                    <p className="preview-post-text">
                      "How engineering teams reduce context switching: 3 key strategies for unified
                      content distribution and AI captioning."
                    </p>
                    <div className="preview-post-footer">
                      <span>Scheduled for Friday, 09:30 AM</span>
                      <span className="footer-tag">Queued</span>
                    </div>
                  </div>

                  <div className="preview-post-item">
                    <div className="preview-post-header">
                      <span className="channel-tag">INSTAGRAM</span>
                      <span className="badge badge-draft">DRAFT</span>
                    </div>
                    <p className="preview-post-text">
                      "Behind the scenes of our UI refactor: Charcoal-grey typography and clean light
                      backgrounds. #ProductDesign #UI"
                    </p>
                    <div className="preview-post-footer">
                      <span>Saved 2 hours ago • Draft</span>
                      <span className="footer-tag">Draft</span>
                    </div>
                  </div>
                </div>
              )}

              {previewTab === 'channels' && (
                <div className="preview-channels-grid">
                  <div className="preview-channel-card">
                    <div className="channel-card-top">
                      <span className="channel-name">X (Twitter)</span>
                      <span className="channel-status-badge connected">Connected</span>
                    </div>
                    <p className="channel-handle">@socialorbit_hq</p>
                    <span className="channel-type">OAuth 2.0 PKCE • Active</span>
                  </div>

                  <div className="preview-channel-card">
                    <div className="channel-card-top">
                      <span className="channel-name">LinkedIn Page</span>
                      <span className="channel-status-badge connected">Connected</span>
                    </div>
                    <p className="channel-handle">SocialOrbit Technologies</p>
                    <span className="channel-type">OAuth 2.0 • Active</span>
                  </div>

                  <div className="preview-channel-card">
                    <div className="channel-card-top">
                      <span className="channel-name">Instagram Business</span>
                      <span className="channel-status-badge connected">Connected</span>
                    </div>
                    <p className="channel-handle">@socialorbit.app</p>
                    <span className="channel-type">Meta Graph API • Active</span>
                  </div>

                  <div className="preview-channel-card">
                    <div className="channel-card-top">
                      <span className="channel-name">YouTube Channel</span>
                      <span className="channel-status-badge connected">Connected</span>
                    </div>
                    <p className="channel-handle">SocialOrbit Official</p>
                    <span className="channel-type">Google OAuth • Active</span>
                  </div>
                </div>
              )}

              {previewTab === 'metrics' && (
                <div className="preview-metrics-panel">
                  <div className="metrics-disclaimer-banner">
                    <span>
                      Notice: The analytics below represent sample visualization metrics for
                      demonstration purposes.
                    </span>
                  </div>
                  <div className="sample-metrics-grid">
                    <div className="sample-metric-box">
                      <span className="sample-metric-title">Weekly Queue Velocity</span>
                      <span className="sample-metric-num">32 Posts</span>
                      <div className="sample-progress-bar">
                        <div className="sample-progress-fill" style={{ width: '78%' }} />
                      </div>
                    </div>
                    <div className="sample-metric-box">
                      <span className="sample-metric-title">Publishing Success</span>
                      <span className="sample-metric-num">99.4%</span>
                      <div className="sample-progress-bar">
                        <div className="sample-progress-fill" style={{ width: '99%' }} />
                      </div>
                    </div>
                    <div className="sample-metric-box">
                      <span className="sample-metric-title">AI Assisted Copy</span>
                      <span className="sample-metric-num">68%</span>
                      <div className="sample-progress-bar">
                        <div className="sample-progress-fill" style={{ width: '68%' }} />
                      </div>
                    </div>
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>
      </section>

      {/* 7. Why SocialOrbit Section */}
      <section id="about" className="landing-section landing-why-section">
        <div className="landing-section-container">
          <div className="landing-section-header">
            <span className="landing-section-eyebrow">Why SocialOrbit</span>
            <h2 className="landing-section-title">Built for Reliability & Speed</h2>
            <p className="landing-section-subtitle">
              Engineered with clean architectural principles to ensure your social presence remains
              safe, scalable, and uninterrupted.
            </p>
          </div>

          <div className="landing-why-grid">
            {whyChooseUs.map((w, i) => {
              const Icon = w.icon;
              return (
                <div key={i} className="landing-why-card">
                  <div className="landing-why-icon-box">
                    <Icon size={22} className="why-icon" />
                  </div>
                  <h3 className="landing-why-title">{w.title}</h3>
                  <p className="landing-why-desc">{w.desc}</p>
                </div>
              );
            })}
          </div>
        </div>
      </section>

      {/* 8. Final Call to Action */}
      <section className="landing-cta-section">
        <div className="landing-cta-container">
          <div className="landing-cta-box">
            <h2 className="landing-cta-title">
              Ready to Streamline Your Social Media Workflow?
            </h2>
            <p className="landing-cta-subtitle">
              Create an account in seconds to connect your verified channels, generate platform-tuned
              captions, and manage scheduled posts from one dashboard.
            </p>
            <div className="landing-cta-actions">
              <button
                type="button"
                className="btn-primary landing-cta-primary-btn"
                onClick={() => onNavigate('/register')}
              >
                <span>Get Started Now</span>
                <ArrowRight size={18} />
              </button>
              <button
                type="button"
                className="btn-secondary landing-cta-secondary-btn"
                onClick={() => onNavigate('/login')}
              >
                <span>Sign In to SocialOrbit</span>
              </button>
            </div>
          </div>
        </div>
      </section>

      {/* 9. Footer */}
      <footer className="landing-footer">
        <div className="landing-footer-container">
          <div className="landing-footer-top">
            <div className="footer-brand-col">
              <div
                className="footer-brand"
                onClick={() => window.scrollTo({ top: 0, behavior: 'smooth' })}
                style={{ cursor: 'pointer' }}
              >
                <SocialOrbitLogo size={32} showWordmark={true} />
              </div>
              <p className="footer-tagline">
                Unified social media management with Zernio OAuth integrations and Google Gemini
                AI copy assistance.
              </p>
            </div>

            <div className="footer-links-col">
              <h4 className="footer-heading">Platform</h4>
              <ul className="footer-list">
                <li>
                  <button type="button" onClick={() => scrollToSection('features')}>
                    Features
                  </button>
                </li>
                <li>
                  <button type="button" onClick={() => scrollToSection('how-it-works')}>
                    How It Works
                  </button>
                </li>
                <li>
                  <button type="button" onClick={() => scrollToSection('preview')}>
                    Dashboard Preview
                  </button>
                </li>
                <li>
                  <button type="button" onClick={() => scrollToSection('about')}>
                    Why SocialOrbit
                  </button>
                </li>
              </ul>
            </div>

            <div className="footer-links-col">
              <h4 className="footer-heading">Account</h4>
              <ul className="footer-list">
                <li>
                  <button type="button" onClick={() => onNavigate('/login')}>
                    Sign In
                  </button>
                </li>
                <li>
                  <button type="button" onClick={() => onNavigate('/register')}>
                    Create Account
                  </button>
                </li>
                <li>
                  <button type="button" onClick={() => onNavigate('/login')}>
                    Console Access
                  </button>
                </li>
              </ul>
            </div>

            <div className="footer-links-col">
              <h4 className="footer-heading">Legal & Contact</h4>
              <ul className="footer-list">
                <li>
                  <span className="footer-placeholder-link">Terms of Service (Placeholder)</span>
                </li>
                <li>
                  <span className="footer-placeholder-link">Privacy Policy (Placeholder)</span>
                </li>
                <li>
                  <span className="footer-placeholder-link">Security Overview</span>
                </li>
                <li>
                  <span className="footer-placeholder-link">Support & Docs (Placeholder)</span>
                </li>
              </ul>
            </div>
          </div>

          <div className="landing-footer-bottom">
            <p className="footer-copy">
              © {new Date().getFullYear()} SocialOrbit. All rights reserved.
            </p>
            <div className="footer-badges">
              <span className="footer-tech-tag">React 19</span>
              <span className="footer-tech-tag">Spring Boot</span>
              <span className="footer-tech-tag">Zernio OAuth</span>
              <span className="footer-tech-tag">Gemini AI</span>
            </div>
          </div>
        </div>
      </footer>
    </div>
  );
}
export default LandingPage;
