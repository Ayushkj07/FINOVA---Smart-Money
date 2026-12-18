import React, { useState, useEffect, useRef } from 'react';
import {
  Sparkles,
  Send,
  Bot,
  User,
  AlertTriangle,
  CheckCircle2,
  RefreshCw,
  Copy,
  Check,
  TrendingUp,
  Wallet,
  PiggyBank,
  CreditCard,
  Repeat,
  Plus,
  Trash2,
  ShieldCheck,
  History,
} from 'lucide-react';
import { aiApi, getApiErrorMessage } from '../services/api';
import {
  AiConversationSummary,
  AiStatus,
  BudgetAnalysisResponsePayload,
  FinancialContextSnapshot,
} from '../types';
import { formatCurrency } from '../utils/formatters';
import { useLanguage, SupportedLang } from '../contexts/LanguageContext';

interface BudgetChatMessage {
  id: string;
  sender: 'ai' | 'user';
  text: string;
  modelUsed?: string;
  timestamp: string;
  suggestions?: string[];
}

const BUDGET_QUICK_QUESTIONS = [
  'Where am I spending the most?',
  'How can I save ₹2,000 every month?',
  'Which expenses should I reduce?',
  'Am I spending more than I earn?',
  'Analyse my last three months.',
  'Suggest a realistic monthly budget.',
];

