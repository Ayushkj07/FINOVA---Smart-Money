export type RoleType = 'ROLE_STUDENT' | 'ROLE_ADMIN';

export type PaymentMethod = 'CASH' | 'UPI' | 'DEBIT_CARD' | 'CREDIT_CARD' | 'BANK_TRANSFER';

export type RecurrencePeriod = 'NONE' | 'DAILY' | 'WEEKLY' | 'MONTHLY' | 'YEARLY';

export type DebtType = 'BORROWED' | 'LENT';

export type DebtStatus = 'ACTIVE' | 'PAID' | 'OVERDUE';

export type BillingCycle = 'WEEKLY' | 'MONTHLY' | 'ANNUAL';

export type SplitType = 'EQUAL' | 'EXACT' | 'PERCENTAGE';

export type SentimentType = 'PROUD' | 'NEUTRAL' | 'REGRETFUL' | 'MOTIVATED';

export interface User {
  id: number;
  email: string;
  fullName: string;
  roles: string[];
  collegeName?: string;
  studentStatus?: string;
  currency: string;
  avatarUrl?: string;
  phoneNumber?: string;
  monthlyAllowance?: number;
  financialGoalSummary?: string;
  timezone?: string;
  notificationEmailEnabled?: boolean;
  notificationInAppEnabled?: boolean;
}

export interface AuthResponse {
  token?: string;
  tokenType?: string;
  refreshToken?: string;
  id?: number;
  email?: string;
  fullName?: string;
  roles?: string[];
  collegeName?: string;
  currency?: string;
  studentStatus?: string;
  profilePictureUrl?: string;
  otpRequired?: boolean;
  challengeId?: string;
  maskedEmail?: string;
  expiresInSeconds?: number;
  resendCooldownSeconds?: number;
}

export interface GoogleAuthChallengeResponse {
  challengeRequired?: boolean;
  challengeId?: string;
  email?: string;
  maskedEmail?: string;
  expiresInSeconds?: number;
  resendCooldownSeconds?: number;
  message?: string;
  token?: string;
  refreshToken?: string;
  id?: number;
  fullName?: string;
  roles?: string[];
  collegeName?: string;
  currency?: string;
  studentStatus?: string;
  profilePictureUrl?: string;
}

export interface DashboardSummary {
  totalBalance: number;
  monthlyIncome: number;
  monthlyExpenses: number;
  totalSavings: number;
  outstandingDebt: number;
  remainingMonthlyBudget: number;
  totalMonthlyBudgetLimit: number;
  budgetUtilizationPercentage: number;
  monthlySubscriptionsSpend?: number;
  incomeChangePercentage: number;
  expenseChangePercentage: number;
  savingsChangePercentage: number;
  balanceChangePercentage: number;
  studentName: string;
  currency: string;
}

export interface ChartPoint {
  label: string;
  income: number;
  expense: number;
  savings: number;
}

export interface CategoryPieSlice {
  name: string;
  value: number;
  color: string;
  percentage: number;
}

export interface SpendingBarPoint {
  period: string;
  amount: number;
}

export interface DashboardAnalytics {
  incomeVsExpenseTrend: ChartPoint[];
  expenseCategoryBreakdown: CategoryPieSlice[];
  monthlySpendingTrend: SpendingBarPoint[];
  savingsGrowthTrend: ChartPoint[];
  budgetUtilization: number;
  savingsRate: number;
}

export interface HealthScore {
  overallScore: number;
  grade: string;
  savingsRateScore: number;
  budgetDisciplineScore: number;
  spendingConsistencyScore: number;
  debtManagementScore: number;
  emergencySavingsScore: number;
  suggestions: string[];
  strengths?: string[];
  educationalDisclaimer?: string;
}

export interface Income {
  id: number;
  title: string;
  amount: number;
  category: string;
  categoryName?: string;
  date?: string;
  incomeDate?: string;
  paymentMethod: PaymentMethod;
  description?: string;
  isRecurring: boolean;
  recurrencePeriod?: RecurrencePeriod;
  createdAt?: string;
}

export interface Expense {
  id: number;
  title: string;
  amount: number;
  categoryId?: number;
  categoryName: string;
  date?: string;
  expenseDate?: string;
  paymentMethod: PaymentMethod;
  description?: string;
  receiptUrl?: string;
  isRecurring: boolean;
  recurrencePeriod?: RecurrencePeriod;
  createdAt?: string;
}

