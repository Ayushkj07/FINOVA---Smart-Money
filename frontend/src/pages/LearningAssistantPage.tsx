import React, { useEffect, useRef, useState } from 'react';
import {
  Send,
  Trash2,
  BookOpen,
  Sparkles,
  Bot,
  User,
  Plus,
  MessageSquare,
  AlertTriangle,
  RefreshCw,
  Copy,
  Check,
  ShieldCheck,
} from 'lucide-react';
import { aiApi, getApiErrorMessage } from '../services/api';
import { useLanguage, SupportedLang } from '../contexts/LanguageContext';
import { AiConversationSummary, AiStatus } from '../types';

interface UiChatMessage {
  id: string;
  role: 'USER' | 'ASSISTANT';
  content: string;
  modelUsed?: string;
  createdAt?: string;
  suggestions?: string[];
}

export const LearningAssistantPage: React.FC = () => {
  const { language } = useLanguage();
  const [difficulty, setDifficulty] = useState<'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED'>('BEGINNER');
  const [chatLang, setChatLang] = useState<SupportedLang>(language);
  const [conversations, setConversations] = useState<AiConversationSummary[]>([]);
  const [activeConversationId, setActiveConversationId] = useState<number | undefined>(undefined);
  const [messages, setMessages] = useState<UiChatMessage[]>([]);
  const [input, setInput] = useState('');
  const [sending, setSending] = useState(false);
  const [loadingHistory, setLoadingHistory] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [lastFailedPrompt, setLastFailedPrompt] = useState<string | null>(null);
  const [aiStatus, setAiStatus] = useState<AiStatus | null>(null);
  const [copiedId, setCopiedId] = useState<string | null>(null);
  const endRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    setChatLang(language);
  }, [language]);

  const loadConversations = async (selectLatest = false) => {
    setLoadingHistory(true);
    try {
      const [convRes, statusRes] = await Promise.all([
        aiApi.getConversations('FINANCIAL_ASSISTANT'),
        aiApi.getStatus(),
      ]);
      const list = convRes.data || [];
      setConversations(list);
      setAiStatus(statusRes.data);
      if (selectLatest && list.length > 0 && !activeConversationId) {
        await openConversation(list[0].id);
      }
    } catch (err) {
      console.error('Failed to load assistant metadata', err);
    } finally {
      setLoadingHistory(false);
    }
  };

  useEffect(() => {
    loadConversations(false);
  }, []);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, sending]);

  const openConversation = async (id: number) => {
    setError(null);
    setLastFailedPrompt(null);
    try {
      const res = await aiApi.getConversation(id);
      setActiveConversationId(res.data.id);
      const langCode = res.data.language as SupportedLang;
      if (langCode === 'en' || langCode === 'hi' || langCode === 'mr') {
        setChatLang(langCode);
      }
      setMessages(
        (res.data.messages || []).map((m) => ({
          id: String(m.id),
          role: m.role,
          content: m.content,
          modelUsed: m.modelUsed,
          createdAt: m.createdAt,
        }))
      );
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to load conversation history.'));
    }
  };

  const startNewConversation = () => {
    setActiveConversationId(undefined);
    setMessages([]);
    setError(null);
    setLastFailedPrompt(null);
  };

  const handleDeleteConversation = async (id: number, e?: React.MouseEvent) => {
    e?.stopPropagation();
    try {
      await aiApi.deleteConversation(id);
      setConversations((prev) => prev.filter((c) => c.id !== id));
      if (activeConversationId === id) {
        startNewConversation();
      }
    } catch (err) {
      setError(getApiErrorMessage(err, 'Unable to delete conversation.'));
    }
  };

  const sendMessage = async (textToSend?: string, isRetry = false) => {
    const prompt = (textToSend ?? input).trim();
    if (!prompt || sending) return;

    setError(null);
    setLastFailedPrompt(null);
    if (!textToSend && !isRetry) {
      setInput('');
    }

    if (!isRetry) {
      const optimisticUser: UiChatMessage = {
        id: `u-${Date.now()}`,
        role: 'USER',
        content: prompt,
        createdAt: new Date().toISOString(),
      };
      setMessages((prev) => [...prev, optimisticUser]);
    }

    setSending(true);
    try {
      const res = await aiApi.chat({
        message: prompt,
        conversationId: activeConversationId,
        language: chatLang,
        difficultyLevel: difficulty,
        conversationType: 'FINANCIAL_ASSISTANT',
      });

      setActiveConversationId(res.data.conversationId);
      const assistantMsg: UiChatMessage = {
        id: String(res.data.messageId || `a-${Date.now()}`),
        role: 'ASSISTANT',
        content: res.data.response,
        modelUsed: res.data.modelUsed,
        createdAt: res.data.timestamp,
        suggestions: res.data.suggestions || [],
      };
      setMessages((prev) => [...prev, assistantMsg]);
      await loadConversations(false);
    } catch (err: any) {
      const errMsg = getApiErrorMessage(err, 'Google Gemini could not process your request. Please retry.');
      setError(errMsg);
      setLastFailedPrompt(prompt);
    } finally {
      setSending(false);
    }
  };

  const handleCopy = (id: string, text: string) => {
    navigator.clipboard.writeText(text);
    setCopiedId(id);
    setTimeout(() => setCopiedId(null), 1800);
  };

  const suggestedQuestions = [
    'How can I save more money?',
    'Analyse my monthly expenses.',
    'How can I reduce unnecessary spending?',
    'Explain mutual funds.',
    'How much should I save every month?',
    'How do SIPs, ETFs, and debt management work?',
  ];

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-10">
      {/* Header */}
      <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm flex flex-col lg:flex-row lg:items-center justify-between gap-4">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
              AI Financial Assistant
            </span>
            <span
              className={`text-[11px] font-bold px-2.5 py-1 rounded-lg border flex items-center gap-1 ${
                aiStatus?.liveReady
                  ? 'bg-sage-50 text-sage-700 border-sage-200'
                  : 'bg-amber-50 text-amber-800 border-amber-200'
              }`}
            >
              <ShieldCheck className="w-3.5 h-3.5" />
              {aiStatus
                ? aiStatus.liveReady
                  ? `Google Gemini Live (${aiStatus.configuredModel})`
                  : aiStatus.statusMessage
                : 'Connecting to Gemini status...'}
            </span>
          </div>
          <h1 className="text-2xl font-extrabold text-finova-text mt-2">
            AI Financial Assistant
          </h1>
          <p className="text-xs text-finova-muted mt-1">
            Real-time conversational assistant powered by Google Gemini for personal finance, budgets, stocks, mutual funds, SIPs, ETFs, debt management, and financial literacy in English, Hindi, or Marathi.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <div className="flex rounded-xl bg-secondary-bg p-1 border border-finova-border">
            {(['BEGINNER', 'INTERMEDIATE', 'ADVANCED'] as const).map((lvl) => (
              <button
                key={lvl}
                onClick={() => setDifficulty(lvl)}
                className={`px-3 py-1.5 rounded-lg text-[11px] font-bold transition-colors ${
                  difficulty === lvl ? 'bg-primary text-white shadow-xs' : 'text-finova-muted hover:text-finova-text'
                }`}
              >
                {lvl}
              </button>
            ))}
          </div>

          <div className="flex rounded-xl bg-secondary-bg p-1 border border-finova-border">
            {([
              { code: 'en', label: 'EN' },
              { code: 'hi', label: 'हिन्दी' },
              { code: 'mr', label: 'मराठी' },
            ] as const).map((l) => (
              <button
                key={l.code}
                onClick={() => setChatLang(l.code)}
                className={`px-2.5 py-1.5 rounded-lg text-[11px] font-bold ${
                  chatLang === l.code ? 'bg-sage-600 text-white' : 'text-finova-muted hover:text-finova-text'
                }`}
              >
                {l.label}
              </button>
            ))}
          </div>

          <button
            onClick={startNewConversation}
            className="flex items-center gap-1.5 px-3 py-2 rounded-xl bg-primary text-white text-xs font-bold hover:bg-primary-dark"
          >
            <Plus className="w-3.5 h-3.5" />
            New Chat
          </button>
        </div>
      </div>

      {/* Main Split Workspace: Saved History + Live Gemini Chat */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
        {/* Conversation History Sidebar */}
        <aside className="lg:col-span-3 bg-white rounded-3xl border border-finova-border shadow-sm p-4 flex flex-col h-[620px]">
          <div className="flex items-center justify-between mb-3 pb-2 border-b border-finova-border">
            <h2 className="text-xs font-extrabold uppercase tracking-wider text-finova-text">
              Conversations
            </h2>
            <button
              onClick={() => loadConversations(false)}
              className="text-finova-muted hover:text-primary"
              title="Refresh conversations"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${loadingHistory ? 'animate-spin' : ''}`} />
            </button>
          </div>

          <div className="flex-1 overflow-y-auto space-y-2 pr-1">
            {conversations.length === 0 && !loadingHistory && (
              <div className="text-center py-10 px-2">
                <MessageSquare className="w-6 h-6 text-lavender-300 mx-auto mb-2" />
                <p className="text-xs text-finova-muted">
                  No saved conversations yet. Send a message to begin.
                </p>
              </div>
            )}

            {conversations.map((conv) => (
              <div
                key={conv.id}
                onClick={() => openConversation(conv.id)}
                className={`group cursor-pointer rounded-2xl p-3 border transition-all ${
                  activeConversationId === conv.id
                    ? 'bg-lavender-50 border-primary'
                    : 'bg-white border-finova-border hover:border-lavender-300'
                }`}
              >
                <div className="flex items-start justify-between gap-2">
                  <p className="text-xs font-bold text-finova-text line-clamp-1">{conv.title}</p>
                  <button
                    onClick={(e) => handleDeleteConversation(conv.id, e)}
                    className="text-finova-muted hover:text-finova-danger p-0.5 flex-shrink-0"
                    title="Delete conversation"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
                {conv.lastMessagePreview && (
                  <p className="text-[11px] text-finova-muted line-clamp-2 mt-1">
                    {conv.lastMessagePreview}
                  </p>
                )}
                <div className="flex items-center justify-between mt-2 text-[10px] text-finova-muted">
                  <span className="uppercase font-semibold">{conv.language}</span>
                  <span>{conv.messageCount} msgs</span>
                </div>
              </div>
            ))}
          </div>
        </aside>

        {/* Chat Area */}
        <section className="lg:col-span-9 bg-white rounded-3xl border border-finova-border shadow-sm overflow-hidden flex flex-col h-[620px]">
          {/* Suggested Questions Bar */}
          <div className="p-3.5 border-b border-finova-border bg-secondary-bg flex items-center gap-2 overflow-x-auto">
            <BookOpen className="w-4 h-4 text-primary flex-shrink-0" />
            {suggestedQuestions.map((topic) => (
              <button
                key={topic}
                onClick={() => sendMessage(topic)}
                disabled={sending}
                className="flex-shrink-0 text-[11px] px-3 py-1.5 rounded-xl bg-white border border-finova-border hover:border-primary text-finova-text font-medium disabled:opacity-50"
              >
                {topic}
              </button>
            ))}
          </div>

          {/* Messages */}
          <div className="flex-1 p-6 overflow-y-auto space-y-4">
            {messages.length === 0 && (
              <div className="text-center py-14 space-y-3">
                <div className="w-12 h-12 rounded-2xl bg-lavender-100 text-primary flex items-center justify-center mx-auto">
                  <Sparkles className="w-6 h-6" />
                </div>
                <h2 className="text-sm font-bold text-finova-text">Ask FINOVA AI Anything About Money & Investing</h2>
                <p className="text-xs text-finova-muted max-w-lg mx-auto">
                  Every message calls the live Google Gemini API, preserves your conversation thread in MySQL, and explains topics in English, Hindi, or Marathi.
                </p>
              </div>
            )}

            {messages.map((m) => (
              <div key={m.id} className={`flex gap-3 ${m.role === 'USER' ? 'justify-end' : 'justify-start'}`}>
                {m.role !== 'USER' && (
                  <div className="w-8 h-8 rounded-xl bg-lavender-100 text-primary flex items-center justify-center flex-shrink-0">
                    <Bot className="w-4 h-4" />
                  </div>
                )}

                <div
                  className={`max-w-2xl rounded-2xl p-4 text-xs leading-relaxed ${
                    m.role === 'USER'
                      ? 'bg-primary text-white rounded-tr-none'
                      : 'bg-secondary-bg border border-finova-border text-finova-text rounded-tl-none'
                  }`}
                >
                  <div className="whitespace-pre-wrap">{m.content}</div>

                  {m.role !== 'USER' && (
                    <div className="mt-2.5 pt-2 border-t border-finova-border/70 flex items-center justify-between gap-2 text-[10px] text-finova-muted">
                      <span>{m.modelUsed ? `Model: ${m.modelUsed}` : 'Google Gemini'}</span>
                      <button
                        onClick={() => handleCopy(m.id, m.content)}
                        className="flex items-center gap-1 hover:text-primary"
                      >
                        {copiedId === m.id ? <Check className="w-3 h-3 text-sage-600" /> : <Copy className="w-3 h-3" />}
                        {copiedId === m.id ? 'Copied' : 'Copy'}
                      </button>
                    </div>
                  )}

                  {m.role !== 'USER' && m.suggestions && m.suggestions.length > 0 && (
                    <div className="mt-2.5 flex flex-wrap gap-1.5">
                      {m.suggestions.map((fq, i) => (
                        <button
                          key={i}
                          onClick={() => sendMessage(fq)}
                          disabled={sending}
                          className="text-[11px] px-2.5 py-1 rounded-lg bg-white border border-lavender-200 text-primary font-semibold hover:bg-lavender-50"
                        >
                          {fq}
                        </button>
                      ))}
                    </div>
                  )}
                </div>

                {m.role === 'USER' && (
                  <div className="w-8 h-8 rounded-xl bg-sage-100 text-sage-700 flex items-center justify-center flex-shrink-0">
                    <User className="w-4 h-4" />
                  </div>
                )}
              </div>
            ))}

            {sending && (
              <div className="flex gap-3 items-center">
                <div className="w-8 h-8 rounded-xl bg-lavender-100 text-primary flex items-center justify-center">
                  <Bot className="w-4 h-4" />
                </div>
                <div className="px-4 py-3 rounded-2xl bg-secondary-bg border border-finova-border flex items-center gap-1.5">
                  <span className="w-2 h-2 rounded-full bg-primary animate-bounce" />
                  <span className="w-2 h-2 rounded-full bg-primary animate-bounce" style={{ animationDelay: '0.15s' }} />
                  <span className="w-2 h-2 rounded-full bg-primary animate-bounce" style={{ animationDelay: '0.3s' }} />
                  <span className="text-[11px] text-finova-muted ml-2">Generating Gemini response...</span>
                </div>
              </div>
            )}

            <div ref={endRef} />
          </div>

          {/* API Error Banner with Retry */}
          {error && (
            <div className="mx-4 mb-2 px-4 py-3 bg-red-50 border border-red-200 rounded-2xl flex items-center justify-between gap-3">
              <div className="flex items-start gap-2 text-xs text-red-700">
                <AlertTriangle className="w-4 h-4 flex-shrink-0 mt-0.5" />
                <span>{error}</span>
              </div>
              {lastFailedPrompt && (
                <button
                  onClick={() => sendMessage(lastFailedPrompt, true)}
                  disabled={sending}
                  className="flex items-center gap-1 px-3 py-1.5 rounded-xl bg-white border border-red-300 text-red-700 text-xs font-bold hover:bg-red-100 flex-shrink-0"
                >
                  <RefreshCw className="w-3.5 h-3.5" />
                  Retry
                </button>
              )}
            </div>
          )}

          {/* Input Bar */}
          <form
            onSubmit={(e) => {
              e.preventDefault();
              sendMessage();
            }}
            className="p-4 border-t border-finova-border flex gap-2 bg-white"
          >
            <input
              value={input}
              onChange={(e) => setInput(e.target.value)}
              disabled={sending}
              placeholder="Ask about saving money, expenses, SIPs, mutual funds, ETFs, or debt management..."
              className="flex-1 px-4 py-2.5 rounded-xl border border-finova-border text-xs focus:outline-none focus:ring-2 focus:ring-primary/20"
            />
            <button
              type="submit"
              disabled={sending || !input.trim()}
              className="px-4 py-2.5 rounded-xl bg-primary text-white text-xs font-bold flex items-center gap-1.5 hover:bg-primary-dark disabled:opacity-50"
            >
              <Send className="w-3.5 h-3.5" />
              Send
            </button>
          </form>
        </section>
      </div>
    </div>
  );
};
