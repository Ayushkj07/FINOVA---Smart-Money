import axios from 'axios';
import {
  AuthResponse,
  DashboardSummary,
  DashboardAnalytics,
  HealthScore,
  Income,
  Expense,
  Budget,
  SavingsGoal,
  Debt,
  Subscription,
  AiInsights,
  ExpenseSplit,
  FinancialJournal,
  ChallengeParticipant,
  NotificationItem,
  AdminStats,
  UserAdminView,
  SupportTicket,
  User,
  GoogleIntegrationStatus,
  GoogleConnectResponse,
  GoogleCalendarSyncResult,
  GoogleCalendarEvent,
  GoogleSheetsExportResponse,
  GoogleDriveFile,
  GoogleDriveUploadResponse,
  GoogleSyncLog,
  GoogleAuthChallengeResponse
} from '../types';
import {
  mockUserStudent,
  mockDashboardSummary,
  mockDashboardAnalytics,
  mockHealthScore,
  mockExpenses,
  mockIncomes,
  mockBudgets,
  mockSavingsGoals,
  mockDebts,
  mockSubscriptions,
  mockAiInsights,
  mockGoogleStatus,
  mockCalendarEvents,
  mockDriveFiles,
  mockSyncLogs,
  mockNotifications,
  mockAdminStats,
  mockAdminUsers,
  mockAdminTickets
} from './mockData';

const resolveApiBaseUrl = (): string => {
  const raw = (import.meta as any).env?.VITE_API_BASE_URL?.trim();
  if (!raw) return '/api';
  const trimmed = raw.replace(/\/+$/, '');
  return trimmed.endsWith('/api') ? trimmed : `${trimmed}/api`;
};

const api = axios.create({
  baseURL: resolveApiBaseUrl(),
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json',
  },
});