export interface BudgetCategory {
  id?: number;
  categoryName: string;
  limitAmount?: number;
  allocatedAmount?: number;
  spentAmount: number;
  remainingAmount?: number;
  utilizationPercentage?: number;
  alertLevel?: 'NORMAL' | 'WARNING' | 'HIGH_WARNING' | 'EXCEEDED';
}

export interface Budget {
  id: number;
  name?: string;
  month: number;
  year: number;
  periodType?: 'MONTHLY' | 'WEEKLY';
  totalBudgetLimit: number;
  totalSpentAmount?: number;
  spentAmount?: number;
  totalRemainingAmount?: number;
  totalUtilizationPercentage?: number;
  alertLevel?: string;
  categories: BudgetCategory[];
}

export interface SavingsContribution {
  id: number;
  amount: number;
  contributionDate: string;
  notes?: string;
}

export interface SavingsGoal {
  id: number;
  name?: string;
  goalName?: string;
  targetAmount: number;
  currentAmount: number;
  remainingAmount?: number;
  progressPercentage?: number;
  targetDate: string;
  estimatedCompletionDate?: string;
  category?: string;
  description?: string;
  status?: string;
  contributions?: SavingsContribution[];
}

export interface DebtRepayment {
  id: number;
  amount: number;
  paymentDate: string;
  notes?: string;
}

export interface Debt {
  id: number;
  type?: DebtType;
  debtType?: DebtType;
  counterpartyName?: string;
  personName?: string;
  counterpartyContact?: string;
  initialAmount: number;
  outstandingBalance?: number;
  remainingAmount?: number;
  totalPaid?: number;
  interestRate?: number;
  emiAmount?: number;
  dueDate: string;
  description?: string;
  status: DebtStatus;
  repayments?: DebtRepayment[];
}

export interface Subscription {
  id: number;
  name: string;
  amount: number;
  billingCycle: BillingCycle;
  category: string;
  startDate?: string;
  nextRenewalDate?: string;
  nextBillingDate?: string;
  isActive: boolean;
  reminderDaysBefore?: number;
  remindBeforeDays?: number;
  description?: string;
  daysUntilRenewal?: number;
}

export interface AiChatMessage {
  id: string;
  sender: 'user' | 'assistant';
  content: string;
  timestamp: string;
  suggestions?: string[];
  disclaimer?: string;
}

export interface AiInsightCard {
  type: string;
  title: string;
  description: string;
  severity: 'INFO' | 'POSITIVE' | 'WARNING' | 'CRITICAL';
  icon: string;
  actionText: string;
}

export interface AiInsights {
  monthlySummary?: string;
  insights?: AiInsightCard[];
  topSavingOpportunities?: string[];
  financialTips?: string[];
  spendingAnomalies?: string[];
  budgetOptimizationSuggestions?: string[];
  predictedNextMonthSpending?: number;
  disclaimer: string;
}

export interface SplitMember {
  id: number;
  name?: string;
  memberName?: string;
  email?: string;
  owedAmount?: number;
  allocatedAmount?: number;
  paidAmount?: number;
  isPaid?: boolean;
  hasPaid?: boolean;
}

export interface ExpenseSplit {
  id: number;
  title: string;
  totalAmount: number;
  splitType: SplitType;
  isSettled: boolean;
  members: SplitMember[];
  createdAt?: string;
}

export interface FinancialJournal {
  id: number;
  title: string;
  entryDate: string;
  notes?: string;
  reflectionText?: string;
  sentiment: SentimentType;
  category?: string;
  tags?: string;
  createdAt?: string;
}

export interface ChallengeParticipant {
  id: number;
  challengeId: number;
  challengeTitle: string;
  challengeDescription: string;
  targetSavings: number;
  durationDays: number;
  badgeName: string;
  badgeIcon: string;
  startDate: string;
  endDate: string;
  currentProgress: number;
  progressPercentage: number;
  status: string;
}

export interface NotificationItem {
  id: number;
  title: string;
  message: string;
  type: 'BUDGET_ALERT' | 'BILL_REMINDER' | 'GOAL_MILESTONE' | 'AI_TIP' | 'SYSTEM' | 'FRAUD_ALERT' | 'GOAL_REMINDER' | 'LEARNING_REMINDER' | 'AWARENESS_ALERT';
  isRead: boolean;
  actionUrl?: string;
  createdAt: string;
}

