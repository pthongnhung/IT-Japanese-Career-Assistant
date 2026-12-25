import { StrictMode, useMemo, useState } from 'react';
import { createRoot } from 'react-dom/client';
import CareerTargetPage from '../../../src/components/CareerTargetPage.jsx';
import { PreferencesProvider } from '../../../src/context/PreferencesContext.jsx';
import '../../../src/index.css';

/**
 * Test fixture riêng phục vụ kiểm thử hợp đồng API-011 của T005C bằng Playwright mock HTTP.
 * KHÔNG được import bởi src/main.jsx và KHÔNG xuất hiện trong bundle production (dist/).
 */
function ContractHarnessRoot() {
  const params = new URLSearchParams(window.location.search);
  const mode = params.get('mode') || 'create';
  const etagParam = params.get('etag') || '"v1"';
  const withServerCompare = params.get('compare') === '1';
  const withAiReady = params.get('aiReady') === '1';
  const withSkipCallback = params.get('skipReady') === '1';

  const [skipTriggeredCount, setSkipTriggeredCount] = useState(0);
  const [aiHandOffReceipt, setAiHandOffReceipt] = useState(null);

  const authSession = useMemo(() => {
    if (mode === 'unauth') {
      return null;
    }
    const base = {
      accessToken: 'mock-verified-test-jwt-not-real',
      baseUrl: window.location.origin,
      isCreate: mode === 'create',
      etag: mode === 'update' ? etagParam : null,
      currentServerTarget: withServerCompare
        ? {
            roleCode: 'FRONTEND',
            level: 'JUNIOR',
            japaneseLevel: 'N3',
            goal: 'Mục tiêu hiện hành trên máy chủ để người dùng đối chiếu khi gặp 412.',
          }
        : null,
    };
    if (mode === 'unknown-precondition') {
      base.isCreate = false;
      base.etag = null;
    }
    return base;
  }, [mode, etagParam, withServerCompare]);

  return (
    <PreferencesProvider>
      <CareerTargetPage
        isDemoPreview={false}
        authSession={authSession}
        onSkipToManualProfile={
          withSkipCallback ? () => setSkipTriggeredCount((prev) => prev + 1) : null
        }
        onSavedNavigateToAiSelection={
          withAiReady ? (receipt) => setAiHandOffReceipt(receipt) : null
        }
      />
      <div className="sr-only" data-testid="harness-skip-count">
        {skipTriggeredCount}
      </div>
      <div className="sr-only" data-testid="harness-ai-handoff">
        {aiHandOffReceipt ? JSON.stringify(aiHandOffReceipt) : ''}
      </div>
    </PreferencesProvider>
  );
}

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <ContractHarnessRoot />
  </StrictMode>
);
