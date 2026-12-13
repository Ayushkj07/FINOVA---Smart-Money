import React, { useEffect, useState } from 'react';
import { UserCheck, ExternalLink, AlertTriangle, CheckCircle2, Sparkles } from 'lucide-react';
import { protectionApi } from '../services/api';

const RATING_STYLE: Record<string, string> = {
  CREDIBLE: 'bg-sage-100 text-sage-700 border-sage-200',
  CAUTION: 'bg-amber-50 text-amber-700 border-amber-200',
  HIGH_RISK: 'bg-red-50 text-finova-danger border-red-200',
  INSUFFICIENT_INFO: 'bg-slate-100 text-finova-muted border-finova-border',
};

export const FinfluencerCheckerPage: React.FC = () => {
  const [sourceUrl, setSourceUrl] = useState('');
  const [handle, setHandle] = useState('');
  const [content, setContent] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<any | null>(null);
  const [history, setHistory] = useState<any[]>([]);

  const loadHistory = async () => {
    try {
      const res = await protectionApi.getFinfluencerHistory();
      setHistory(res.data || []);
      if (!result && res.data?.length > 0) setResult(res.data[0]);
    } catch {}
  };

  useEffect(() => {
    loadHistory();
  }, []);

  const handleAnalyze = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!content.trim()) {
      setError('Paste the financial recommendation or video/post transcript to evaluate.');
      return;
    }
    setLoading(true);
    try {
      const res = await protectionApi.analyzeFinfluencer({
        sourceUrl: sourceUrl.trim() || undefined,
        influencerHandle: handle.trim() || undefined,
        copiedContent: content.trim(),
      });
      setResult(res.data);
      await loadHistory();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Analysis failed.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm">
        <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
          Module A • Feature 3
        </span>
        <h1 className="text-2xl font-extrabold text-finova-text mt-2">Finfluencer Credibility Checker</h1>
        <p className="text-xs text-finova-muted mt-1 max-w-3xl">
          Inspect copied social media recommendations, reels transcripts, and Telegram/YouTube pitches for unrealistic guarantees and undisclosed promotional incentives.
        </p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <form onSubmit={handleAnalyze} className="lg:col-span-5 bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-4">
          <div className="flex items-center gap-2">
            <UserCheck className="w-5 h-5 text-primary" />
            <h2 className="text-sm font-bold text-finova-text">Finfluencer Content Details</h2>
          </div>

          {error && <div className="p-3 rounded-2xl bg-red-50 border border-red-200 text-xs text-finova-danger">{error}</div>}

          <div>
            <label className="block text-xs font-semibold text-finova-text mb-1">Post / Video URL (optional)</label>
            <input
              type="url"
              value={sourceUrl}
              onChange={(e) => setSourceUrl(e.target.value)}
              placeholder="https://youtube.com/... or https://instagram.com/..."
              className="w-full rounded-2xl border border-finova-border bg-secondary-bg px-3.5 py-2.5 text-xs"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-finova-text mb-1">Creator Handle / Channel Name (optional)</label>
            <input
              type="text"
              value={handle}
              onChange={(e) => setHandle(e.target.value)}
              placeholder="@channel_handle"
              className="w-full rounded-2xl border border-finova-border bg-secondary-bg px-3.5 py-2.5 text-xs"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-finova-text mb-1">Copied Recommendation / Caption / Transcript *</label>
            <textarea
              rows={5}
              value={content}
              onChange={(e) => setContent(e.target.value)}
              placeholder="Paste the exact investment recommendation, stock call, or promotional message..."
              className="w-full rounded-2xl border border-finova-border bg-secondary-bg p-3.5 text-xs"
            />
          </div>

          <button
            type="submit"
            disabled={loading}
            className="w-full py-3 rounded-2xl bg-primary hover:bg-primary-dark text-white text-xs font-bold flex items-center justify-center gap-2 disabled:opacity-60"
          >
            <Sparkles className="w-4 h-4" />
            <span>{loading ? 'Evaluating Credibility...' : 'Analyze Recommendation'}</span>
          </button>
        </form>

        <div className="lg:col-span-7 space-y-6">
          {result ? (
            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-5">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <span className={`px-3 py-1 rounded-full text-xs font-bold border ${RATING_STYLE[result.credibilityRating] || RATING_STYLE.CAUTION}`}>
                    {result.credibilityRating.replace(/_/g, ' ')}
                  </span>
                  <h2 className="text-lg font-extrabold text-finova-text mt-2">
                    Risk Score: {result.riskScore}/100
                  </h2>
                </div>
                <span className="px-3 py-1 rounded-full text-xs font-semibold bg-lavender-50 text-primary border border-lavender-200">
                  Confidence: {result.confidenceScore}%
                </span>
              </div>

              <p className="text-xs text-finova-text bg-secondary-bg p-4 rounded-2xl border border-finova-border leading-relaxed">
                {result.explanation}
              </p>

              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div className="p-4 rounded-2xl bg-red-50/50 border border-red-100 space-y-2">
                  <h3 className="text-xs font-bold text-finova-danger flex items-center gap-1.5">
                    <AlertTriangle className="w-4 h-4" /> Unrealistic Claims
                  </h3>
                  {(result.unrealisticClaims || []).length === 0 ? (
                    <p className="text-[11px] text-finova-muted">No explicit guaranteed-profit phrases detected.</p>
                  ) : (
                    result.unrealisticClaims.map((u: string, idx: number) => (
                      <p key={idx} className="text-[11px] text-finova-text">• {u}</p>
                    ))
                  )}
                </div>

                <div className="p-4 rounded-2xl bg-amber-50/50 border border-amber-100 space-y-2">
                  <h3 className="text-xs font-bold text-amber-700 flex items-center gap-1.5">
                    <CheckCircle2 className="w-4 h-4" /> Promotional Indicators
                  </h3>
                  {(result.promotionalIndicators || []).length === 0 ? (
                    <p className="text-[11px] text-finova-muted">No promotional/affiliate keywords found in text.</p>
                  ) : (
                    result.promotionalIndicators.map((p: string, idx: number) => (
                      <p key={idx} className="text-[11px] text-finova-text">• {p}</p>
                    ))
                  )}
                </div>
              </div>

              <div>
                <h3 className="text-xs font-bold text-finova-text mb-2">All Findings & Evidence</h3>
                <ul className="space-y-1.5">
                  {(result.findings || []).map((f: string, idx: number) => (
                    <li key={idx} className="text-xs text-finova-muted bg-secondary-bg px-3 py-2 rounded-xl border border-finova-border">
                      • {f}
                    </li>
                  ))}
                </ul>
              </div>

              <div className="p-4 rounded-2xl bg-lavender-50 border border-lavender-200 text-xs text-finova-text space-y-2">
                <p className="font-semibold text-primary">SEBI Registration Verification Notice</p>
                <p className="text-[11px] text-finova-muted">{result.registrationNote}</p>
                <a
                  href="https://www.sebi.gov.in/sebiweb/other/OtherAction.do?doRecognisedFpi=yes&intmId=14"
                  target="_blank"
                  rel="noreferrer"
                  className="inline-flex items-center gap-1 text-xs font-bold text-primary hover:underline"
                >
                  Open SEBI Registered Intermediaries Directory <ExternalLink className="w-3.5 h-3.5" />
                </a>
              </div>
            </div>
          ) : (
            <div className="bg-white rounded-3xl p-10 border border-finova-border text-center text-xs text-finova-muted">
              Submit copied finfluencer guidance on the left to evaluate credibility signals.
            </div>
          )}

          {history.length > 0 && (
            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-2">
              <h3 className="text-sm font-bold text-finova-text">Recent Checks</h3>
              {history.slice(0, 5).map((item) => (
                <button
                  key={item.id}
                  onClick={() => setResult(item)}
                  className="w-full text-left p-3 rounded-2xl border border-finova-border hover:bg-lavender-50/40 flex items-center justify-between gap-3"
                >
                  <span className="text-xs font-medium text-finova-text truncate">
                    {item.influencerHandle || item.sourceUrl || 'Submitted Post'} — {item.explanation}
                  </span>
                  <span className={`px-2.5 py-0.5 rounded-full text-[10px] font-bold border ${RATING_STYLE[item.credibilityRating] || RATING_STYLE.CAUTION}`}>
                    {item.credibilityRating}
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
