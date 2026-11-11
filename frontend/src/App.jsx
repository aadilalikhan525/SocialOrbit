import { useState, useEffect } from 'react';
import { useAuth } from './context/AuthContext';
import { LandingPage } from './pages/LandingPage';
import { AuthPage } from './pages/AuthPage';
import { Dashboard } from './pages/Dashboard';
import { PostsPage } from './pages/PostsPage';
import { CalendarPage } from './pages/CalendarPage';
import { AccountsPage } from './pages/AccountsPage';
import { AiPage } from './pages/AiPage';
import { SettingsPage } from './pages/SettingsPage';
import { Sidebar } from './components/Sidebar';
import { Navbar } from './components/Navbar';
import { CreatePostModal } from './components/CreatePostModal';
import { AiAssistantModal } from './components/AiAssistantModal';
import { Loader2 } from 'lucide-react';
import { SocialOrbitLogo } from './components/SocialOrbitLogo';

export default function App() {
  const { isAuthenticated, isLoading } = useAuth();
  const [currentPath, setCurrentPath] = useState(() => window.location.pathname || '/');
  const [currentTab, setCurrentTab] = useState('dashboard');
  const [isMobileOpen, setIsMobileOpen] = useState(false);

  // Sync browser back and forward history
  useEffect(() => {
    const handlePopState = () => {
      setCurrentPath(window.location.pathname || '/');
    };
    window.addEventListener('popstate', handlePopState);
    return () => window.removeEventListener('popstate', handlePopState);
  }, []);

  const navigate = (path) => {
    if (window.location.pathname !== path) {
      window.history.pushState({}, '', path);
      setCurrentPath(path);
    }
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  // When authenticated, normalize URL if currently on /login or /register
  useEffect(() => {
    if (isAuthenticated && (currentPath === '/login' || currentPath === '/register')) {
      window.history.replaceState({}, '', '/');
      setCurrentPath('/');
    }
  }, [isAuthenticated, currentPath]);

  // Modals state
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
  const [isAiModalOpen, setIsAiModalOpen] = useState(false);
  const [composerInitialContent, setComposerInitialContent] = useState('');
  const [composerInitialPlatform, setComposerInitialPlatform] = useState('');
  const [refreshTrigger, setRefreshTrigger] = useState(0);

  const handleOpenCreateWithContent = (content, platform) => {
    setComposerInitialContent(content);
    setComposerInitialPlatform(platform);
    setIsCreateModalOpen(true);
  };

  const handlePostCreated = () => {
    setRefreshTrigger((prev) => prev + 1);
  };

  if (isLoading) {
    return (
      <div className="app-loading-screen">
        <div style={{ marginBottom: '16px' }}>
          <SocialOrbitLogo size={48} showWordmark={true} />
        </div>
        <div className="loading-spinner-box">
          <Loader2 size={24} className="spinner" />
          <span>Initializing workspace session...</span>
        </div>
      </div>
    );
  }

  // Unauthenticated routing:
  // - /login -> Login view
  // - /register -> Register view
  // - / -> Public SaaS Landing Page
  if (!isAuthenticated) {
    if (currentPath === '/login') {
      return <AuthPage initialMode="login" onNavigate={navigate} />;
    }
    if (currentPath === '/register') {
      return <AuthPage initialMode="register" onNavigate={navigate} />;
    }
    return <LandingPage onNavigate={navigate} />;
  }

  // Authenticated Dashboard Layout
  return (
    <div className="app-layout">
      <Sidebar
        currentTab={currentTab}
        setCurrentTab={setCurrentTab}
        isMobileOpen={isMobileOpen}
        setIsMobileOpen={setIsMobileOpen}
      />

      <div className="app-main-area">
        <Navbar
          currentTab={currentTab}
          onOpenCreateModal={() => {
            setComposerInitialContent('');
            setComposerInitialPlatform('');
            setIsCreateModalOpen(true);
          }}
          onOpenAiModal={() => setIsAiModalOpen(true)}
          setIsMobileOpen={setIsMobileOpen}
        />

        <main className="app-page-wrapper">
          {currentTab === 'dashboard' && (
            <Dashboard
              key={refreshTrigger}
              onNavigate={setCurrentTab}
              onOpenCreateModal={() => {
                setComposerInitialContent('');
                setComposerInitialPlatform('');
                setIsCreateModalOpen(true);
              }}
              onOpenAiModal={() => setIsAiModalOpen(true)}
            />
          )}

          {currentTab === 'posts' && (
            <PostsPage
              key={refreshTrigger}
              onOpenCreateModal={() => {
                setComposerInitialContent('');
                setComposerInitialPlatform('');
                setIsCreateModalOpen(true);
              }}
              onOpenAiModal={() => setIsAiModalOpen(true)}
            />
          )}

          {currentTab === 'calendar' && (
            <CalendarPage
              key={refreshTrigger}
              onOpenCreateModal={() => {
                setComposerInitialContent('');
                setComposerInitialPlatform('');
                setIsCreateModalOpen(true);
              }}
            />
          )}

          {currentTab === 'accounts' && <AccountsPage key={refreshTrigger} />}

          {currentTab === 'ai' && (
            <AiPage
              onUseInPost={(caption, platform) => {
                handleOpenCreateWithContent(caption, platform);
              }}
            />
          )}

          {currentTab === 'settings' && <SettingsPage />}
        </main>
      </div>

      {/* Shared Modals */}
      <CreatePostModal
        isOpen={isCreateModalOpen}
        onClose={() => setIsCreateModalOpen(false)}
        onPostCreated={handlePostCreated}
        onOpenAiModal={() => setIsAiModalOpen(true)}
        initialContent={composerInitialContent}
        initialPlatform={composerInitialPlatform}
      />

      <AiAssistantModal
        isOpen={isAiModalOpen}
        onClose={() => setIsAiModalOpen(false)}
        onApplyToPost={(caption, platform) => {
          handleOpenCreateWithContent(caption, platform);
        }}
      />
    </div>
  );
}