export interface AdminStats {
  totalUsers?: number;
  totalStudents?: number;
  activeUsers?: number;
  newRegistrationsThisMonth?: number;
  totalTransactionsRecorded?: number;
  totalPlatformVolume: number;
  totalAiQueries?: number;
  systemStatus?: string;
  databaseHealth?: string;
  openSupportTickets?: number;
  openTicketsCount?: number;
  activeBudgetsCount?: number;
}

export interface UserAdminView {
  id: number;
  email: string;
  fullName: string;
  collegeName?: string;
  studentStatus?: string;
  currency: string;
  isActive: boolean;
  isVerified: boolean;
  roles: string[];
  createdAt: string;
}

export interface SupportTicket {
  id: number;
  userId?: number;
  userEmail?: string;
  studentEmail?: string;
  userName?: string;
  subject: string;
  message: string;
  status: string;
  priority?: string;
  adminResponse?: string;
  createdAt?: string;
  updatedAt?: string;
}

// --- GOOGLE INTEGRATION SUITE TYPES ---
export interface GoogleServiceStatus {
  serviceName: 'AUTH' | 'CALENDAR' | 'SHEETS' | 'DRIVE' | 'GMAIL' | 'MAPS' | string;
  connectionStatus: 'CONNECTED' | 'DISCONNECTED' | 'ERROR';
  connected: boolean;
  scopes: string;
  lastSyncAt: string | null;
  description: string;
}

export interface GoogleIntegrationStatus {
  hasGoogleAccountLinked: boolean;
  googleEmail: string | null;
  googleName: string | null;
  profilePicture: string | null;
  linkedAt: string | null;
  services: GoogleServiceStatus[];
}

export interface GoogleConnectResponse {
  authUrl: string;
  service: string;
  state: string;
  scope?: string;
}

export interface GoogleCalendarSyncResult {
  syncedCount: number;
  updatedCount: number;
  deletedCount: number;
  errorsCount: number;
  message: string;
  details: string[];
}

export interface GoogleCalendarEvent {
  id: number;
  financialRecordId: number;
  googleEventId: string;
  eventType: string;
  eventDate: string;
  syncStatus: string;
  title: string;
  description: string;
  createdAt: string;
}

export interface GoogleSheetsExportResponse {
  spreadsheetId: string;
  spreadsheetUrl: string;
  title: string;
  sheetsExportedCount: number;
  message: string;
}

export interface GoogleDriveFile {
  id: number;
  googleFileId: string;
  fileName: string;
  fileType: string;
  folderPath: string;
  fileSize: number;
  webLink: string;
  uploadedAt: string;
}

export interface GoogleDriveUploadResponse {
  fileId: string;
  fileName: string;
  fileType: string;
  folderPath: string;
  webLink: string;
  fileSize: number;
  message: string;
}

export interface GoogleSyncLog {
  id: number;
  serviceName: string;
  syncStatus: string;
  errorMessage: string | null;
  details: string;
  syncedAt: string;
}

export interface AiStatus {
  enabled: boolean;
  apiKeyConfigured: boolean;
  liveReady: boolean;
  configuredModel: string;
  rateLimitPerHour: number;
  remainingQuotaThisHour: number;
  statusMessage: string;
}

export interface AiChatRequestPayload {
  message: string;
  conversationId?: number;
  conversationContext?: string;
  language?: string;
  difficultyLevel?: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';
  conversationType?: 'FINANCIAL_ASSISTANT' | 'BUDGET_AI';
}

export interface AiChatResponsePayload {
  conversationId: number;
  conversationTitle: string;
  conversationType: string;
  language: string;
  messageId: number;
  response: string;
  suggestions: string[];
  modelUsed: string;
  timestamp: string;
  disclaimer: string;
}

export interface AiConversationSummary {
  id: number;
  title: string;
  conversationType: string;
  language: string;
  messageCount: number;
  lastMessagePreview?: string;
  createdAt: string;
  updatedAt: string;
}

export interface AiMessageItem {
  id: number;
  role: 'USER' | 'ASSISTANT';
  content: string;
  modelUsed?: string;
  createdAt: string;
}

