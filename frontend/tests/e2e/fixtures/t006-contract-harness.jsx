import { StrictMode, useState } from 'react';
import { createRoot } from 'react-dom/client';
import ProfilePage from '../../../src/components/ProfilePage.jsx';
import { PreferencesProvider } from '../../../src/context/PreferencesContext.jsx';
import '../../../src/index.css';

function Harness() {
  const params = new URLSearchParams(window.location.search);
  const mode = params.get('mode') || 'auth';
  const [navEvents, setNavEvents] = useState([]);

  const authSession =
    mode === 'auth'
      ? {
          accessToken: 'mock-jwt-token-t006-only-for-playwright',
          baseUrl: window.location.origin,
        }
      : null;

  return (
    <PreferencesProvider>
      <ProfilePage
        isDemoPreview={mode === 'demo'}
        authSession={authSession}
        onNavigateToTarget={() => setNavEvents((prev) => [...prev, 'NAV_TARGET'])}
      />
      <pre data-testid="harness-events" className="sr-only">
        {JSON.stringify(navEvents)}
      </pre>
    </PreferencesProvider>
  );
}

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <Harness />
  </StrictMode>
);
