import React, { useEffect, useState } from 'react';
import { Award, Clock, CheckCircle2, XCircle, BookOpen, History } from 'lucide-react';
import { Link } from 'react-router-dom';
import { educationApi, getApiErrorMessage } from '../services/api';

export const KnowledgeAssessmentPage: React.FC = () => {
  const [assessments, setAssessments] = useState<any[]>([]);
  const [history, setHistory] = useState<any[]>([]);
  const [active, setActive] = useState<any | null>(null);
  const [timedMode, setTimedMode] = useState(true);
  const [secondsLeft, setSecondsLeft] = useState(0);
  const [selections, setSelections] = useState<Record<string, number>>({});
  const [result, setResult] = useState<any | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadData = async () => {
    setError(null);
    try {
      const [qRes, hRes] = await Promise.all([
        educationApi.getQuizzes(true),
        educationApi.getAttemptHistory(),
      ]);
      setAssessments(qRes.data || []);
      setHistory(hRes.data || []);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Unable to load assessments from backend.'));
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  useEffect(() => {
    if (!active || !timedMode || result || secondsLeft <= 0) return;
    const timer = window.setInterval(() => {
      setSecondsLeft((s) => {
        if (s <= 1) {
          window.clearInterval(timer);
          handleSubmit(true);
          return 0;
        }
        return s - 1;
      });
    }, 1000);
    return () => window.clearInterval(timer);
  }, [active, timedMode, result, secondsLeft]);

  const startAssessment = (quiz: any) => {
    setActive(quiz);
    setSelections({});
    setResult(null);
    setSecondsLeft(quiz.timeLimitSeconds || 420);
  };

  const handleSubmit = async (autoTimeout = false) => {
    if (!active || submitting) return;
    setSubmitting(true);
    const totalLimit = active.timeLimitSeconds || 420;
    const elapsed = timedMode ? (autoTimeout ? totalLimit : Math.max(1, totalLimit - secondsLeft)) : 0;
    setError(null);
    try {
      const res = await educationApi.submitQuiz(active.id, selections, timedMode, elapsed);
      setResult(res.data);
      await loadData();
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to submit assessment.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
            Module C • Feature 11
          </span>
          <h1 className="text-2xl font-extrabold text-finova-text mt-2">Investment Knowledge Assessment</h1>
          <p className="text-xs text-finova-muted mt-1">
            Evaluate your readiness across beginner and intermediate tracks with timed or untimed assessments, instant grading, weak-topic detection, and targeted lesson recommendations.
          </p>
        </div>

        <label className="inline-flex items-center gap-2 px-4 py-2.5 rounded-2xl bg-secondary-bg border border-finova-border text-xs font-semibold text-finova-text cursor-pointer">
          <input
            type="checkbox"
            checked={timedMode}
            onChange={(e) => setTimedMode(e.target.checked)}
            disabled={Boolean(active && !result)}
          />
          <Clock className="w-4 h-4 text-primary" />
          <span>Timed Mode</span>
        </label>
      </div>

      {error && (
        <div className="p-3.5 rounded-2xl bg-red-50 border border-red-200 text-xs text-finova-danger font-medium">
          {error}
        </div>
      )}

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {assessments.map((q) => (
          <div key={q.id} className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm flex items-center justify-between gap-4">
            <div>
              <span className="text-[10px] font-bold px-2.5 py-0.5 rounded bg-lavender-50 text-primary">{q.difficulty}</span>
              <h3 className="text-sm font-bold text-finova-text mt-2">{q.title}</h3>
              <p className="text-[11px] text-finova-muted mt-0.5">
                {q.questions.length} MCQs • {Math.round(q.timeLimitSeconds / 60)} min limit
              </p>
            </div>
            <button
              onClick={() => startAssessment(q)}
              className="px-4 py-2.5 rounded-2xl bg-primary hover:bg-primary-dark text-white text-xs font-bold"
            >
              Start Test
            </button>
          </div>
        ))}
      </div>

      {active && (
        <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <h2 className="text-lg font-extrabold text-finova-text">{active.title}</h2>
            {timedMode && !result && (
              <span className="px-3.5 py-1.5 rounded-xl bg-amber-50 border border-amber-200 text-amber-800 text-xs font-bold inline-flex items-center gap-1.5">
                <Clock className="w-4 h-4" />
                {Math.floor(secondsLeft / 60)}:{String(secondsLeft % 60).padStart(2, '0')} remaining
              </span>
            )}
          </div>

          {!result ? (
            <div className="space-y-4">
              {active.questions.map((q: any, idx: number) => (
                <div key={q.id} className="p-4 rounded-2xl bg-secondary-bg border border-finova-border space-y-2.5">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-bold text-finova-text">{idx + 1}. {q.prompt}</span>
                    <span className="text-[10px] font-semibold px-2 py-0.5 rounded bg-white text-finova-muted">{q.topic}</span>
                  </div>
                  <div className="space-y-1.5">
                    {q.options.map((opt: string, optIdx: number) => (
                      <label key={optIdx} className="flex items-center gap-2 text-xs text-finova-text cursor-pointer">
                        <input
                          type="radio"
                          name={`assess-${q.id}`}
                          checked={selections[q.id] === optIdx}
                          onChange={() => setSelections((prev) => ({ ...prev, [q.id]: optIdx }))}
                        />
                        <span>{opt}</span>
                      </label>
                    ))}
                  </div>
                </div>
              ))}
              <button
                onClick={() => handleSubmit(false)}
                disabled={submitting}
                className="px-6 py-3 rounded-2xl bg-primary hover:bg-primary-dark text-white text-xs font-bold shadow-sm"
              >
                {submitting ? 'Evaluating...' : 'Submit Assessment'}
              </button>
            </div>
          ) : (
            <div className="space-y-5">
              <div className="p-5 rounded-2xl bg-lavender-50 border border-lavender-200 flex flex-wrap items-center justify-between gap-4">
                <div>
                  <p className="text-xs font-semibold text-primary">Assessment Result</p>
                  <h3 className="text-2xl font-extrabold text-finova-text">
                    {result.scorePct}% ({result.correctCount} / {result.totalQuestions} Correct)
                  </h3>
                </div>
                <Award className="w-10 h-10 text-primary" />
              </div>

              {result.weakTopics?.length > 0 && (
                <div className="p-4 rounded-2xl bg-amber-50/70 border border-amber-200 space-y-2">
                  <p className="text-xs font-bold text-amber-800">Weak Topics Identified</p>
                  <div className="flex flex-wrap gap-2">
                    {result.weakTopics.map((wt: string) => (
                      <span key={wt} className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-white border border-amber-200 text-amber-800">
                        {wt.replace(/_/g, ' ')}
                      </span>
                    ))}
                  </div>
                  <div className="pt-2 space-y-1.5">
                    <p className="text-[11px] font-semibold text-finova-text">Recommended Learning Lessons:</p>
                    {result.recommendedModules?.map((rm: any) => (
                      <Link key={rm.id} to="/learning-hub" className="block text-xs text-primary font-semibold hover:underline">
                        <BookOpen className="w-3.5 h-3.5 inline mr-1" /> {rm.title}
                      </Link>
                    ))}
                  </div>
                </div>
              )}

              <div className="space-y-2">
                {result.feedback?.map((fb: any) => (
                  <div key={fb.questionId} className="p-3.5 rounded-2xl bg-secondary-bg border border-finova-border text-xs space-y-1">
                    <div className="flex items-center gap-2 font-bold">
                      {fb.correct ? <CheckCircle2 className="w-4 h-4 text-finova-success" /> : <XCircle className="w-4 h-4 text-finova-danger" />}
                      <span>{fb.topic} — {fb.correct ? 'Correct' : 'Needs Review'}</span>
                    </div>
                    <p className="text-[11px] text-finova-muted">{fb.explanation}</p>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      )}

      {history.length > 0 && (
        <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-3">
          <h3 className="text-sm font-bold text-finova-text flex items-center gap-2">
            <History className="w-4 h-4 text-primary" /> Assessment History
          </h3>
          <div className="overflow-x-auto">
            <table className="w-full text-xs text-left">
              <thead>
                <tr className="text-finova-muted border-b border-finova-border">
                  <th className="py-2 pr-4">Title</th>
                  <th className="py-2 pr-4">Score</th>
                  <th className="py-2 pr-4">Mode</th>
                  <th className="py-2">Date</th>
                </tr>
              </thead>
              <tbody>
                {history.map((h) => (
                  <tr key={h.id} className="border-b border-finova-border/50">
                    <td className="py-2.5 pr-4 font-semibold text-finova-text">{h.quizTitle}</td>
                    <td className="py-2.5 pr-4 font-bold text-primary">{h.scorePct}% ({h.correctCount}/{h.totalQuestions})</td>
                    <td className="py-2.5 pr-4 text-finova-muted">{h.timedMode ? `Timed (${h.durationSeconds}s)` : 'Untimed'}</td>
                    <td className="py-2.5 text-finova-muted">{new Date(h.createdAt).toLocaleString()}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
};
