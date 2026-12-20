import React, { useEffect, useState } from 'react';
import {
  BookOpen,
  ExternalLink,
  Award,
  CheckCircle2,
  PlayCircle,
  Download,
  HelpCircle,
  AlertTriangle,
  Compass,
  Link2,
  ShieldCheck,
} from 'lucide-react';
import { educationApi } from '../services/api';
import { useLanguage } from '../contexts/LanguageContext';

const LEARNING_PATHS = [
  {
    key: 'ALL',
    label: 'All Paths',
    subtitle: 'Full 14-category curriculum & verified resources',
  },
  {
    key: 'BEGINNER',
    label: 'Beginner Path',
    subtitle: 'Market basics, demat/exchanges, mutual funds, budgeting & scam defense',
  },
  {
    key: 'INTERMEDIATE',
    label: 'Intermediate Path',
    subtitle: 'Candlesticks, technicals, fundamentals, crypto & portfolio risk control',
  },
  {
    key: 'ADVANCED',
    label: 'Advanced Path',
    subtitle: 'Options, futures, intraday discipline, forex, algo trading & Python quant',
  },
];

export const LearningHubPage: React.FC = () => {
  const { language } = useLanguage();
  const [modules, setModules] = useState<any[]>([]);
  const [resources, setResources] = useState<any[]>([]);
  const [categories, setCategories] = useState<any[]>([]);
  const [selectedCategory, setSelectedCategory] = useState('ALL');
  const [selectedPath, setSelectedPath] = useState('ALL');
  const [activeModule, setActiveModule] = useState<any | null>(null);
  const [quizzes, setQuizzes] = useState<any[]>([]);
  const [activeQuiz, setActiveQuiz] = useState<any | null>(null);
  const [answers, setAnswers] = useState<Record<string, number>>({});
  const [quizResult, setQuizResult] = useState<any | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadHub = async () => {
    try {
      const [mRes, qRes, cRes, rRes] = await Promise.all([
        educationApi.getModules(),
        educationApi.getQuizzes(false),
        educationApi.getLearningCategories(),
        educationApi.getLearningResources(),
      ]);
      setModules(mRes.data || []);
      setQuizzes(qRes.data || []);
      setCategories(cRes.data || []);
      setResources(rRes.data || []);
      if (!activeModule && mRes.data?.length > 0) setActiveModule(mRes.data[0]);
    } catch {
      setError('Unable to load learning hub curriculum.');
    }
  };

  useEffect(() => {
    loadHub();
  }, []);

  const filteredModules = modules.filter((m) => {
    const matchesCat =
      selectedCategory === 'ALL' ||
      m.category === selectedCategory ||
      (selectedCategory === 'FINANCIAL_LITERACY' && m.category === 'PERSONAL_FINANCE') ||
      (selectedCategory === 'FRAUD_AWARENESS' &&
        (m.category === 'FRAUD_PREVENTION' || m.category === 'INVESTOR_PROTECTION'));
    const matchesPath = selectedPath === 'ALL' || m.difficulty === selectedPath;
    return matchesCat && matchesPath;
  });

  const filteredResources = resources.filter((r) => {
    const matchesCat = selectedCategory === 'ALL' || r.category === selectedCategory;
    const matchesPath = selectedPath === 'ALL' || r.learningPath === selectedPath;
    return matchesCat && matchesPath;
  });

  const completedCount = modules.filter((m) => m.userStatus === 'COMPLETED').length;

  const getLocalizedTitle = (m: any) =>
    language === 'hi' && m.titleHi ? m.titleHi : language === 'mr' && m.titleMr ? m.titleMr : m.title;

  const getLocalizedContent = (m: any) =>
    language === 'hi' && m.contentHi ? m.contentHi : language === 'mr' && m.contentMr ? m.contentMr : m.contentEn;

  const handleMarkCompleted = async (moduleId: number) => {
    setError(null);
    try {
      const res = await educationApi.updateProgress(moduleId, 100, true);
      setActiveModule(res.data);
      await loadHub();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Unable to update progress.');
    }
  };

  const handleDownloadCertificate = async (moduleId: number) => {
    try {
      const res = await educationApi.downloadCertificate(moduleId);
      const url = URL.createObjectURL(res.data);
      const a = document.createElement('a');
      a.href = url;
      a.download = `finova_certificate_${moduleId}.pdf`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err: any) {
      setError(err.response?.data?.message || 'Complete the module first to download your certificate.');
    }
  };

  const openModuleQuiz = (quizId: number) => {
    const q = quizzes.find((item) => item.id === quizId);
    if (q) {
      setActiveQuiz(q);
      setAnswers({});
      setQuizResult(null);
    }
  };

  const submitModuleQuiz = async () => {
    if (!activeQuiz) return;
    try {
      const res = await educationApi.submitQuiz(activeQuiz.id, answers, false, 60);
      setQuizResult(res.data);
      await loadHub();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Quiz submission failed.');
    }
  };

  const statusBadge = (status: string) => {
    switch (status) {
      case 'WORKING':
        return <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-sage-100 text-sage-700 inline-flex items-center gap-1"><ShieldCheck className="w-3 h-3" /> Verified Working</span>;
      case 'REDIRECTED':
        return <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-lavender-100 text-primary">Redirect Verified</span>;
      case 'BROKEN':
      case 'UNAVAILABLE':
        return <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-red-100 text-finova-danger inline-flex items-center gap-1"><AlertTriangle className="w-3 h-3" /> Unavailable</span>;
      case 'RATE_LIMITED':
        return <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-amber-100 text-amber-800">Host Rate-Limited</span>;
      default:
        return <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-slate-100 text-finova-muted">Unverified</span>;
    }
  };

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      {/* Header */}
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
            Module B • Verified 14-Category Curriculum
          </span>
          <h1 className="text-2xl font-extrabold text-finova-text mt-2">Interactive Learning Hub</h1>
          <p className="text-xs text-finova-muted mt-1 max-w-2xl">
            Structured Beginner, Intermediate &amp; Advanced learning paths across 14 audited finance categories with verified SEBI, NISM, AMFI, Zerodha Varsity, RBI &amp; YouTube resources, quizzes, and PDF certificates.
          </p>
        </div>
        <div className="flex gap-3">
          <div className="bg-lavender-50 border border-lavender-200 rounded-2xl px-4 py-3 text-center">
            <p className="text-[11px] font-semibold text-primary">Audited Links</p>
            <p className="text-lg font-extrabold text-primary">{resources.filter((r) => r.verificationStatus === 'WORKING' || r.verificationStatus === 'REDIRECTED').length} / {resources.length}</p>
          </div>
          <div className="bg-sage-50 border border-sage-200 rounded-2xl px-4 py-3 text-center">
            <p className="text-[11px] font-semibold text-sage-700">Modules Done</p>
            <p className="text-lg font-extrabold text-sage-700">{completedCount} / {modules.length}</p>
          </div>
        </div>
      </div>

      {error && <div className="p-3 rounded-2xl bg-red-50 border border-red-200 text-xs text-finova-danger">{error}</div>}

      {/* 3 Structured Learning Paths */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
        {LEARNING_PATHS.map((p) => (
          <button
            key={p.key}
            onClick={() => setSelectedPath(p.key)}
            className={`text-left p-4 rounded-2xl border transition-all ${
              selectedPath === p.key
                ? 'bg-lavender-50 border-primary shadow-sm'
                : 'bg-white border-finova-border hover:bg-secondary-bg'
            }`}
          >
            <div className="flex items-center justify-between">
              <span className="text-xs font-extrabold text-finova-text flex items-center gap-1.5">
                <Compass className="w-3.5 h-3.5 text-primary" /> {p.label}
              </span>
              {selectedPath === p.key && <span className="w-2 h-2 rounded-full bg-primary" />}
            </div>
            <p className="text-[11px] text-finova-muted mt-1 leading-relaxed">{p.subtitle}</p>
          </button>
        ))}
      </div>

      {/* 14 Categories Filter Pills */}
      <div className="flex flex-wrap gap-2">
        <button
          onClick={() => setSelectedCategory('ALL')}
          className={`px-3.5 py-1.5 rounded-xl text-xs font-semibold border transition-colors ${
            selectedCategory === 'ALL'
              ? 'bg-primary text-white border-primary'
              : 'bg-white text-finova-muted border-finova-border hover:text-finova-text'
          }`}
        >
          All 14 Categories ({resources.length})
        </button>
        {categories.map((cat) => (
          <button
            key={cat.key}
            onClick={() => setSelectedCategory(cat.key)}
            className={`px-3.5 py-1.5 rounded-xl text-xs font-semibold border transition-colors ${
              selectedCategory === cat.key
                ? 'bg-primary text-white border-primary'
                : 'bg-white text-finova-muted border-finova-border hover:text-finova-text'
            }`}
          >
            {cat.label} ({cat.resourceCount})
          </button>
        ))}
      </div>

      {/* Audited Resource Catalog Grid */}
      <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="text-base font-extrabold text-finova-text flex items-center gap-2">
            <Link2 className="w-4 h-4 text-primary" /> Verified External Learning Resources ({filteredResources.length})
          </h2>
          <span className="text-[11px] text-finova-muted">
            Broken links detected by Link Health Monitor show an explicit unavailable warning instead of misleading users.
          </span>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {filteredResources.map((r) => {
            const isBroken = r.verificationStatus === 'BROKEN' || r.verificationStatus === 'UNAVAILABLE';
            return (
              <div
                key={r.id}
                className={`p-4 rounded-2xl border flex flex-col justify-between gap-3 ${
                  isBroken ? 'bg-red-50/40 border-red-200' : 'bg-secondary-bg/40 border-finova-border'
                }`}
              >
                <div className="space-y-2">
                  <div className="flex flex-wrap items-center justify-between gap-1.5">
                    <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-white border border-finova-border text-primary">
                      {r.learningPath} • {r.resourceType}
                    </span>
                    {statusBadge(r.verificationStatus)}
                  </div>
                  <p className="text-[10px] font-semibold text-finova-muted uppercase tracking-wide">{r.categoryLabel}</p>
                  <h3 className="text-sm font-bold text-finova-text">{r.title}</h3>
                  <p className="text-[11px] text-finova-muted leading-relaxed">{r.description}</p>
                  <p className="text-[10px] text-finova-muted">Source: <span className="font-semibold text-finova-text">{r.providerName}</span></p>
                </div>

                {isBroken ? (
                  <div className="p-2.5 rounded-xl bg-red-100/70 text-[11px] text-finova-danger font-semibold">
                    Resource marked unavailable ({r.statusNote || 'Verification failed'}). Admin replacement required.
                  </div>
                ) : (
                  <a
                    href={r.resolvedUrl || r.url}
                    target="_blank"
                    rel="noreferrer"
                    className="inline-flex items-center justify-between px-3.5 py-2 rounded-xl bg-white border border-finova-border hover:border-primary text-xs font-bold text-primary transition-colors"
                  >
                    <span className="inline-flex items-center gap-1.5">
                      {r.isYoutube ? <PlayCircle className="w-3.5 h-3.5" /> : <BookOpen className="w-3.5 h-3.5" />}
                      Open Verified {r.resourceType}
                    </span>
                    <ExternalLink className="w-3.5 h-3.5" />
                  </a>
                )}
              </div>
            );
          })}
        </div>
      </div>

      {/* Interactive Multilingual Modules & Quizzes */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-5 space-y-3">
          <h2 className="text-sm font-extrabold text-finova-text px-1">Interactive Lesson Modules ({filteredModules.length})</h2>
          {filteredModules.map((m) => (
            <button
              key={m.id}
              onClick={() => {
                setActiveModule(m);
                setActiveQuiz(null);
                setQuizResult(null);
              }}
              className={`w-full text-left p-4 rounded-3xl border transition-all ${
                activeModule?.id === m.id
                  ? 'bg-lavender-50 border-primary shadow-sm'
                  : 'bg-white border-finova-border hover:bg-secondary-bg'
              }`}
            >
              <div className="flex items-center justify-between gap-2">
                <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-white border border-finova-border text-primary">
                  {m.difficulty} • {m.durationMinutes} min
                </span>
                {m.userStatus === 'COMPLETED' ? (
                  <span className="inline-flex items-center gap-1 text-[10px] font-bold px-2 py-0.5 rounded bg-sage-100 text-sage-700">
                    <CheckCircle2 className="w-3 h-3" /> Completed
                  </span>
                ) : (
                  <span className="text-[10px] font-semibold text-finova-muted">{m.progressPct}%</span>
                )}
              </div>
              <h3 className="text-sm font-bold text-finova-text mt-2">{getLocalizedTitle(m)}</h3>
              <p className="text-[11px] text-finova-muted mt-1 line-clamp-2">{m.summary}</p>
            </button>
          ))}
        </div>

        <div className="lg:col-span-7 space-y-6">
          {activeModule && (
            <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm space-y-5">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary">
                  {activeModule.category.replace(/_/g, ' ')} • {activeModule.difficulty}
                </span>
                {activeModule.certificateCode && (
                  <span className="text-[11px] font-bold text-sage-700 bg-sage-50 px-3 py-1 rounded-xl border border-sage-200 inline-flex items-center gap-1.5">
                    <Award className="w-3.5 h-3.5" /> Cert: {activeModule.certificateCode}
                  </span>
                )}
              </div>

              <h2 className="text-xl font-extrabold text-finova-text">{getLocalizedTitle(activeModule)}</h2>
              <p className="text-xs text-finova-text leading-relaxed bg-secondary-bg p-5 rounded-2xl border border-finova-border whitespace-pre-line">
                {getLocalizedContent(activeModule)}
              </p>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                {activeModule.videoUrl && (
                  <a
                    href={activeModule.videoUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="flex items-center justify-between p-3.5 rounded-2xl border border-finova-border hover:border-primary bg-white text-xs font-semibold text-finova-text"
                  >
                    <span className="flex items-center gap-2">
                      <PlayCircle className="w-4 h-4 text-primary" /> Watch Video Course
                    </span>
                    <ExternalLink className="w-3.5 h-3.5 text-primary" />
                  </a>
                )}
                {activeModule.readingSourceUrl && (
                  <a
                    href={activeModule.readingSourceUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="flex items-center justify-between p-3.5 rounded-2xl border border-finova-border hover:border-primary bg-white text-xs font-semibold text-finova-text"
                  >
                    <span className="flex items-center gap-2 truncate">
                      <BookOpen className="w-4 h-4 text-finova-success" />
                      <span className="truncate">{activeModule.readingSourceName}</span>
                    </span>
                    <ExternalLink className="w-3.5 h-3.5 text-primary flex-shrink-0" />
                  </a>
                )}
              </div>

              <div className="pt-3 border-t border-finova-border flex flex-wrap items-center gap-3">
                {activeModule.userStatus !== 'COMPLETED' ? (
                  <button
                    onClick={() => handleMarkCompleted(activeModule.id)}
                    className="px-5 py-2.5 rounded-2xl bg-primary hover:bg-primary-dark text-white text-xs font-bold shadow-sm inline-flex items-center gap-1.5"
                  >
                    <CheckCircle2 className="w-4 h-4" />
                    <span>Mark Lesson Complete &amp; Issue Certificate</span>
                  </button>
                ) : (
                  <button
                    onClick={() => handleDownloadCertificate(activeModule.id)}
                    className="px-5 py-2.5 rounded-2xl bg-sage-600 hover:bg-sage-700 text-white text-xs font-bold shadow-sm inline-flex items-center gap-1.5"
                  >
                    <Download className="w-4 h-4" />
                    <span>Download Certificate PDF</span>
                  </button>
                )}

                {activeModule.quizId && (
                  <button
                    onClick={() => openModuleQuiz(activeModule.quizId)}
                    className="px-5 py-2.5 rounded-2xl border border-lavender-300 bg-lavender-50 hover:bg-lavender-100 text-primary text-xs font-bold inline-flex items-center gap-1.5"
                  >
                    <HelpCircle className="w-4 h-4" />
                    <span>Take Module Quiz</span>
                  </button>
                )}
              </div>

              {activeQuiz && (
                <div className="mt-4 pt-5 border-t border-finova-border space-y-4">
                  <h3 className="text-sm font-bold text-finova-text">{activeQuiz.title}</h3>
                  {activeQuiz.questions.map((q: any, i: number) => (
                    <div key={q.id} className="p-4 rounded-2xl bg-secondary-bg border border-finova-border space-y-2">
                      <p className="text-xs font-semibold text-finova-text">{i + 1}. {q.prompt}</p>
                      <div className="space-y-1.5">
                        {q.options.map((opt: string, optIdx: number) => (
                          <label key={optIdx} className="flex items-center gap-2 text-xs text-finova-text cursor-pointer">
                            <input
                              type="radio"
                              name={`quiz-${q.id}`}
                              checked={answers[q.id] === optIdx}
                              onChange={() => setAnswers((prev) => ({ ...prev, [q.id]: optIdx }))}
                            />
                            <span>{opt}</span>
                          </label>
                        ))}
                      </div>
                    </div>
                  ))}
                  <button
                    onClick={submitModuleQuiz}
                    className="px-5 py-2.5 rounded-2xl bg-primary text-white text-xs font-bold"
                  >
                    Submit Quiz Answers
                  </button>

                  {quizResult && (
                    <div className="p-4 rounded-2xl bg-sage-50 border border-sage-200 text-xs text-sage-800">
                      <p className="font-bold">Score: {quizResult.scorePct}% ({quizResult.correctCount}/{quizResult.totalQuestions} correct)</p>
                    </div>
                  )}
                </div>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
