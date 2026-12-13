import React, { useEffect, useState } from 'react';
import {
  SearchCheck,
  ExternalLink,
  Flag,
  AlertCircle,
  CheckCircle2,
  HelpCircle,
  Sparkles,
} from 'lucide-react';
import { protectionApi } from '../services/api';

const VERDICT_BADGE: Record<string, string> = {
  VERIFIED: 'bg-sage-100 text-sage-700 border-sage-200',
  MISLEADING: 'bg-amber-50 text-amber-700 border-amber-200',
  FALSE: 'bg-red-50 text-finova-danger border-red-200',
  UNVERIFIED: 'bg-slate-100 text-finova-muted border-finova-border',
};

export const MisinformationCheckerPage: React.FC = () => {
  const [text, setText] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<any | null>(null);
  const [history, setHistory] = useState<any[]>([]);
  const [flagNote, setFlagNote] = useState('');
  const [flagSuccess, setFlagSuccess] = useState<string | null>(null);

  const loadHistory = async () => {
    try {
      const res = await protectionApi.getMisinformationHistory();
      setHistory(res.data || []);
      if (!result && res.data?.length > 0) setResult(res.data[0]);
    } catch {}
  };

  useEffect(() => {
    loadHistory();
  }, []);

  const handleCheck = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setFlagSuccess(null);
    if (!text.trim()) {
      setError('Paste a financial claim or news statement to check.');
      return;
    }
    setLoading(true);
    try {
      const res = await protectionApi.checkMisinformation(text.trim());
      setResult(res.data);
      await loadHistory();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Fact-check request failed.');
    } finally {
      setLoading(false);
    }
  };

  const handleFlagIncorrect = async () => {
    if (!result) return;
    try {
      const res = await protectionApi.flagMisinformation(
        result.id,
        flagNote.trim() || 'User believes this verdict requires review.'
      );
      setResult(res.data);
      setFlagNote('');
      setFlagSuccess('Feedback logged and queued for Admin review.');
      await loadHistory();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not report assessment.');
    }
  };

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm">
        <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
          Module A • Feature 2
        </span>
        <h1 className="text-2xl font-extrabold text-finova-text mt-2">Financial Misinformation Detector</h1>
        <p className="text-xs text-finova-muted mt-1 max-w-3xl">
          Extract individual financial claims and compare them against verified SEBI, RBI, NSE, and BSE guidelines. Unconfirmed claims are marked Unverified rather than guessed.
        </p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <form onSubmit={handleCheck} className="lg:col-span-5 bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-4">
          <div className="flex items-center gap-2">
            <SearchCheck className="w-5 h-5 text-primary" />
            <h2 className="text-sm font-bold text-finova-text">Verify Financial News or Claim</h2>
          </div>

          {error && <div className="p-3 rounded-2xl bg-red-50 border border-red-200 text-xs text-finova-danger">{error}</div>}
          {flagSuccess && <div className="p-3 rounded-2xl bg-sage-50 border border-sage-200 text-xs text-sage-700">{flagSuccess}</div>}

          <textarea
            rows={6}
            value={text}
            onChange={(e) => setText(e.target.value)}
            placeholder="Paste a claim, e.g. 'SEBI officially approves Telegram channels offering guaranteed 25% weekly stock profits.'"
            className="w-full rounded-2xl border border-finova-border bg-secondary-bg p-4 text-xs text-finova-text focus:outline-none focus:ring-2 focus:ring-primary/30"
          />

          <div className="flex flex-wrap gap-2">
            {[
              'SEBI guarantees 20% equity mutual fund returns',
              'Under DICGC rules, bank deposits are insured up to 5 lakh',
              'RBI asks citizens for OTP to unlock frozen KYC accounts',
            ].map((sample) => (
              <button
                key={sample}
                type="button"
                onClick={() => setText(sample)}
                className="text-[11px] px-3 py-1.5 rounded-xl bg-lavender-50 hover:bg-lavender-100 text-primary font-medium text-left"
              >
                {sample}
              </button>
            ))}
          </div>

          <button
            type="submit"
            disabled={loading}
            className="w-full py-3 rounded-2xl bg-primary hover:bg-primary-dark text-white text-xs font-bold shadow-sm flex items-center justify-center gap-2 disabled:opacity-60"
          >
            <Sparkles className="w-4 h-4" />
            <span>{loading ? 'Checking Regulatory Rules...' : 'Verify Claim'}</span>
          </button>
        </form>

        <div className="lg:col-span-7 space-y-6">
          {result ? (
            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-5">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="flex items-center gap-2">
                  {result.verdict === 'VERIFIED' ? (
                    <CheckCircle2 className="w-6 h-6 text-finova-success" />
                  ) : result.verdict === 'UNVERIFIED' ? (
                    <HelpCircle className="w-6 h-6 text-finova-muted" />
                  ) : (
                    <AlertCircle className="w-6 h-6 text-finova-danger" />
                  )}
                  <span className={`px-3 py-1 rounded-full text-xs font-bold border ${VERDICT_BADGE[result.verdict] || VERDICT_BADGE.UNVERIFIED}`}>
                    {result.verdict}
                  </span>
                </div>
                <span className="text-xs font-semibold px-3 py-1 rounded-full bg-lavender-50 text-primary border border-lavender-200">
                  Confidence: {result.confidenceScore}% • {result.analysisMode}
                </span>
              </div>

              <div className="p-4 rounded-2xl bg-secondary-bg border border-finova-border space-y-2">
                <h3 className="text-xs font-bold text-finova-text">Explanation</h3>
                <p className="text-xs text-finova-text leading-relaxed">{result.explanation}</p>
              </div>

              <div>
                <h3 className="text-xs font-bold text-finova-text mb-2">Extracted Claims ({result.extractedClaims?.length || 0})</h3>
                <ul className="space-y-1.5">
                  {(result.extractedClaims || []).map((c: string, i: number) => (
                    <li key={i} className="text-xs text-finova-muted bg-secondary-bg px-3 py-2 rounded-xl border border-finova-border">
                      {i + 1}. {c}
                    </li>
                  ))}
                </ul>
              </div>

              <div>
                <h3 className="text-xs font-bold text-finova-text mb-2">Official Regulatory References</h3>
                <div className="space-y-2">
                  {(result.sourceCitations || []).map((src: any, i: number) => (
                    <a
                      key={i}
                      href={src.url}
                      target="_blank"
                      rel="noreferrer"
                      className="block p-3 rounded-2xl border border-finova-border hover:border-primary bg-white transition-colors"
                    >
                      <div className="flex items-center justify-between">
                        <span className="text-xs font-bold text-primary">{src.authority} — {src.title}</span>
                        <ExternalLink className="w-3.5 h-3.5 text-primary" />
                      </div>
                      <p className="text-[11px] text-finova-muted mt-1">{src.relevanceNote}</p>
                    </a>
                  ))}
                </div>
              </div>

              <div className="pt-4 border-t border-finova-border space-y-2">
                <p className="text-[11px] font-semibold text-finova-text">Disagree with this assessment?</p>
                <div className="flex flex-col sm:flex-row gap-2">
                  <input
                    type="text"
                    value={flagNote}
                    onChange={(e) => setFlagNote(e.target.value)}
                    placeholder="Optional note or official reference..."
                    className="flex-1 rounded-xl border border-finova-border bg-secondary-bg px-3 py-2 text-xs"
                  />
                  <button
                    type="button"
                    onClick={handleFlagIncorrect}
                    disabled={result.userFlaggedIncorrect}
                    className="inline-flex items-center justify-center gap-1.5 px-4 py-2 rounded-xl border border-red-200 bg-red-50 hover:bg-red-100 text-finova-danger text-xs font-semibold disabled:opacity-50"
                  >
                    <Flag className="w-3.5 h-3.5" />
                    <span>{result.userFlaggedIncorrect ? 'Reported for Review' : 'Report Incorrect Assessment'}</span>
                  </button>
                </div>
              </div>
            </div>
          ) : (
            <div className="bg-white rounded-3xl p-10 border border-finova-border text-center text-xs text-finova-muted">
              Enter a financial claim on the left to inspect verified regulatory references.
            </div>
          )}

          {history.length > 0 && (
            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-2">
              <h3 className="text-sm font-bold text-finova-text">Recent Fact-Checks</h3>
              {history.slice(0, 6).map((item) => (
                <button
                  key={item.id}
                  onClick={() => setResult(item)}
                  className="w-full text-left p-3 rounded-2xl border border-finova-border hover:bg-lavender-50/40 flex items-center justify-between gap-3"
                >
                  <span className="text-xs font-medium text-finova-text truncate">{item.inputText}</span>
                  <span className={`px-2.5 py-0.5 rounded-full text-[10px] font-bold border ${VERDICT_BADGE[item.verdict] || VERDICT_BADGE.UNVERIFIED}`}>
                    {item.verdict}
                  </span>
                </button>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