export interface AiConversationDetail {
  id: number;
  title: string;
  conversationType: string;
  language: string;
  createdAt: string;
  updatedAt: string;
  messages: AiMessageItem[];
}

export interface CategoryBudgetComparison {
  category: string;
  budgetedLimit: number;
  actualSpent: number;
  remaining: number;
  utilizationPercent: number;
}

export interface MonthlyTrendItem {
  monthLabel: string;
  income: number;
  expenses: number;
  netSavings: number;
}

export interface FinancialContextSnapshot {
  periodLabel: string;
  month: number;
  year: number;
  hasSufficientData: boolean;
  monthlyIncome: number;
  monthlyExpenses: number;
  monthlyNetSavings: number;
  savingsRatePercent: number;
  budgetLimit: number;
  budgetUtilizationPercent: number;
  budgetRemaining: number;
  totalSavingsBalance: number;
  totalDebtBalance: number;
  monthlySubscriptionTotal: number;
  activeSubscriptionCount: number;
  savingsGoalCount: number;
  activeDebtCount: number;
  transactionCountThisMonth: number;
  categoryBreakdown: Record<string, number>;
  budgetCategoryComparisons: CategoryBudgetComparison[];
  threeMonthTrend: MonthlyTrendItem[];
  activeSubscriptions: { name: string; amount: number; billingCycle: string; category: string }[];
  savingsGoals: { name: string; currentAmount: number; targetAmount: number; progressPercent: number; targetDate?: string }[];
  activeDebts: { counterparty: string; outstandingBalance: number; emiAmount: number; interestRate: number; dueDate?: string }[];
}

export interface RecommendedCategoryLimit {
  category: string;
  suggestedMonthlyLimitInr: string;
  rationale: string;
}

export interface BudgetAnalysisResponsePayload {
  analysisId?: number;
  analysisType: string;
  analysisPeriod: string;
  language: string;
  modelUsed: string;
  insufficientData: boolean;
  snapshot: FinancialContextSnapshot;
  executiveSummary: string;
  spendingBehaviourAnalysis: string;
  financialHealthInsights: string;
  debtBurdenAnalysis: string;
  monthOverMonthAnalysis: string;
  recommendedMonthlyBudgetTarget: string;
  recommendedSavingsTarget: string;
  overspendingAlerts: string[];
  unnecessaryExpenses: string[];
  unusualPatterns: string[];
  recurringExpenseInsights: string[];
  smartBudgetRecommendations: string[];
  savingsRecommendations: string[];
  actionableSteps: string[];
  suggestedCategoryLimits: RecommendedCategoryLimit[];
  disclaimer: string;
  createdAt: string;
}

export interface ScannerHealthStatus {
  enabled: boolean;
  daemonReachable: boolean;
  signaturesLoaded: boolean;
  engineVersion: string;
  hostConfigured: string;
  portConfigured: number;
  message: string;
}

export interface StructuralCheckSummary {
  detectedFormat: string;
  declaredMimeType: string;
  mimeMatched: boolean;
  magicBytesValid: boolean;
  imageDecoded: boolean;
  reEncodedSanitized: boolean;
  width?: number;
  height?: number;
  anomalyFlags: string[];
}

export interface GeminiImageScamResult {
  aiAnalysisStatus: string;
  detectedSuspiciousContent: string;
  explanation: string;
  warningSigns: string[];
  riskScore: number | null;
  riskCategory: string;
  recommendedActions: string[];
  extractedText: string;
  modelUsed: string;
  errorMessage?: string;
}

export interface SecureImageScanResponse {
  scanId: string;
  originalFilename: string;
  fileType: string;
  fileSize: number;
  fileHash: string;
  antivirusStatus: 'CLEAN' | 'MALICIOUS' | 'SUSPICIOUS' | 'SCAN_FAILED';
  detectedThreat?: string;
  scannerEngine?: string;
  aiAnalysisStatus: 'COMPLETED' | 'BLOCKED' | 'FAILED' | 'NOT_RUN';
  finalSecurityResult: string;
  riskScore: number | null;
  riskCategory: string;
  scamDetected: boolean;
  securityNotice: string;
  safetyDisclaimer: string;
  quarantined: boolean;
  structuralChecks?: StructuralCheckSummary;
  aiScamAnalysis?: GeminiImageScamResult;
  scamAnalysisId?: number;
  scanTimestamp: string;
}
