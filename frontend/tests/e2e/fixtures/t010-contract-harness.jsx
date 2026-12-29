import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import CvBuilderPage from '../../../src/components/CvBuilderPage.jsx';
import { PreferencesProvider } from '../../../src/context/PreferencesContext.jsx';
import { DEMO_APPROVED_JDS, DEMO_PROFILE_VERSIONS } from '../../../src/utils/cvBuilder.js';
import '../../../src/index.css';

function Harness() {
  return (
    <PreferencesProvider>
      <CvBuilderPage
        isDemoPreview={false}
        apiBaseUrl={window.location.origin}
        initialProfileVersions={DEMO_PROFILE_VERSIONS}
        initialApprovedJds={DEMO_APPROVED_JDS}
      />
    </PreferencesProvider>
  );
}

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <Harness />
  </StrictMode>
);
