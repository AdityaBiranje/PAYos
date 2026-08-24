import React, { useState } from 'react';
import { Navbar } from './components/Navbar';
import { Sidebar, TabId } from './components/Sidebar';
import { DashboardPage } from './pages/DashboardPage';
import { TransactionsPage } from './pages/TransactionsPage';
import { AccountDetailPage } from './pages/AccountDetailPage';
import { NewTransactionPage } from './pages/NewTransactionPage';
import { AnomaliesPage } from './pages/AnomaliesPage';
import { AssistantPage } from './pages/AssistantPage';
import { useQuery } from '@tanstack/react-query';
import { anomalyApi } from './api/anomalyApi';

export const App: React.FC = () => {
  const [activeTab, setActiveTab] = useState<TabId>('dashboard');
  const [selectedAccountId, setSelectedAccountId] = useState<string | undefined>();
  const [aiInitialQuery, setAiInitialQuery] = useState<string | undefined>();

  const { data: openAnomalies = [] } = useQuery({
    queryKey: ['anomalies', true],
    queryFn: () => anomalyApi.listAnomalies(true),
    refetchInterval: 10000,
  });

  const handleNavigate = (tab: TabId, accountId?: string) => {
    if (accountId) {
      setSelectedAccountId(accountId);
    }
    setActiveTab(tab);
  };

  const handleSelectTxForAi = (txId: string) => {
    setAiInitialQuery(`Draft BSA/AML compliance memorandum for transaction ${txId}`);
    setActiveTab('assistant');
  };

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100 flex flex-col font-sans">
      <Navbar />

      <div className="flex-1 flex flex-col md:flex-row">
        <Sidebar
          activeTab={activeTab}
          onSelectTab={(tab) => {
            if (tab !== 'accounts') setSelectedAccountId(undefined);
            setActiveTab(tab);
          }}
          openAnomaliesCount={openAnomalies.length}
        />

        <main className="flex-1 p-6 md:p-8 max-w-7xl overflow-x-hidden">
          {activeTab === 'dashboard' && (
            <DashboardPage onNavigate={handleNavigate} />
          )}

          {activeTab === 'transactions' && (
            <TransactionsPage />
          )}

          {activeTab === 'accounts' && (
            <AccountDetailPage
              selectedAccountId={selectedAccountId}
              onBack={() => setActiveTab('dashboard')}
            />
          )}

          {activeTab === 'transfer' && (
            <NewTransactionPage
              onComplete={(tx) => {
                // Navigate to transactions or stay
              }}
            />
          )}

          {activeTab === 'anomalies' && (
            <AnomaliesPage onSelectTxForAi={handleSelectTxForAi} />
          )}

          {activeTab === 'assistant' && (
            <AssistantPage key={aiInitialQuery} initialQuery={aiInitialQuery} />
          )}
        </main>
      </div>
    </div>
  );
};
