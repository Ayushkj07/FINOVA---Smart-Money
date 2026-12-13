import React, { useEffect, useRef, useState } from 'react';
import { Send, Trash2, BookOpen, Sparkles, Bot, User } from 'lucide-react';
import { educationApi } from '../services/api';
import { useLanguage, SupportedLang } from '../contexts/LanguageContext';

export const LearningAssistantPage: React.FC = () => {
  const { language } = useLanguage();
  const [difficulty, setDifficulty] = useState<'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED'>('BEGINNER');
  const [chatLang, setChatLang] = useState<SupportedLang>(language);
  const [messages, setMessages] = useState<any[]>([]);
  const [input, setInput] = useState('');
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const endRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    setChatLang(language);
  }, [language]);

  const loadHistory = async () => {
    try {
      const res = await educationApi.getAssistantHistory();
      setMessages(res.data || []);
    } catch {}
  };

  useEffect(() => {
    loadHistory();
  }, []);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages]);

  const sendMessage = async (textToSend?: string) => {
    const prompt = (textToSend ?? input).trim();
    if (!prompt) return;
    setError(null);
    if (!textToSend) setInput('');

    const optimisticUser = {
      id: `u-${Date.now()}`,
      role: 'USER',
      content: prompt,
      difficultyLevel: difficulty,
      language: chatLang,
    };
    setMessages((prev) => [...prev, optimisticUser]);
    setSending(true);
    try {
      const res = await educationApi.askAssistant({
        message: prompt,
        difficultyLevel: difficulty,
        language: chatLang,
      });
      setMessages((prev) => [...prev, res.data]);
    } catch (err: any) {
      setError(err.response?.data?.message || 'Unable to reach AI Learning Assistant.');
    } finally {
      setSending(false);
    }
  };

  const handleClear = async () => {
    try {
      await educationApi.clearAssistantHistory();
      setMessages([]);
    } catch {}
  };

  const quickTopics = [
    'How do SIPs and rupee-cost averaging work with ₹2,000/month?',
    'Explain Index ETFs vs Equity Mutual Funds',
    'How do government & corporate bonds differ from stocks?',
    'Why is portfolio diversification important for managing risk?',
    'What are my investor rights on SEBI SCORES?',
  ];

  return (
    <div className="space-y-6 max-w-6xl mx-auto pb-10">
      <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm flex flex-col lg:flex-row lg:items-center justify-between gap-4">
        <div>
          <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
            Module B • Feature 5
          </span>
          <h1 className="text-2xl font-extrabold text-finova-text mt-2">AI Financial Learning Assistant</h1>
          <p className="text-xs text-finova-muted mt-1">
            Learn stock markets, mutual funds, SIPs, ETFs, bonds, risk, personal finance, and investor rights with example-driven lessons in English, Hindi, or Marathi.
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
            onClick={handleClear}
            className="p-2 rounded-xl border border-finova-border hover:bg-red-50 text-finova-danger"
            title="Clear Conversation History"
          >
            <Trash2 className="w-4 h-4" />
          </button>
        </div>
      </div>

      <div className="bg-white rounded-3xl border border-finova-border shadow-sm overflow-hidden flex flex-col h-[580px]">
        <div className="p-4 border-b border-finova-border bg-secondary-bg flex items-center gap-2 overflow-x-auto">
          <BookOpen className="w-4 h-4 text-primary flex-shrink-0" />
          {quickTopics.map((topic) => (
            <button
              key={topic}
              onClick={() => sendMessage(topic)}
              disabled={sending}
              className="flex-shrink-0 text-[11px] px-3 py-1.5 rounded-xl bg-white border border-finova-border hover:border-primary text-finova-text font-medium"
            >
              {topic}
            </button>
          ))}
        </div>

        <div className="flex-1 p-6 overflow-y-auto space-y-4">
          {messages.length === 0 && (
            <div className="text-center py-14 space-y-2">
              <Sparkles className="w-8 h-8 text-primary mx-auto" />
              <h2 className="text-sm font-bold text-finova-text">Start Your Learning Conversation</h2>
              <p className="text-xs text-finova-muted max-w-md mx-auto">
                Choose Beginner, Intermediate, or Advanced mode and ask anything about stocks, SIPs, ETFs, bonds, diversification, or SEBI investor rights.
              </p>
            </div>
          )}

          {messages.map((m, idx) => (
            <div key={m.id || idx} className={`flex gap-3 ${m.role === 'USER' ? 'justify-end' : 'justify-start'}`}>
              {m.role !== 'USER' && (
                <div className="w-8 h-8 rounded-xl bg-lavender-100 text-primary flex items-center justify-center flex-shrink-0">
                  <Bot className="w-4 h-4" />
                </div>
              )}
              <div
                className={`max-w-2xl rounded-2xl p-4 text-xs leading-relaxed whitespace-pre-wrap ${
                  m.role === 'USER'
                    ? 'bg-primary text-white'
                    : 'bg-secondary-bg border border-finova-border text-finova-text'
                }`}
              >
                {m.content}
                {m.role !== 'USER' && m.followUpQuestions?.length > 0 && (
                  <div className="mt-3 pt-2.5 border-t border-finova-border flex flex-wrap gap-1.5">
                    {m.followUpQuestions.map((fq: string, i: number) => (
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
          <div ref={endRef} />
        </div>

        {error && <div className="px-6 py-2 bg-red-50 text-xs text-finova-danger">{error}</div>}

        <form
          onSubmit={(e) => {
            e.preventDefault();
            sendMessage();
          }}
          className="p-4 border-t border-finova-border bg-white flex items-center gap-3"
        >
          <input
            type="text"
            value={input}
            onChange={(e) => setInput(e.target.value)}
            placeholder={`Ask in ${chatLang.toUpperCase()} (${difficulty} mode)...`}
            className="flex-1 rounded-2xl border border-finova-border bg-secondary-bg px-4 py-3 text-xs focus:outline-none focus:ring-2 focus:ring-primary/30"
          />
          <button
            type="submit"
            disabled={sending || !input.trim()}
            className="px-5 py-3 rounded-2xl bg-primary hover:bg-primary-dark text-white text-xs font-bold flex items-center gap-1.5 disabled:opacity-60"
          >
            <Send className="w-3.5 h-3.5" />
            <span>{sending ? 'Thinking...' : 'Ask'}</span>
          </button>
        </form>
      </div>
    </div>
  );
};
