import React from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider, useAuth } from './contexts/AuthContext';
import { LanguageProvider } from './contexts/LanguageContext';
import { AppLayout } from './layouts/AppLayout';
import { ErrorBoundary } from './components/common/ErrorBoundary';

// Pages
import { LandingPage } from './pages/LandingPage';
import { LoginPage } from './pages/LoginPage';
import { RegisterPage } from './pages/RegisterPage';
import { ForgotPasswordPage } from './pages/ForgotPasswordPage';
import { DashboardPage } from './pages/DashboardPage';
import { IncomePage } from './pages/IncomePage';
import { ExpensePage } from './pages/ExpensePage';
import { BudgetPage } from './pages/BudgetPage';
import { SavingsPage } from './pages/SavingsPage';
import { DebtPage } from './pages/DebtPage';
import { SubscriptionPage } from './pages/SubscriptionPage';
import { AiPage } from './pages/AiPage';
import { AnalyticsPage } from './pages/AnalyticsPage';
import { AdvancedPage } from './pages/AdvancedPage';
import { AdminPage } from './pages/AdminPage';
import { ProfilePage } from './pages/ProfilePage';
import { ConnectedAppsPage } from './pages/ConnectedAppsPage';
import { GoogleCallbackPage } from './pages/GoogleCallbackPage';
import { OtpVerificationPage } from './pages/OtpVerificationPage';
import { PrivacyPolicyPage } from './pages/PrivacyPolicyPage';
import { TermsOfServicePage } from './pages/TermsOfServicePage';
import { ScamDetectorPage } from './pages/ScamDetectorPage';
import { MisinformationCheckerPage } from './pages/MisinformationCheckerPage';
import { FinfluencerCheckerPage } from './pages/FinfluencerCheckerPage';
import { InvestmentRiskAnalyzerPage } from './pages/InvestmentRiskAnalyzerPage';
import { LearningAssistantPage } from './pages/LearningAssistantPage';
import { LearningHubPage } from './pages/LearningHubPage';
import { VirtualTradingPage } from './pages/VirtualTradingPage';
import { AwarenessCentrePage } from './pages/AwarenessCentrePage';
import { SmartHealthScorePage } from './pages/SmartHealthScorePage';
import { SmartGoalPlannerPage } from './pages/SmartGoalPlannerPage';
import { KnowledgeAssessmentPage } from './pages/KnowledgeAssessmentPage';
import { AiReportsPage } from './pages/AiReportsPage';
import { NotificationsAndReportsPage } from './pages/NotificationsAndReportsPage';

// Route Guards
const ProtectedRoute: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { token, isLoading } = useAuth();

  if (isLoading) {
    return (
      <div className="min-h-screen bg-secondary-bg flex items-center justify-center">
        <div className="w-8 h-8 border-3 border-primary border-t-transparent rounded-full animate-spin" />
      </div>
    );
  }

  if (!token) {
    return <Navigate to="/login" replace />;
  }

  return <>{children}</>;
};

const AdminRoute: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { token, isAdmin, isLoading } = useAuth();

  if (isLoading) {
    return (
      <div className="min-h-screen bg-secondary-bg flex items-center justify-center">
        <div className="w-8 h-8 border-3 border-primary border-t-transparent rounded-full animate-spin" />
      </div>
    );
  }

  if (!token) {
    return <Navigate to="/login" replace />;
  }

  if (!isAdmin) {
    return <Navigate to="/dashboard" replace />;
  }

  return <>{children}</>;
};

export const App: React.FC = () => {
  return (
    <ErrorBoundary>
      <BrowserRouter>
        <AuthProvider>
          <LanguageProvider>
            <Routes>
            {/* Public Landing & Auth Routes */}
            <Route path="/" element={<LandingPage />} />
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route path="/forgot-password" element={<ForgotPasswordPage />} />
            <Route path="/verify-otp" element={<OtpVerificationPage />} />
            <Route path="/privacy-policy" element={<PrivacyPolicyPage />} />
            <Route path="/terms" element={<TermsOfServicePage />} />
            <Route path="/settings/connected-apps/callback" element={<GoogleCallbackPage />} />
            <Route path="/auth/google/callback" element={<GoogleCallbackPage />} />
            <Route path="/google-callback" element={<GoogleCallbackPage />} />
            <Route path="/callback" element={<GoogleCallbackPage />} />

            {/* Protected Application Routes under AppLayout */}
            <Route
              element={
                <ProtectedRoute>
                  <AppLayout />
                </ProtectedRoute>
              }
            >
              <Route path="/dashboard" element={<DashboardPage />} />
              <Route path="/income" element={<IncomePage />} />
              <Route path="/expenses" element={<ExpensePage />} />
              <Route path="/budgets" element={<BudgetPage />} />
              <Route path="/savings" element={<SavingsPage />} />
              <Route path="/debts" element={<DebtPage />} />
              <Route path="/subscriptions" element={<SubscriptionPage />} />
              <Route path="/ai" element={<AiPage />} />
              <Route path="/analytics" element={<AnalyticsPage />} />
              <Route path="/advanced" element={<AdvancedPage />} />
              <Route path="/profile" element={<ProfilePage />} />
              <Route path="/settings/connected-apps" element={<ConnectedAppsPage />} />

              {/* FINOVA 2.0: Investor Protection, Education, Trading & Intelligence */}
              <Route path="/learning-assistant" element={<LearningAssistantPage />} />
              <Route path="/investor-protection/scam-detector" element={<ScamDetectorPage />} />
              <Route path="/investor-protection/misinformation" element={<MisinformationCheckerPage />} />
              <Route path="/investor-protection/finfluencer" element={<FinfluencerCheckerPage />} />
              <Route path="/investor-protection/risk-analyzer" element={<InvestmentRiskAnalyzerPage />} />
              <Route path="/investor-protection/report" element={<NotificationsAndReportsPage defaultTab="REPORT" />} />
              <Route path="/learning-hub" element={<LearningHubPage />} />
              <Route path="/virtual-trading" element={<VirtualTradingPage />} />
              <Route path="/financial-health" element={<SmartHealthScorePage />} />
              <Route path="/goal-planner" element={<SmartGoalPlannerPage />} />
              <Route path="/knowledge-assessment" element={<KnowledgeAssessmentPage />} />
              <Route path="/financial-reports" element={<AiReportsPage />} />
              <Route path="/investor-awareness" element={<AwarenessCentrePage />} />
              <Route path="/notifications" element={<NotificationsAndReportsPage defaultTab="NOTIFICATIONS" />} />

              {/* Admin only */}
              <Route
                path="/admin"
                element={
                  <AdminRoute>
                    <AdminPage />
                  </AdminRoute>
                }
              />
            </Route>

            {/* Catch-all redirect */}
            <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </LanguageProvider>
        </AuthProvider>
      </BrowserRouter>
    </ErrorBoundary>
  );
};

export default App;
