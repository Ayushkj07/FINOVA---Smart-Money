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
  GoogleAuthChallengeResponse,
  AiStatus,
  AiChatRequestPayload,
  AiChatResponsePayload,
  AiConversationSummary,
  AiConversationDetail,
  FinancialContextSnapshot,
  BudgetAnalysisResponsePayload
} from '../types';

const PROD_BACKEND_API_URL = 'https://finova-backend-dno8.onrender.com/api';

const isLocalBrowserHost = (): boolean => {
  if (typeof window === 'undefined') return false;
  const host = window.location.hostname.toLowerCase();
  return host === 'localhost' || host === '127.0.0.1';
};

const isPublicRoute = (pathname: string): boolean => {
  const publicPaths = ['/', '/login', '/register', '/forgot-password', '/verify-otp', '/privacy-policy', '/terms'];
  return publicPaths.includes(pathname) || pathname.includes('/callback');
};

export const resolveApiBaseUrl = (): string => {
  const raw = (import.meta as any).env?.VITE_API_BASE_URL?.trim();
  const localHost = isLocalBrowserHost();

  // In local dev/packaged JAR verification on localhost, use relative '/api' when env points to Render production
  if (localHost && (!raw || raw.includes('finova-backend-dno8.onrender.com'))) {
    return '/api';
  }

  if (!raw || (!localHost && (raw.includes('localhost') || raw.includes('127.0.0.1')))) {
    if (!localHost) {
      return PROD_BACKEND_API_URL;
    }
    return '/api';
  }

  const trimmed = raw.replace(/\/+$/, '');
  return trimmed.endsWith('/api') ? trimmed : `${trimmed}/api`;
};

export const getApiErrorMessage = (error: any, fallback = 'Request failed. Please try again.'): string => {
  if (!error) return fallback;
  const status = error?.response?.status;
  const data = error?.response?.data;

  if (data?.validationErrors && typeof data.validationErrors === 'object') {
    const details = Object.entries(data.validationErrors)
      .map(([field, msg]) => `${field}: ${msg}`)
      .join(', ');
    if (details) return details;
  }
  if (typeof data?.message === 'string' && data.message.trim()) {
    return data.message;
  }
  if (!error.response) {
    if (error.code === 'ECONNABORTED') {
      return 'Server timed out while waiting for a response. The backend may be waking up—please retry.';
    }
    return 'Network error: Unable to reach FINOVA backend API. Please verify connection and try again.';
  }
  if (status === 401) return 'Session expired or unauthorized. Please sign in again.';
  if (status === 403) return 'You do not have permission to access or modify this record.';
  if (status === 404) return 'Requested record or endpoint was not found.';
  if (status === 409) return 'A conflicting record already exists.';
  if (status >= 500) return 'Server or database error occurred while saving your record.';
  return fallback;
};

