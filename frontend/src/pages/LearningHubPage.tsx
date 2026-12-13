import React, { useEffect, useState } from 'react';
import {
  BookOpen,
  ExternalLink,
  Award,
  CheckCircle2,
  PlayCircle,
  Download,
  HelpCircle,
} from 'lucide-react';
import { educationApi } from '../services/api';
import { useLanguage } from '../contexts/LanguageContext';

export const LearningHubPage: React.FC = () => {
  const { language } = useLanguage();
  const [modules, setModules] = useState<any[]>([]);
  const [selectedCategory, setSelectedCategory] = useState('ALL');
  const [activeModule, setActiveModule] = useState<any | null>(null);
  const [quizzes, setQuizzes] = useState<any[]>([]);
  const [activeQuiz, setActiveQuiz] = useState<any | null>(null);
  const [answers, setAnswers] = useState<Record<string, number>>({});
  const [quizResult, setQuizResult] = useState<any | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadHub = async () => {
    try {
      const [mRes, qRes] = await Promise.all([
        educationApi.getModules(),
        educationApi.getQuizzes(false),
      ]);
      setModules(mRes.data || []);
      setQuizzes(qRes.data || []);
      if (!activeModule && mRes.data?.length > 0) setActiveModule(mRes.data[0]);
    } catch {}
  };

  useEffect(() => {
    loadHub();
  }, []);

  const filtered = modules.filter(
    (m) => selectedCategory === 'ALL' || m.category === selectedCategory
  );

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

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
            Module B • Feature 6
          </span>
          <h1 className="text-2xl font-extrabold text-finova-text mt-2">Interactive Learning Hub</h1>
          <p className="text-xs text-finova-muted mt-1">
            Structured SEBI, NISM, AMFI & RBI-referenced modules with multilingual reading material, quizzes, progress tracking, and PDF certificates.
          </p>
        </div>
        <div className="bg-sage-50 border border-sage-200 rounded-2xl px-4 py-3 text-center">
          <p className="text-[11px] font-semibold text-sage-700">Modules Completed</p>
          <p className="text-lg font-extrabold text-sage-700">{completedCount} / {modules.length}</p>
        </div>
      </div>

      {error && <div className="p-3 rounded-2xl bg-red-50 border border-red-200 text-xs text-finova-danger">{error}</div>}

      <div className="flex flex-wrap gap-2">
        {['ALL', 'STOCK_BASICS', 'MUTUAL_FUNDS', 'PERSONAL_FINANCE', 'RISK_MANAGEMENT', 'FRAUD_PREVENTION', 'INVESTOR_PROTECTION'].map((c) => (
          <button
            key={c}
            onClick={() => setSelectedCategory(c)}
            className={`px-3.5 py-1.5 rounded-xl text-xs font-semibold border transition-colors ${
              selectedCategory === c
                ? 'bg-primary text-white border-primary'
                : 'bg-white text-finova-muted border-finova-border hover:text-finova-text'
            }`}
          >
            {c.replace(/_/g, ' ')}
          </button>
        ))}
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-5 space-y-3">
          {filtered.map((m) => (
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
                      <PlayCircle className="w-4 h-4 text-primary" /> Official Learning Resource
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
                    <span>Mark Lesson Complete & Issue Certificate</span>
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
