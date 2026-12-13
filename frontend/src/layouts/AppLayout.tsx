import React, { useState } from 'react';
import { Outlet, useLocation } from 'react-router-dom';
import { Sidebar } from '../components/common/Sidebar';
import { Navbar } from '../components/common/Navbar';
import { useRealtimeSync } from '../hooks/useRealtimeSync';

export const AppLayout: React.FC = () => {
  const location = useLocation();
  const [sidebarOpen, setSidebarOpen] = useState(false);
  useRealtimeSync();

  const getPageTitle = (pathname: string) => {
    if (pathname.includes('/investor-protection/scam-detector')) return 'AI Investment Scam Detector';
    if (pathname.includes('/investor-protection/misinformation')) return 'Financial Misinformation Detector';
    if (pathname.includes('/investor-protection/finfluencer')) return 'Finfluencer Credibility Checker';
    if (pathname.includes('/investor-protection/risk-analyzer')) return 'Explainable Investment Risk Analyzer';
    if (pathname.includes('/investor-protection/report')) return 'Scam Reporting & AI Feedback';
    if (pathname.includes('/learning-assistant')) return 'AI Financial Learning Assistant';
    if (pathname.includes('/learning-hub')) return 'Interactive Learning Hub';
    if (pathname.includes('/virtual-trading')) return 'Virtual Trading Simulator';
    if (pathname.includes('/financial-health')) return 'Personalised Financial Health Score';
    if (pathname.includes('/goal-planner')) return 'Smart Financial Goal Planner';
    if (pathname.includes('/knowledge-assessment')) return 'Investment Knowledge Assessment';
    if (pathname.includes('/financial-reports')) return 'AI Financial Report Generator';
    if (pathname.includes('/investor-awareness')) return 'SEBI & RBI Investor Awareness Centre';
    if (pathname.includes('/notifications')) return 'Notifications & Fraud Alerts';
    if (pathname.includes('/dashboard')) return 'Financial Intelligence Overview';
    if (pathname.includes('/income')) return 'Income & Earnings';
    if (pathname.includes('/expenses')) return 'Expense & Outflow Tracking';
    if (pathname.includes('/budgets')) return 'Smart Budget Planner';
    if (pathname.includes('/savings')) return 'Savings Goals & Vaults';
    if (pathname.includes('/debts')) return 'Debts & Loans';
    if (pathname.includes('/subscriptions')) return 'Subscription Manager';
    if (pathname.includes('/ai')) return 'Personal Budget AI';
    if (pathname.includes('/analytics')) return 'Financial Analytics & Exports';
    if (pathname.includes('/advanced')) return 'Splits, Journal & Challenges';
    if (pathname.includes('/admin')) return 'Administrator Command Center';
    if (pathname.includes('/profile')) return 'Account & Preferences';
    if (pathname.includes('/connected-apps')) return 'Connected Google Applications';
    return 'FINOVA 2.0';
  };

  return (
    <div className="flex min-h-screen bg-[#FAFAFC]">
      <Sidebar isOpen={sidebarOpen} onClose={() => setSidebarOpen(false)} />
      <div className="flex-1 flex flex-col min-w-0">
        <Navbar title={getPageTitle(location.pathname)} onMenuClick={() => setSidebarOpen(true)} />
        <main className="flex-1 p-4 sm:p-8 overflow-y-auto">
          <Outlet />
        </main>
      </div>
    </div>
  );
};