const api = axios.create({
  baseURL: resolveApiBaseUrl(),
  timeout: 45000,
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

let activeRefreshPromise: Promise<string | null> | null = null;

const refreshAccessToken = async (): Promise<string | null> => {
  if (activeRefreshPromise) return activeRefreshPromise;
  const refreshToken = localStorage.getItem('finova_refresh_token');
  if (!refreshToken) return null;

  activeRefreshPromise = (async () => {
    try {
      const res = await axios.post<AuthResponse>(
        `${resolveApiBaseUrl()}/auth/refresh`,
        { refreshToken },
        { timeout: 30000 }
      );
      if (res.data?.token) {
        localStorage.setItem('finova_token', res.data.token);
        if (res.data.refreshToken) {
          localStorage.setItem('finova_refresh_token', res.data.refreshToken);
        }
        return res.data.token;
      }
      return null;
    } catch {
      return null;
    } finally {
      activeRefreshPromise = null;
    }
  })();

  return activeRefreshPromise;
};

// Refresh JWT token on 401; never mask database/API errors with mock data
api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;
    if (
      error.response?.status === 401 &&
      originalRequest &&
      !originalRequest._retry &&
      !String(originalRequest.url || '').includes('/auth/login') &&
      !String(originalRequest.url || '').includes('/auth/register') &&
      !String(originalRequest.url || '').includes('/auth/refresh')
    ) {
      originalRequest._retry = true;
      const newToken = await refreshAccessToken();
      if (newToken) {
        originalRequest.headers.Authorization = `Bearer ${newToken}`;
        return api(originalRequest);
      }
      localStorage.removeItem('finova_token');
      localStorage.removeItem('finova_refresh_token');
      localStorage.removeItem('finova_user');
      if (!isPublicRoute(window.location.pathname)) {
        window.location.href = '/login';
      }
      return Promise.reject(error);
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
  getStatus: () => api.get<AiStatus>('/ai/status'),
  chat: (payload: AiChatRequestPayload) =>
    api.post<AiChatResponsePayload>('/ai/chat', payload, { timeout: 50000 }),
  getConversations: (type?: string) =>
    api.get<AiConversationSummary[]>('/ai/conversations', { params: type ? { type } : undefined }),
  getConversation: (id: number) =>
    api.get<AiConversationDetail>(`/ai/conversations/${id}`),
  deleteConversation: (id: number) =>
    api.delete<{ deleted: boolean; conversationId: number }>(`/ai/conversations/${id}`),
  getBudgetContext: (month?: number, year?: number) =>
    api.get<FinancialContextSnapshot>('/ai/budget/context', { params: { month, year } }),
  analyzeBudget: (data?: { month?: number; year?: number; language?: string; question?: string }) =>
    api.post<BudgetAnalysisResponsePayload>('/ai/budget/analyze', data || {}, { timeout: 50000 }),
  recommendBudget: (data?: { month?: number; year?: number; language?: string; question?: string }) =>
    api.post<BudgetAnalysisResponsePayload>('/ai/budget/recommendations', data || {}, { timeout: 50000 }),
  getBudgetHistory: () =>
    api.get<BudgetAnalysisResponsePayload[]>('/ai/budget/history'),
  getInsights: () => api.get<AiInsights>('/ai/insights'),
};

// --- REPORTS API ---
export const reportsApi = {
  getSummary: (period = 'MONTHLY') => api.get<any>(`/reports/summary?period=${period}`),
  exportCsv: () => api.get<Blob>('/reports/export/csv', { responseType: 'blob' }),
  exportExcel: (period = 'MONTHLY') => api.get<Blob>(`/reports/export/excel?period=${period}`, { responseType: 'blob' }),
  exportPdf: (period = 'MONTHLY') => api.get<Blob>(`/reports/export/pdf?period=${period}`, { responseType: 'blob' }),
  exportCsvUrl: () => `${resolveApiBaseUrl()}/reports/export/csv`,
  exportExcelUrl: (period = 'MONTHLY') => `${resolveApiBaseUrl()}/reports/export/excel?period=${period}`,
  exportPdfUrl: (period = 'MONTHLY') => `${resolveApiBaseUrl()}/reports/export/pdf?period=${period}`,
};

// --- ADVANCED FEATURES API ---
export const featuresApi = {
  // Splits
  getSplits: () => api.get<ExpenseSplit[]>('/features/splits'),
  createSplit: (data: any) => api.post<ExpenseSplit>('/features/splits', data),
  markMemberPaid: (splitId: number, memberId: number) =>
    api.patch<ExpenseSplit>(`/features/splits/${splitId}/members/${memberId}/paid`),
  settleSplit: (splitId: number) => api.patch<ExpenseSplit>(`/features/splits/${splitId}/settle`),
  deleteSplit: (splitId: number) => api.delete(`/features/splits/${splitId}`),

  // Journal
  getJournal: () => api.get<FinancialJournal[]>('/features/journal'),
  createJournal: (data: any) => api.post<FinancialJournal>('/features/journal', data),
  updateJournal: (id: number, data: any) => api.put<FinancialJournal>(`/features/journal/${id}`, data),
  deleteJournal: (id: number) => api.delete(`/features/journal/${id}`),

  // Challenges
  getChallenges: () => api.get<ChallengeParticipant[]>('/features/challenges'),
  getAvailableChallenges: () => api.get<any[]>('/features/challenges/available'),
  createChallenge: (data: { title: string; description: string; targetSavings: number; durationDays: number; badgeName?: string; category?: string }) =>
    api.post<ChallengeParticipant>('/features/challenges', data),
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
  getScannerStatus: () => api.get('/protection/scam-detector/scanner-status'),
  scanImageSecurity: (file: File, text?: string) => {
    const fd = new FormData();
    fd.append('file', file);
    if (text && text.trim()) fd.append('text', text.trim());
    return api.post('/protection/scam-detector/scan-image', fd, {
      headers: { 'Content-Type': 'multipart/form-data' },
      timeout: 60000,
    });
  },
  getSecurityScans: () => api.get('/protection/scam-detector/scans'),
  getSecurityScanById: (scanId: string) => api.get(`/protection/scam-detector/scans/${encodeURIComponent(scanId)}`),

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

  // Audited 14-Category Learning Resources, 3 Paths & Link Health Monitor
  getLearningResources: (category?: string, learningPath?: string, status?: string) => {
    const p = new URLSearchParams();
    if (category && category !== 'ALL') p.append('category', category);
    if (learningPath && learningPath !== 'ALL') p.append('learningPath', learningPath);
    if (status && status !== 'ALL') p.append('status', status);
    return api.get(`/learning/resources?${p.toString()}`);
  },
  getLearningCategories: () => api.get('/learning/categories'),
  getLearningResourceDetail: (id: number) => api.get(`/learning/resources/${id}`),
  getLinkHealthSummary: () => api.get('/learning/link-health'),
  verifyAllLinks: (sync = false) => api.post(`/learning/verify-links?sync=${sync}`),
  verifySingleLink: (id: number) => api.post(`/learning/resources/${id}/verify`),
  replaceLearningUrl: (id: number, data: { url: string; title?: string; providerName?: string; note?: string }) =>
    api.patch(`/learning/resources/${id}/replace`, data),
  updateLearningStatus: (id: number, data: { verificationStatus: string; statusNote?: string }) =>
    api.patch(`/learning/resources/${id}/status`, data),
};

export const tradingApi = {
  searchInstruments: (query?: string, assetType?: string) => {
    const p = new URLSearchParams();
    if (query) p.append('query', query);
    if (assetType) p.append('assetType', assetType);
    return api.get(`/virtual-trading/instruments?${p.toString()}`);
  },
  getQuote: (symbol: string) => api.get(`/virtual-trading/quotes/${encodeURIComponent(symbol)}`),
  getAccount: () => api.get('/virtual-trading/account'),
  getPortfolio: () => api.get('/virtual-trading/portfolio'),
  listOrders: () => api.get('/virtual-trading/orders'),
  placeOrder: (data: {
    symbol: string;
    orderType: 'BUY' | 'SELL';
    quantity: number;
    orderKind?: 'MARKET' | 'LIMIT' | 'STOP_LOSS';
    limitPrice?: number;
    stopLossPrice?: number;
    targetPrice?: number;
  }) => api.post('/virtual-trading/orders', data),
  cancelOrder: (orderId: number) => api.delete(`/virtual-trading/orders/${orderId}`),
  getHistory: () => api.get('/virtual-trading/history'),
  resetPortfolio: () => api.post('/virtual-trading/reset'),
  addWatchlist: (symbol: string) => api.post('/virtual-trading/watchlist', { symbol }),
  removeWatchlist: (symbol: string) => api.delete(`/virtual-trading/watchlist/${encodeURIComponent(symbol)}`),
  getLeaderboard: () => api.get('/virtual-trading/leaderboard'),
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