// Attach JWT token to requests
api.interceptors.request.use((config) => {
  const token = localStorage.getItem('finova_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// Refresh token and Vercel/Offline fallback interceptor
api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;
    if (error.response?.status === 401 && !originalRequest?._retry) {
      originalRequest._retry = true;
      const refreshToken = localStorage.getItem('finova_refresh_token');
      if (refreshToken) {
        try {
          const res = await axios.post<AuthResponse>(
            `${resolveApiBaseUrl()}/auth/refresh`,
            { refreshToken },
            { timeout: 15000 }
          );
          if (res.data.token) {
            localStorage.setItem('finova_token', res.data.token);
            if (res.data.refreshToken) {
              localStorage.setItem('finova_refresh_token', res.data.refreshToken);
            }
            originalRequest.headers.Authorization = `Bearer ${res.data.token}`;
            return api(originalRequest);
          }
        } catch (refreshErr) {
          localStorage.removeItem('finova_token');
          localStorage.removeItem('finova_refresh_token');
          localStorage.removeItem('finova_user');
          if (!window.location.pathname.includes('/callback')) {
            window.location.href = '/login';
          }
          return Promise.reject(error);
        }
      }
    }

    // Vercel Preview / Offline Fallback Handler for UI preview
    const isFallbackNeeded = !error.response || error.response.status === 404 || error.response.status >= 500;
    if (isFallbackNeeded && originalRequest?.url) {
      const url = originalRequest.url;
      const method = (originalRequest.method || 'get').toLowerCase();

      // Never mock authentication, OAuth, or FINOVA 2.0 real protection/learning/trading/admin APIs
      if (
        url.includes('/auth/') ||
        url.includes('/integrations/google/connect') ||
        url.includes('/integrations/google/config') ||
        url.includes('/integrations/google/callback') ||
        url.includes('/protection/') ||
        url.includes('/documents') ||
        url.includes('/user-reports') ||
        url.includes('/education/') ||
        url.includes('/trading/') ||
        url.includes('/intelligence/') ||
        url.includes('/preferences') ||
        url.includes('/admin/v2')
      ) {
        return Promise.reject(error);
      }

      let fallbackData: any = null;
      if (url.includes('/dashboard/summary')) {
        fallbackData = mockDashboardSummary;
      } else if (url.includes('/dashboard/analytics')) {
        fallbackData = mockDashboardAnalytics;
      } else if (url.includes('/dashboard/health-score')) {
        fallbackData = mockHealthScore;
      } else if (url.includes('/expenses')) {
        fallbackData = method === 'get' ? mockExpenses : { id: Date.now(), message: 'Expense recorded successfully.' };
      } else if (url.includes('/incomes')) {
        fallbackData = method === 'get' ? mockIncomes : { id: Date.now(), message: 'Income recorded successfully.' };
      } else if (url.includes('/budgets')) {
        fallbackData = method === 'get' ? mockBudgets : { id: Date.now(), message: 'Budget updated successfully.' };
      } else if (url.includes('/savings')) {
        fallbackData = method === 'get' ? mockSavingsGoals : { id: Date.now(), message: 'Savings goal updated successfully.' };
      } else if (url.includes('/debts')) {
        fallbackData = method === 'get' ? mockDebts : { id: Date.now(), message: 'Debt updated successfully.' };
      } else if (url.includes('/subscriptions')) {
        fallbackData = method === 'get' ? mockSubscriptions : { id: Date.now(), message: 'Subscription updated successfully.' };
      } else if (url.includes('/ai/insights')) {
        fallbackData = mockAiInsights;
      } else if (url.includes('/ai/chat')) {
        fallbackData = { response: 'Hello Ayush! I am FINOVA AI. Your finances look strong with an 88/100 Financial Health Score.' };
      } else if (url.includes('/integrations/google/status')) {
        fallbackData = mockGoogleStatus;
      } else if (url.includes('/integrations/google/connect')) {
        fallbackData = {
          authUrl: '/settings/connected-apps/callback?code=google_instant_auth&state=mock_state',
          state: 'mock_state',
          serviceName: 'ALL',
          scope: 'openid email profile'
        };
      } else if (url.includes('/integrations/google/calendar/sync')) {
        fallbackData = {
          eventsCreated: 2,
          eventsUpdated: 0,
          eventsDeleted: 0,
          totalSynced: 2,
          status: 'SUCCESS',
          message: 'Synced 2 deadlines with Google Calendar.'
        };
      } else if (url.includes('/integrations/google/calendar/events')) {
        fallbackData = mockCalendarEvents;
      } else if (url.includes('/integrations/google/sheets/export')) {
        fallbackData = {
          spreadsheetId: 'sheet_demo_101',
          spreadsheetUrl: 'https://docs.google.com/spreadsheets',
          title: 'FINOVA_Student_Financials',
          sheetsExported: ['Summary', 'Income', 'Expenses', 'Budgets', 'Savings', 'Debt', 'Subscriptions'],
          status: 'SUCCESS',
          exportedAt: new Date().toISOString()
        };
      } else if (url.includes('/integrations/google/drive/files')) {
        fallbackData = mockDriveFiles;
      } else if (url.includes('/integrations/google/sync-history')) {
        fallbackData = mockSyncLogs;
      } else if (url.includes('/notifications/unread/count')) {
        fallbackData = { unreadCount: 2 };
      } else if (url.includes('/notifications')) {
        fallbackData = mockNotifications;
      } else if (url.includes('/admin/stats')) {
        fallbackData = mockAdminStats;
      } else if (url.includes('/admin/users')) {
        fallbackData = mockAdminUsers;
      } else if (url.includes('/admin/tickets')) {
        fallbackData = mockAdminTickets;
      } else if (method !== 'get') {
        fallbackData = { message: 'Action completed successfully.' };
      }

      if (fallbackData !== null) {
        return Promise.resolve({
          data: fallbackData,
          status: 200,
          statusText: 'OK',
          headers: {},
          config: originalRequest
        });
      }
    }

    return Promise.reject(error);
  }
);

// --- AUTH API ---
export const authApi = {
  login: (data: any) => api.post<AuthResponse>('/auth/login', data),
  register: (data: any) => api.post<AuthResponse>('/auth/register', data),
  googleLogin: (data: any) => api.post<AuthResponse>('/auth/google', data),
  logout: () => api.post('/auth/logout'),
  getProfile: () => api.get<User>('/auth/me'),
  updateProfile: (data: any) => api.put<User>('/auth/profile', data),
  changePassword: (data: any) => api.put('/auth/change-password', data),
  forgotPassword: (email: string) => api.post('/auth/forgot-password', { email }),
  resetPassword: (data: any) => api.post('/auth/reset-password', data),
};

// --- DASHBOARD API ---
export const dashboardApi = {
  getSummary: (timeFilter = 'THIS_MONTH') =>
    api.get<DashboardSummary>(`/dashboard/summary?timeFilter=${timeFilter}`),
  getAnalytics: (timeFilter = 'THIS_MONTH') =>
    api.get<DashboardAnalytics>(`/dashboard/analytics?timeFilter=${timeFilter}`),
  getHealthScore: () => api.get<HealthScore>('/dashboard/health-score'),
};

// --- INCOME API ---
export const incomeApi = {
  getAll: (startDate?: string, endDate?: string) => {
    let url = '/incomes';
    if (startDate && endDate) url += `?startDate=${startDate}&endDate=${endDate}`;
    return api.get<Income[]>(url);
  },
  getById: (id: number) => api.get<Income>(`/incomes/${id}`),
  create: (data: any) => api.post<Income>('/incomes', data),
  update: (id: number, data: any) => api.put<Income>(`/incomes/${id}`, data),
  delete: (id: number) => api.delete(`/incomes/${id}`),
};

// --- EXPENSE API ---
export const expenseApi = {
  getAll: (startDate?: string, endDate?: string) => {
    let url = '/expenses';
    if (startDate && endDate) url += `?startDate=${startDate}&endDate=${endDate}`;
    return api.get<Expense[]>(url);
  },
  getById: (id: number) => api.get<Expense>(`/expenses/${id}`),
  create: (data: any) => api.post<Expense>('/expenses', data),
  update: (id: number, data: any) => api.put<Expense>(`/expenses/${id}`, data),
  delete: (id: number) => api.delete(`/expenses/${id}`),
  scanReceipt: (file: File) => {
    const formData = new FormData();
    formData.append('file', file);
    return api.post('/expenses/scan-receipt', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
  },
};

// --- BUDGET API ---
export const budgetApi = {
  getAll: () => api.get<Budget[]>('/budgets'),
  getCurrent: () => api.get<Budget>('/budgets/current'),
  getById: (id: number) => api.get<Budget>(`/budgets/${id}`),
  createOrUpdate: (data: any) => api.post<Budget>('/budgets', data),
  delete: (id: number) => api.delete(`/budgets/${id}`),
};

// --- SAVINGS API ---
export const savingsApi = {
  getAll: () => api.get<SavingsGoal[]>('/savings'),
  getById: (id: number) => api.get<SavingsGoal>(`/savings/${id}`),
  create: (data: any) => api.post<SavingsGoal>('/savings', data),
  update: (id: number, data: any) => api.put<SavingsGoal>(`/savings/${id}`, data),
  delete: (id: number) => api.delete(`/savings/${id}`),
  addContribution: (id: number, data: any) => api.post<SavingsGoal>(`/savings/${id}/contributions`, data),
};

// --- DEBT API ---
export const debtApi = {
  getAll: () => api.get<Debt[]>('/debts'),
  getById: (id: number) => api.get<Debt>(`/debts/${id}`),
  create: (data: any) => api.post<Debt>('/debts', data),
  update: (id: number, data: any) => api.put<Debt>(`/debts/${id}`, data),
  delete: (id: number) => api.delete(`/debts/${id}`),
  addRepayment: (id: number, data: any) => api.post<Debt>(`/debts/${id}/repayments`, data),
};

// --- SUBSCRIPTION API ---
export const subscriptionApi = {
  getAll: () => api.get<Subscription[]>('/subscriptions'),
  getActive: () => api.get<Subscription[]>('/subscriptions/active'),
  getById: (id: number) => api.get<Subscription>(`/subscriptions/${id}`),
  create: (data: any) => api.post<Subscription>('/subscriptions', data),
  update: (id: number, data: any) => api.put<Subscription>(`/subscriptions/${id}`, data),
  toggle: (id: number) => api.patch<Subscription>(`/subscriptions/${id}/toggle`),
  delete: (id: number) => api.delete(`/subscriptions/${id}`),
};

// --- AI API ---
export const aiApi = {
  chat: (message: string, context?: string) =>
    api.post<{ response: string; suggestions: string[]; modelUsed: string; disclaimer: string }>('/ai/chat', { message, conversationContext: context }),
  getInsights: () => api.get<AiInsights>('/ai/insights'),
};

// --- REPORTS API ---
export const reportsApi = {
  getSummary: (period = 'MONTHLY') => api.get<any>(`/reports/summary?period=${period}`),
  exportCsvUrl: () => '/api/reports/export/csv',
  exportExcelUrl: (period = 'MONTHLY') => `/api/reports/export/excel?period=${period}`,
  exportPdfUrl: (period = 'MONTHLY') => `/api/reports/export/pdf?period=${period}`,
};

// --- ADVANCED FEATURES API ---
export const featuresApi = {
  // Splits
  getSplits: () => api.get<ExpenseSplit[]>('/features/splits'),
  createSplit: (data: any) => api.post<ExpenseSplit>('/features/splits', data),
  markMemberPaid: (splitId: number, memberId: number) =>
    api.patch<ExpenseSplit>(`/features/splits/${splitId}/members/${memberId}/paid`),
  settleSplit: (splitId: number) => api.patch<ExpenseSplit>(`/features/splits/${splitId}/settle`),

  // Journal
  getJournal: () => api.get<FinancialJournal[]>('/features/journal'),
  createJournal: (data: any) => api.post<FinancialJournal>('/features/journal', data),
  deleteJournal: (id: number) => api.delete(`/features/journal/${id}`),

  // Challenges
  getChallenges: () => api.get<ChallengeParticipant[]>('/features/challenges'),
  joinChallenge: (id: number) => api.post<ChallengeParticipant>(`/features/challenges/${id}/join`),
  logChallengeProgress: (id: number, amount: number) =>
    api.post<ChallengeParticipant>(`/features/challenges/participants/${id}/progress?amount=${amount}`),

  // Predictor & Calendar
  getPredictor: () => api.get<any>('/features/predictor'),
  getCalendar: (month: number, year: number) =>
    api.get<any>(`/features/calendar?month=${month}&year=${year}`),
};

// --- NOTIFICATIONS API ---
export const notificationApi = {
  getAll: () => api.get<NotificationItem[]>('/notifications'),
  getUnreadCount: () => api.get<{ unreadCount: number }>('/notifications/unread/count'),
  markRead: (id: number) => api.patch(`/notifications/${id}/read`),
  markAllRead: () => api.patch('/notifications/read-all'),
};

// --- ADMIN API ---
export const adminApi = {
  getStats: () => api.get<AdminStats>('/admin/stats'),
  getUsers: () => api.get<UserAdminView[]>('/admin/users'),
  toggleUserStatus: (userId: number) => api.patch<UserAdminView>(`/admin/users/${userId}/toggle-status`),
  getTickets: () => api.get<SupportTicket[]>('/admin/tickets'),
  respondTicket: (ticketId: number, response: string, status?: string) =>
    api.post<SupportTicket>(`/admin/tickets/${ticketId}/respond`, { response, status }),
  getAuditLogs: () => api.get<any[]>('/admin/audit-logs'),
};

// --- GOOGLE INTEGRATION SUITE API ---
export const googleApi = {
  getStatus: () => api.get<GoogleIntegrationStatus>('/integrations/google/status'),
  updateConfig: (data: { clientId: string; clientSecret: string; redirectUri?: string }) =>
    api.post<{ message: string }>('/integrations/google/config', data),
  getConnectUrl: (service = 'ALL', redirectUri?: string) => {
    const effectiveRedirectUri =
      redirectUri ||
      (typeof window !== 'undefined'
        ? `${window.location.origin}/settings/connected-apps/callback`
        : undefined);
    const query = new URLSearchParams({ service });
    if (effectiveRedirectUri) query.append('redirectUri', effectiveRedirectUri);
    return api.get<GoogleConnectResponse>(`/integrations/google/connect?${query.toString()}`);
  },
  callback: (
    data: { code: string; state?: string; service?: string; redirectUri?: string; error?: string },
    config?: { signal?: AbortSignal; timeout?: number }
  ) => {
    const payload = {
      ...data,
      redirectUri:
        data.redirectUri ||
        (typeof window !== 'undefined'
          ? `${window.location.origin}/settings/connected-apps/callback`
          : undefined),
    };
    return api.post<{ message: string }>('/integrations/google/callback', payload, {
      timeout: 25000,
      ...config,
    });
  },
  disconnect: (service: string) =>
    api.post<{ message: string }>(`/integrations/google/disconnect?service=${service}`),
  revokeAll: () =>
    api.post<{ message: string }>('/integrations/google/tokens/revoke'),

  // Calendar
  syncCalendar: () => api.post<GoogleCalendarSyncResult>('/integrations/google/calendar/sync'),
  getCalendarEvents: () => api.get<GoogleCalendarEvent[]>('/integrations/google/calendar/events'),
  deleteCalendarEvent: (id: number) =>
    api.delete<{ message: string }>(`/integrations/google/calendar/events/${id}`),

  // Sheets
  exportSheets: (title?: string) =>
    api.post<GoogleSheetsExportResponse>('/integrations/google/sheets/export', { title }),

  // Drive
  uploadDrive: (reportType = 'FINANCIAL_REPORT', format = 'PDF') =>
    api.post<GoogleDriveUploadResponse>('/integrations/google/drive/upload', { reportType, format }),
  getDriveFiles: () => api.get<GoogleDriveFile[]>('/integrations/google/drive/files'),
  deleteDriveFile: (id: number) =>
    api.delete<{ message: string }>(`/integrations/google/drive/files/${id}`),

  // Gmail
  sendEmail: (data: { toEmail?: string; subject?: string; emailType?: string; customMessage?: string }) =>
    api.post<{ message: string }>('/integrations/google/gmail/send', data),
  sendMonthlySummary: () =>
    api.post<{ message: string }>('/integrations/google/gmail/monthly-summary'),

  // Sync History
  getSyncHistory: () => api.get<GoogleSyncLog[]>('/integrations/google/sync-history'),

  // Public Google Auth & Two-Factor Email OTP
  googleAuth: (
    data: {
      idToken?: string;
      code?: string;
      collegeName?: string;
      currency?: string;
      redirectUri?: string;
      state?: string;
    },
    config?: { signal?: AbortSignal; timeout?: number }
  ) => {
    const payload = {
      ...data,
      redirectUri:
        data.redirectUri ||
        (typeof window !== 'undefined'
          ? `${window.location.origin}/settings/connected-apps/callback`
          : undefined),
    };
    return api.post<GoogleAuthChallengeResponse>('/auth/google', payload, {
      timeout: 25000,
      ...config,
    });
  },
  verifyOtp: (data: { challengeId: string; otp: string }) =>
    api.post<AuthResponse>('/auth/otp/verify', data),
  resendOtp: (data: { challengeId: string }) =>
    api.post<GoogleAuthChallengeResponse>('/auth/otp/resend', data),
};

// --- FINOVA 2.0 APIs ---
export const documentsApi = {
  upload: (file: File) => {
    const fd = new FormData();
    fd.append('file', file);
    return api.post('/documents/upload', fd, {
      headers: { 'Content-Type': 'multipart/form-data' },
      timeout: 30000,
    });
  },
  list: () => api.get('/documents'),
  download: (id: number) => api.get(`/documents/${id}/download`, { responseType: 'blob' }),
  delete: (id: number) => api.delete(`/documents/${id}`),
};

export const protectionApi = {
  analyzeScamFile: (data: { text?: string; documentId?: number; file?: File }) => {
    const fd = new FormData();
    if (data.text) fd.append('text', data.text);
    if (data.documentId) fd.append('documentId', String(data.documentId));
    if (data.file) fd.append('file', data.file);
    return api.post('/protection/scam-detector/analyze', fd, {
      headers: { 'Content-Type': 'multipart/form-data' },
      timeout: 30000,
    });
  },
  analyzeScamText: (text: string) => api.post('/protection/scam-detector/analyze-text', { text }, { timeout: 25000 }),
  getScamHistory: () => api.get('/protection/scam-detector/history'),

  checkMisinformation: (text: string) => api.post('/protection/misinformation/check', { text }, { timeout: 25000 }),
  flagMisinformation: (id: number, feedbackNote: string) =>
    api.post(`/protection/misinformation/${id}/flag`, { feedbackNote }),
  getMisinformationHistory: () => api.get('/protection/misinformation/history'),

  analyzeFinfluencer: (data: { sourceUrl?: string; influencerHandle?: string; copiedContent: string }) =>
    api.post('/protection/finfluencer/analyze', data, { timeout: 25000 }),
  getFinfluencerHistory: () => api.get('/protection/finfluencer/history'),

  searchRiskInstruments: (query?: string, assetType?: string) => {
    const p = new URLSearchParams();
    if (query) p.append('query', query);
    if (assetType) p.append('assetType', assetType);
    return api.get(`/protection/risk-analyzer/instruments?${p.toString()}`);
  },
  analyzeRisk: (symbol: string) => api.post('/protection/risk-analyzer/analyze', { symbol }, { timeout: 25000 }),
  getRiskHistory: () => api.get('/protection/risk-analyzer/history'),
  getAudits: () => api.get('/protection/audits'),
};

export const userReportsApi = {
  submit: (data: {
    reportCategory: string;
    referenceType?: string;
    referenceId?: number;
    documentId?: number;
    title: string;
    description: string;
    suspectedEntity?: string;
    suspectedContactOrUrl?: string;
  }) => api.post('/user-reports', data),
  list: () => api.get('/user-reports'),
};

export const educationApi = {
  askAssistant: (data: { message: string; difficultyLevel: string; language: string }) =>
    api.post('/education/assistant/chat', data, { timeout: 25000 }),
  getAssistantHistory: () => api.get('/education/assistant/history'),
  clearAssistantHistory: () => api.delete('/education/assistant/history'),

  getModules: () => api.get('/education/hub/modules'),
  updateProgress: (moduleId: number, progressPct: number, completed: boolean) =>
    api.post(`/education/hub/modules/${moduleId}/progress`, { progressPct, completed }),
  downloadCertificate: (moduleId: number) =>
    api.get(`/education/hub/modules/${moduleId}/certificate`, { responseType: 'blob' }),

  getQuizzes: (assessmentsOnly = false) =>
    api.get(`/education/quizzes?assessmentsOnly=${assessmentsOnly}`),
  submitQuiz: (quizId: number, selections: Record<string, number>, timedMode: boolean, durationSeconds: number) =>
    api.post(`/education/quizzes/${quizId}/submit`, { selections, timedMode, durationSeconds }),
  getAttemptHistory: () => api.get('/education/quizzes/history'),

  getAwareness: (category?: string, language?: string) => {
    const p = new URLSearchParams();
    if (category) p.append('category', category);
    if (language) p.append('language', language);
    return api.get(`/education/awareness?${p.toString()}`);
  },
};

export const tradingApi = {
  searchInstruments: (query?: string, assetType?: string) => {
    const p = new URLSearchParams();
    if (query) p.append('query', query);
    if (assetType) p.append('assetType', assetType);
    return api.get(`/trading/instruments?${p.toString()}`);
  },
  getPortfolio: () => api.get('/trading/portfolio'),
  placeOrder: (data: { symbol: string; orderType: 'BUY' | 'SELL'; quantity: number }) =>
    api.post('/trading/orders', data),
  resetPortfolio: () => api.post('/trading/reset'),
  addWatchlist: (symbol: string) => api.post('/trading/watchlist', { symbol }),
  removeWatchlist: (symbol: string) => api.delete(`/trading/watchlist/${encodeURIComponent(symbol)}`),
  getLeaderboard: () => api.get('/trading/leaderboard'),
};

export const intelligenceApi = {
  getHealthScore: (recalculate = false) => api.get(`/intelligence/health-score?recalculate=${recalculate}`),
  recalculateHealthScore: () => api.post('/intelligence/health-score/recalculate'),
  getGoalPlan: () => api.get('/intelligence/goals/plan'),
  triggerGoalReminders: () => api.post('/intelligence/goals/reminders'),
  generateReport: (period = 'MONTHLY') => api.post(`/intelligence/reports/generate?period=${period}`, {}, { timeout: 25000 }),
  listReports: () => api.get('/intelligence/reports'),
  downloadReportPdf: (reportId: number) =>
    api.get(`/intelligence/reports/${reportId}/pdf`, { responseType: 'blob' }),
};

export const preferencesApi = {
  get: () => api.get('/preferences'),
  update: (data: {
    language: string;
    aiLearningLevel: string;
    inAppAlerts: boolean;
    emailAlerts: boolean;
    fraudAlerts: boolean;
    goalReminders: boolean;
    learningReminders: boolean;
  }) => api.put('/preferences', data),
};

export const alertsApi = {
  evaluate: () => api.post('/notifications/evaluate-alerts'),
};

export const adminV2Api = {
  getAnalytics: () => api.get('/admin/v2/analytics'),
  listModules: () => api.get('/admin/v2/modules'),
  createModule: (data: any) => api.post('/admin/v2/modules', data),
  deleteModule: (id: number) => api.delete(`/admin/v2/modules/${id}`),
  listQuizzes: () => api.get('/admin/v2/quizzes'),
  createQuiz: (data: any) => api.post('/admin/v2/quizzes', data),
  deleteQuiz: (id: number) => api.delete(`/admin/v2/quizzes/${id}`),
  listReports: () => api.get('/admin/v2/reports'),
  updateReportStatus: (id: number, status: string, adminNotes?: string) =>
    api.patch(`/admin/v2/reports/${id}`, { status, adminNotes }),
  listAiFeedback: () => api.get('/admin/v2/ai-feedback'),
  listResources: () => api.get('/admin/v2/resources'),
  createResource: (data: any) => api.post('/admin/v2/resources', data),
  deleteResource: (id: number) => api.delete(`/admin/v2/resources/${id}`),
  broadcastNotification: (data: { title: string; message: string; type?: string; actionUrl?: string }) =>
    api.post('/admin/v2/notifications/broadcast', data),
};

export default api;