export const AiPage: React.FC = () => {
  const { language } = useLanguage();
  const [activeTab, setActiveTab] = useState<'ANALYSIS' | 'CHAT' | 'HISTORY'>('ANALYSIS');
  const [lang, setLang] = useState<SupportedLang>(language);
  const [status, setStatus] = useState<AiStatus | null>(null);
  const [snapshot, setSnapshot] = useState<FinancialContextSnapshot | null>(null);
  const [loadingContext, setLoadingContext] = useState(false);

  const [analysis, setAnalysis] = useState<BudgetAnalysisResponsePayload | null>(null);
  const [historyList, setHistoryList] = useState<BudgetAnalysisResponsePayload[]>([]);
  const [analyzing, setAnalyzing] = useState(false);
  const [analysisError, setAnalysisError] = useState<string | null>(null);
  const [customQuestion, setCustomQuestion] = useState('');

  // Interactive Budget AI Chat state
  const [conversations, setConversations] = useState<AiConversationSummary[]>([]);
  const [activeConvId, setActiveConvId] = useState<number | undefined>(undefined);
  const [messages, setMessages] = useState<BudgetChatMessage[]>([]);
  const [inputText, setInputText] = useState('');
  const [isSending, setIsSending] = useState(false);
  const [chatError, setChatError] = useState<string | null>(null);
  const [lastFailedPrompt, setLastFailedPrompt] = useState<string | null>(null);
  const [copiedId, setCopiedId] = useState<string | null>(null);

  const messagesEndRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    setLang(language);
  }, [language]);

  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, isSending]);

  const loadInitialData = async () => {
    setLoadingContext(true);
    try {
      const [statusRes, ctxRes, convRes, histRes] = await Promise.all([
        aiApi.getStatus(),
        aiApi.getBudgetContext(),
        aiApi.getConversations('BUDGET_AI'),
        aiApi.getBudgetHistory(),
      ]);
      setStatus(statusRes.data);
      setSnapshot(ctxRes.data);
      setConversations(convRes.data || []);
      const pastAnalyses = histRes.data || [];
      setHistoryList(pastAnalyses);
      if (pastAnalyses.length > 0 && !analysis) {
        setAnalysis(pastAnalyses[0]);
      }
    } catch (err) {
      console.error('Failed to load Personal Budget AI context', err);
    } finally {
      setLoadingContext(false);
    }
  };

  useEffect(() => {
    loadInitialData();
  }, []);

  const runBudgetAnalysis = async (mode: 'analyze' | 'recommend' = 'analyze', overrideQuestion?: string) => {
    setAnalyzing(true);
    setAnalysisError(null);
    const questionText = (overrideQuestion ?? customQuestion).trim();
    try {
      const payload = {
        language: lang,
        question: questionText || undefined,
      };
      const res =
        mode === 'recommend'
          ? await aiApi.recommendBudget(payload)
          : await aiApi.analyzeBudget(payload);
      setAnalysis(res.data);
      setSnapshot(res.data.snapshot);
      const histRes = await aiApi.getBudgetHistory();
      setHistoryList(histRes.data || []);
    } catch (err) {
      setAnalysisError(getApiErrorMessage(err, 'Google Gemini budget analysis failed. Please retry.'));
    } finally {
      setAnalyzing(false);
    }
  };

  const openConversation = async (id: number) => {
    setChatError(null);
    setLastFailedPrompt(null);
    try {
      const res = await aiApi.getConversation(id);
      setActiveConvId(res.data.id);
      setMessages(
        (res.data.messages || []).map((m) => ({
          id: String(m.id),
          sender: m.role === 'USER' ? 'user' : 'ai',
          text: m.content,
          modelUsed: m.modelUsed,
          timestamp: new Date(m.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        }))
      );
    } catch (err) {
      setChatError(getApiErrorMessage(err, 'Unable to load conversation.'));
    }
  };

  const deleteConversation = async (id: number, e: React.MouseEvent) => {
    e.stopPropagation();
    try {
      await aiApi.deleteConversation(id);
      setConversations((prev) => prev.filter((c) => c.id !== id));
      if (activeConvId === id) {
        setActiveConvId(undefined);
        setMessages([]);
      }
    } catch (err) {
      setChatError(getApiErrorMessage(err, 'Failed to delete conversation.'));
    }
  };

  const handleSendMessage = async (textToSend?: string, isRetry = false) => {
    const text = (textToSend || inputText).trim();
    if (!text || isSending) return;

    setChatError(null);
    setLastFailedPrompt(null);

    if (!isRetry) {
      const userMsg: BudgetChatMessage = {
        id: `u-${Date.now()}`,
        sender: 'user',
        text,
        timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
      };
      setMessages((prev) => [...prev, userMsg]);
      if (!textToSend) setInputText('');
    }

    setIsSending(true);
    try {
      const res = await aiApi.chat({
        message: text,
        conversationId: activeConvId,
        language: lang,
        conversationType: 'BUDGET_AI',
      });
      setActiveConvId(res.data.conversationId);
      const aiReply: BudgetChatMessage = {
        id: String(res.data.messageId || Date.now() + 1),
        sender: 'ai',
        text: res.data.response,
        modelUsed: res.data.modelUsed,
        timestamp: new Date(res.data.timestamp).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        suggestions: res.data.suggestions || [],
      };
      setMessages((prev) => [...prev, aiReply]);
      const convRes = await aiApi.getConversations('BUDGET_AI');
      setConversations(convRes.data || []);
    } catch (err) {
      const msg = getApiErrorMessage(err, 'Google Gemini failed to answer your budget question. Please retry.');
      setChatError(msg);
      setLastFailedPrompt(text);
    } finally {
      setIsSending(false);
    }
  };

  const handleCopy = (text: string, id: string) => {
    navigator.clipboard.writeText(text);
    setCopiedId(id);
    setTimeout(() => setCopiedId(null), 1800);
  };

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      {/* Header */}
      <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm flex flex-col lg:flex-row lg:items-center justify-between gap-4">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-2xl font-extrabold text-finova-text">Personal Budget AI</h1>
            <span
              className={`px-2.5 py-0.5 rounded-lg text-[10px] font-black border flex items-center gap-1 ${
                status?.liveReady
                  ? 'bg-sage-50 text-sage-700 border-sage-200'
                  : 'bg-amber-50 text-amber-800 border-amber-200'
              }`}
            >
              <ShieldCheck className="w-3.5 h-3.5" />
              {status
                ? status.liveReady
                  ? `Google Gemini Ready (${status.configuredModel})`
                  : status.statusMessage
                : 'Checking Gemini readiness...'}
            </span>
          </div>
          <p className="text-xs text-finova-muted mt-1">
            Analyses your real MySQL income, expenses, budgets, savings goals, debts, and subscriptions with backend-verified math and Google Gemini insights.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <div className="flex rounded-xl bg-secondary-bg p-1 border border-finova-border">
            {([
              { code: 'en', label: 'EN' },
              { code: 'hi', label: 'हिन्दी' },
              { code: 'mr', label: 'मराठी' },
            ] as const).map((l) => (
              <button
                key={l.code}
                onClick={() => setLang(l.code)}
                className={`px-2.5 py-1.5 rounded-lg text-[11px] font-bold ${
                  lang === l.code ? 'bg-sage-600 text-white' : 'text-finova-muted hover:text-finova-text'
                }`}
              >
                {l.label}
              </button>
            ))}
          </div>

          <div className="flex items-center gap-1 p-1 bg-secondary-bg border border-finova-border rounded-xl">
            <button
              onClick={() => setActiveTab('ANALYSIS')}
              className={`px-3.5 py-1.5 rounded-lg text-xs font-bold transition-all ${
                activeTab === 'ANALYSIS' ? 'bg-white text-primary shadow-xs' : 'text-finova-muted hover:text-finova-text'
              }`}
            >
              Budget Intelligence
            </button>
            <button
              onClick={() => setActiveTab('CHAT')}
              className={`px-3.5 py-1.5 rounded-lg text-xs font-bold transition-all ${
                activeTab === 'CHAT' ? 'bg-white text-primary shadow-xs' : 'text-finova-muted hover:text-finova-text'
              }`}
            >
              Interactive Budget Q&A
            </button>
            <button
              onClick={() => setActiveTab('HISTORY')}
              className={`px-3.5 py-1.5 rounded-lg text-xs font-bold transition-all flex items-center gap-1 ${
                activeTab === 'HISTORY' ? 'bg-white text-primary shadow-xs' : 'text-finova-muted hover:text-finova-text'
              }`}
            >
              <History className="w-3.5 h-3.5" />
              Saved Reports ({historyList.length})
            </button>
          </div>
        </div>
      </div>

      {/* Live MySQL Financial Snapshot Bar */}
      {snapshot && (
        <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3">
          <div className="bg-white rounded-2xl p-4 border border-finova-border">
            <div className="flex items-center gap-1.5 text-[11px] font-bold text-finova-muted">
              <TrendingUp className="w-3.5 h-3.5 text-sage-600" />
              Monthly Income
            </div>
            <p className="text-base font-black text-finova-text mt-1">{formatCurrency(snapshot.monthlyIncome)}</p>
          </div>

          <div className="bg-white rounded-2xl p-4 border border-finova-border">
            <div className="flex items-center gap-1.5 text-[11px] font-bold text-finova-muted">
              <Wallet className="w-3.5 h-3.5 text-primary" />
              Monthly Expenses
            </div>
            <p className="text-base font-black text-finova-text mt-1">{formatCurrency(snapshot.monthlyExpenses)}</p>
          </div>

          <div className="bg-white rounded-2xl p-4 border border-finova-border">
            <div className="flex items-center gap-1.5 text-[11px] font-bold text-finova-muted">
              <PiggyBank className="w-3.5 h-3.5 text-sage-600" />
              Net Savings ({snapshot.savingsRatePercent}%)
            </div>
            <p className={`text-base font-black mt-1 ${snapshot.monthlyNetSavings >= 0 ? 'text-sage-700' : 'text-finova-danger'}`}>
              {formatCurrency(snapshot.monthlyNetSavings)}
            </p>
          </div>

          <div className="bg-white rounded-2xl p-4 border border-finova-border">
            <div className="flex items-center gap-1.5 text-[11px] font-bold text-finova-muted">
              <Sparkles className="w-3.5 h-3.5 text-primary" />
              Budget Used
            </div>
            <p className="text-base font-black text-finova-text mt-1">
              {snapshot.budgetLimit > 0 ? `${snapshot.budgetUtilizationPercent}%` : 'Not set'}
            </p>
          </div>

          <div className="bg-white rounded-2xl p-4 border border-finova-border">
            <div className="flex items-center gap-1.5 text-[11px] font-bold text-finova-muted">
              <CreditCard className="w-3.5 h-3.5 text-amber-600" />
              Borrowed Debt
            </div>
            <p className="text-base font-black text-finova-text mt-1">{formatCurrency(snapshot.totalDebtBalance)}</p>
          </div>

          <div className="bg-white rounded-2xl p-4 border border-finova-border">
            <div className="flex items-center gap-1.5 text-[11px] font-bold text-finova-muted">
              <Repeat className="w-3.5 h-3.5 text-primary" />
              Subscriptions/mo
            </div>
            <p className="text-base font-black text-finova-text mt-1">{formatCurrency(snapshot.monthlySubscriptionTotal)}</p>
          </div>
        </div>
      )}

      {activeTab === 'ANALYSIS' && (
        <div className="space-y-5">
          {/* Action Control Panel */}
          <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-4">
            <div className="flex flex-col md:flex-row gap-3 items-stretch md:items-center justify-between">
              <div className="flex-1">
                <input
                  value={customQuestion}
                  onChange={(e) => setCustomQuestion(e.target.value)}
                  placeholder="Optional focus question (e.g., How can I save ₹2,000 every month or cut dining costs?)..."
                  className="w-full px-4 py-2.5 rounded-xl border border-finova-border text-xs focus:outline-none focus:ring-2 focus:ring-primary/20"
                />
              </div>
              <div className="flex flex-wrap gap-2">
                <button
                  onClick={() => runBudgetAnalysis('analyze')}
                  disabled={analyzing || loadingContext}
                  className="px-4 py-2.5 rounded-xl bg-primary text-white text-xs font-bold flex items-center gap-2 hover:bg-primary-dark disabled:opacity-50"
                >
                  <Sparkles className={`w-4 h-4 ${analyzing ? 'animate-spin' : ''}`} />
                  {analyzing ? 'Analyzing with Gemini...' : 'Run Monthly Budget AI Analysis'}
                </button>
                <button
                  onClick={() => runBudgetAnalysis('recommend')}
                  disabled={analyzing || loadingContext}
                  className="px-4 py-2.5 rounded-xl bg-sage-600 text-white text-xs font-bold flex items-center gap-2 hover:opacity-95 disabled:opacity-50"
                >
                  Smart Budget Recommendations
                </button>
              </div>
            </div>

            {analysisError && (
              <div className="p-4 rounded-2xl bg-red-50 border border-red-200 flex items-center justify-between gap-3">
                <div className="flex items-start gap-2 text-xs text-red-700">
                  <AlertTriangle className="w-4 h-4 flex-shrink-0 mt-0.5" />
                  <span>{analysisError}</span>
                </div>
                <button
                  onClick={() => runBudgetAnalysis('analyze')}
                  disabled={analyzing}
                  className="px-3 py-1.5 rounded-xl bg-white border border-red-300 text-red-700 text-xs font-bold flex items-center gap-1"
                >
                  <RefreshCw className="w-3.5 h-3.5" />
                  Retry
                </button>
              </div>
            )}
          </div>

          {/* Insufficient Data Notice */}
          {snapshot && !snapshot.hasSufficientData && !analysis && (
            <div className="bg-amber-50 border border-amber-200 rounded-3xl p-6 text-xs text-amber-900 space-y-2">
              <div className="flex items-center gap-2 font-extrabold text-sm">
                <AlertTriangle className="w-4 h-4" />
                Insufficient Financial Records in MySQL
              </div>
              <p>
                No income, expense, budget, savings goal, debt, or subscription records were found for {snapshot.periodLabel}. FINOVA will never fabricate financial data—add transactions in Income, Expenses, or Smart Budgets, then run Gemini analysis.
              </p>
            </div>
          )}

          {/* Analysis Results */}
          {analysis && (
            <div className="space-y-5">
              <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <h2 className="text-sm font-extrabold text-finova-text">
                    Executive Financial Summary — {analysis.analysisPeriod}
                  </h2>
                  <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-50 text-primary">
                    {analysis.modelUsed} • {analysis.analysisType}
                  </span>
                </div>
                <p className="text-xs leading-relaxed text-finova-text whitespace-pre-wrap">
                  {analysis.executiveSummary}
                </p>
                {(analysis.recommendedMonthlyBudgetTarget || analysis.recommendedSavingsTarget) && (
                  <div className="grid grid-cols-1 md:grid-cols-2 gap-3 pt-2">
                    {analysis.recommendedMonthlyBudgetTarget && (
                      <div className="p-3.5 rounded-2xl bg-lavender-50 border border-lavender-200">
                        <p className="text-[10px] font-extrabold uppercase text-primary">Recommended Monthly Budget Target</p>
                        <p className="text-xs font-bold text-finova-text mt-1">{analysis.recommendedMonthlyBudgetTarget}</p>
                      </div>
                    )}
                    {analysis.recommendedSavingsTarget && (
                      <div className="p-3.5 rounded-2xl bg-sage-50 border border-sage-200">
                        <p className="text-[10px] font-extrabold uppercase text-sage-700">Recommended Monthly Savings Target</p>
                        <p className="text-xs font-bold text-finova-text mt-1">{analysis.recommendedSavingsTarget}</p>
                      </div>
                    )}
                  </div>
                )}
              </div>

              <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
                <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-3">
                  <h3 className="text-sm font-extrabold text-finova-text">Overspending & Expense Intelligence</h3>
                  {analysis.spendingBehaviourAnalysis && (
                    <p className="text-xs text-finova-text leading-relaxed">{analysis.spendingBehaviourAnalysis}</p>
                  )}
                  {analysis.overspendingAlerts?.length > 0 && (
                    <div className="space-y-1.5">
                      <p className="text-[11px] font-bold text-red-700">Overspending Alerts</p>
                      {analysis.overspendingAlerts.map((item, i) => (
                        <div key={i} className="text-xs p-2.5 rounded-xl bg-red-50 border border-red-100 text-red-800">
                          {item}
                        </div>
                      ))}
                    </div>
                  )}
                  {analysis.unnecessaryExpenses?.length > 0 && (
                    <div className="space-y-1.5">
                      <p className="text-[11px] font-bold text-amber-800">Potentially Reducible / Unnecessary Expenses</p>
                      {analysis.unnecessaryExpenses.map((item, i) => (
                        <div key={i} className="text-xs p-2.5 rounded-xl bg-amber-50 border border-amber-100 text-amber-900">
                          {item}
                        </div>
                      ))}
                    </div>
                  )}
                  {analysis.unusualPatterns?.length > 0 && (
                    <div className="space-y-1">
                      <p className="text-[11px] font-bold text-finova-text">Unusual Patterns</p>
                      <ul className="list-disc pl-4 text-xs text-finova-muted space-y-1">
                        {analysis.unusualPatterns.map((p, i) => <li key={i}>{p}</li>)}
                      </ul>
                    </div>
                  )}
                </div>

                <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-3">
                  <h3 className="text-sm font-extrabold text-finova-text">Smart Budget & Savings Recommendations</h3>
                  <ul className="space-y-2">
                    {[...(analysis.smartBudgetRecommendations || []), ...(analysis.savingsRecommendations || [])].map((rec, i) => (
                      <li key={i} className="flex items-start gap-2 text-xs text-finova-text p-2.5 rounded-xl bg-secondary-bg border border-finova-border">
                        <CheckCircle2 className="w-4 h-4 text-sage-600 flex-shrink-0 mt-0.5" />
                        <span>{rec}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              </div>

              {/* Financial Health, Debt Burden, Month-over-Month & Recurring Subscriptions */}
              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                {analysis.financialHealthInsights && (
                  <div className="bg-white rounded-2xl p-5 border border-finova-border space-y-1.5">
                    <h4 className="text-xs font-extrabold text-primary uppercase">Financial Health Insights</h4>
                    <p className="text-xs text-finova-text leading-relaxed">{analysis.financialHealthInsights}</p>
                  </div>
                )}
                {analysis.debtBurdenAnalysis && (
                  <div className="bg-white rounded-2xl p-5 border border-finova-border space-y-1.5">
                    <h4 className="text-xs font-extrabold text-amber-700 uppercase">Debt Burden Analysis</h4>
                    <p className="text-xs text-finova-text leading-relaxed">{analysis.debtBurdenAnalysis}</p>
                  </div>
                )}
                {analysis.monthOverMonthAnalysis && (
                  <div className="bg-white rounded-2xl p-5 border border-finova-border space-y-1.5">
                    <h4 className="text-xs font-extrabold text-sage-700 uppercase">3-Month Trend Analysis</h4>
                    <p className="text-xs text-finova-text leading-relaxed">{analysis.monthOverMonthAnalysis}</p>
                  </div>
                )}
              </div>

              {/* Suggested Category Caps */}
              {analysis.suggestedCategoryLimits?.length > 0 && (
                <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-3">
                  <h3 className="text-sm font-extrabold text-finova-text">Suggested Category Budget Caps</h3>
                  <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-3">
                    {analysis.suggestedCategoryLimits.map((cap, idx) => (
                      <div key={idx} className="p-4 rounded-2xl bg-secondary-bg border border-finova-border space-y-1">
                        <div className="flex items-center justify-between">
                          <span className="text-xs font-extrabold text-finova-text">{cap.category}</span>
                          <span className="text-xs font-black text-primary">{cap.suggestedMonthlyLimitInr}</span>
                        </div>
                        <p className="text-[11px] text-finova-muted">{cap.rationale}</p>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              <p className="text-[11px] text-finova-muted text-center">{analysis.disclaimer}</p>
            </div>
          )}
        </div>
      )}

      {activeTab === 'CHAT' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
          {/* Saved Budget AI Conversations */}
          <aside className="lg:col-span-3 bg-white rounded-3xl border border-finova-border shadow-sm p-4 flex flex-col h-[600px]">
            <div className="flex items-center justify-between mb-3 pb-2 border-b border-finova-border">
              <h2 className="text-xs font-extrabold uppercase text-finova-text">Budget Q&A History</h2>
              <button
                onClick={() => {
                  setActiveConvId(undefined);
                  setMessages([]);
                  setChatError(null);
                }}
                className="flex items-center gap-1 text-[11px] font-bold text-primary hover:underline"
              >
                <Plus className="w-3.5 h-3.5" />
                New
              </button>
            </div>
            <div className="flex-1 overflow-y-auto space-y-2">
              {conversations.length === 0 && (
                <p className="text-xs text-finova-muted text-center py-8">
                  No Budget Q&A threads yet. Ask a question on the right.
                </p>
              )}
              {conversations.map((c) => (
                <div
                  key={c.id}
                  onClick={() => openConversation(c.id)}
                  className={`cursor-pointer p-3 rounded-2xl border transition-all ${
                    activeConvId === c.id ? 'bg-lavender-50 border-primary' : 'bg-white border-finova-border hover:border-lavender-300'
                  }`}
                >
                  <div className="flex items-start justify-between gap-2">
                    <p className="text-xs font-bold text-finova-text line-clamp-1">{c.title}</p>
                    <button
                      onClick={(e) => deleteConversation(c.id, e)}
                      className="text-finova-muted hover:text-finova-danger"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </div>
                  <p className="text-[11px] text-finova-muted line-clamp-2 mt-1">{c.lastMessagePreview}</p>
                </div>
              ))}
            </div>
          </aside>

          {/* Interactive Budget AI Chat */}
          <section className="lg:col-span-9 bg-white rounded-3xl border border-finova-border shadow-sm flex flex-col h-[600px] overflow-hidden">
            <div className="p-3.5 border-b border-finova-border bg-secondary-bg flex items-center gap-2 overflow-x-auto">
              <Sparkles className="w-4 h-4 text-primary flex-shrink-0" />
              {BUDGET_QUICK_QUESTIONS.map((q) => (
                <button
                  key={q}
                  onClick={() => handleSendMessage(q)}
                  disabled={isSending}
                  className="flex-shrink-0 text-[11px] px-3 py-1.5 rounded-xl bg-white border border-finova-border hover:border-primary text-finova-text font-medium disabled:opacity-50"
                >
                  {q}
                </button>
              ))}
            </div>

            <div className="flex-1 p-6 overflow-y-auto space-y-4">
              {messages.length === 0 && (
                <div className="text-center py-14 space-y-2">
                  <Bot className="w-9 h-9 text-primary mx-auto" />
                  <h2 className="text-sm font-bold text-finova-text">Ask Personal Budget AI About Your Real Finances</h2>
                  <p className="text-xs text-finova-muted max-w-lg mx-auto">
                    Your question is answered by Google Gemini using exact calculations from your MySQL income, expenses, budgets, savings goals, debts, and subscriptions.
                  </p>
                </div>
              )}

              {messages.map((msg) => (
                <div
                  key={msg.id}
                  className={`flex gap-3 max-w-2xl ${msg.sender === 'user' ? 'ml-auto flex-row-reverse' : ''}`}
                >
                  <div
                    className={`w-8 h-8 rounded-xl flex items-center justify-center flex-shrink-0 ${
                      msg.sender === 'ai' ? 'bg-lavender-100 text-primary' : 'bg-primary text-white'
                    }`}
                  >
                    {msg.sender === 'ai' ? <Sparkles className="w-4 h-4" /> : <User className="w-4 h-4" />}
                  </div>

                  <div
                    className={`p-4 rounded-2xl text-xs leading-relaxed ${
                      msg.sender === 'user'
                        ? 'bg-primary text-white rounded-tr-none'
                        : 'bg-secondary-bg text-finova-text border border-finova-border rounded-tl-none'
                    }`}
                  >
                    <div className="whitespace-pre-wrap">{msg.text}</div>
                    {msg.sender === 'ai' && (
                      <div className="mt-2.5 pt-2 border-t border-finova-border flex items-center justify-between gap-2 text-[10px] text-finova-muted">
                        <span>{msg.modelUsed || 'Google Gemini'} • {msg.timestamp}</span>
                        <button
                          onClick={() => handleCopy(msg.text, msg.id)}
                          className="flex items-center gap-1 hover:text-primary"
                        >
                          {copiedId === msg.id ? <Check className="w-3 h-3 text-sage-600" /> : <Copy className="w-3 h-3" />}
                          {copiedId === msg.id ? 'Copied' : 'Copy'}
                        </button>
                      </div>
                    )}
                    {msg.suggestions && msg.suggestions.length > 0 && (
                      <div className="mt-2 flex flex-wrap gap-1.5">
                        {msg.suggestions.map((sug, idx) => (
                          <button
                            key={idx}
                            onClick={() => handleSendMessage(sug)}
                            disabled={isSending}
                            className="text-[11px] px-2.5 py-1 rounded-lg bg-white border border-lavender-200 text-primary font-semibold hover:bg-lavender-50"
                          >
                            {sug}
                          </button>
                        ))}
                      </div>
                    )}
                  </div>
                </div>
              ))}

              {isSending && (
                <div className="flex gap-3 items-center">
                  <div className="w-8 h-8 rounded-xl bg-lavender-100 text-primary flex items-center justify-center">
                    <Bot className="w-4 h-4" />
                  </div>
                  <div className="px-4 py-3 rounded-2xl bg-secondary-bg border border-finova-border flex items-center gap-1.5">
                    <span className="w-2 h-2 rounded-full bg-primary animate-bounce" />
                    <span className="w-2 h-2 rounded-full bg-primary animate-bounce" style={{ animationDelay: '0.15s' }} />
                    <span className="w-2 h-2 rounded-full bg-primary animate-bounce" style={{ animationDelay: '0.3s' }} />
                    <span className="text-[11px] text-finova-muted ml-2">Analysing your budget with Gemini...</span>
                  </div>
                </div>
              )}

              <div ref={messagesEndRef} />
            </div>

            {chatError && (
              <div className="mx-4 mb-2 px-4 py-3 bg-red-50 border border-red-200 rounded-2xl flex items-center justify-between gap-3">
                <div className="flex items-start gap-2 text-xs text-red-700">
                  <AlertTriangle className="w-4 h-4 flex-shrink-0 mt-0.5" />
                  <span>{chatError}</span>
                </div>
                {lastFailedPrompt && (
                  <button
                    onClick={() => handleSendMessage(lastFailedPrompt, true)}
                    disabled={isSending}
                    className="flex items-center gap-1 px-3 py-1.5 rounded-xl bg-white border border-red-300 text-red-700 text-xs font-bold hover:bg-red-100"
                  >
                    <RefreshCw className="w-3.5 h-3.5" />
                    Retry
                  </button>
                )}
              </div>
            )}

            <form
              onSubmit={(e) => {
                e.preventDefault();
                handleSendMessage();
              }}
              className="p-4 border-t border-finova-border flex gap-2 bg-white"
            >
              <input
                value={inputText}
                onChange={(e) => setInputText(e.target.value)}
                disabled={isSending}
                placeholder="Ask about your monthly budget, highest expense categories, or savings target..."
                className="flex-1 px-4 py-2.5 rounded-xl border border-finova-border text-xs focus:outline-none focus:ring-2 focus:ring-primary/20"
              />
              <button
                type="submit"
                disabled={isSending || !inputText.trim()}
                className="px-4 py-2.5 rounded-xl bg-primary text-white text-xs font-bold flex items-center gap-1.5 hover:bg-primary-dark disabled:opacity-50"
              >
                <Send className="w-3.5 h-3.5" />
                Ask
              </button>
            </form>
          </section>
        </div>
      )}

      {activeTab === 'HISTORY' && (
        <div className="space-y-4">
          {historyList.length === 0 ? (
            <div className="bg-white rounded-3xl p-10 border border-finova-border text-center text-xs text-finova-muted">
              No saved Personal Budget AI reports yet. Run a Monthly Budget AI Analysis to save one.
            </div>
          ) : (
            historyList.map((item, idx) => (
              <div
                key={item.analysisId || idx}
                onClick={() => {
                  setAnalysis(item);
                  setActiveTab('ANALYSIS');
                }}
                className="cursor-pointer bg-white rounded-2xl p-5 border border-finova-border hover:border-primary transition-all space-y-2"
              >
                <div className="flex items-center justify-between">
                  <span className="text-xs font-extrabold text-finova-text">
                    {item.analysisPeriod} — {item.analysisType}
                  </span>
                  <span className="text-[11px] text-finova-muted">
                    {item.modelUsed} • {new Date(item.createdAt).toLocaleString()}
                  </span>
                </div>
                <p className="text-xs text-finova-muted line-clamp-2">{item.executiveSummary}</p>
              </div>
            ))
          )}
        </div>
      )}
    </div>
  );
};
