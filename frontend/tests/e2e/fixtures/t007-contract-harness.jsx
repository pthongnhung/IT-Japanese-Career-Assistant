import { StrictMode, useState } from 'react';
import { createRoot } from 'react-dom/client';
import JobDescriptionPage from '../../../src/components/JobDescriptionPage.jsx';
import { PreferencesProvider } from '../../../src/context/PreferencesContext.jsx';
import '../../../src/index.css';

function Harness() {
  const params = new URLSearchParams(window.location.search);
  const mode = params.get('mode') || 'auth';
  const [navEvents, setNavEvents] = useState([]);

  return (
    <PreferencesProvider>
      <JobDescriptionPage
        isDemoPreview={mode === 'demo'}
        accessToken={mode === 'auth' ? 'mock-jwt-token-t007-only-for-playwright' : null}
        apiBaseUrl={window.location.origin}
        pollIntervalMs={40}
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
