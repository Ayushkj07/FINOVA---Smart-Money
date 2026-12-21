import React, { useEffect, useState } from 'react';
import { HeartPulse, RefreshCw, Info, CheckCircle2 } from 'lucide-react';
import {
  ResponsiveContainer,
  BarChart,
  Bar,
  LineChart,
  Line,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
} from 'recharts';
import { intelligenceApi, getApiErrorMessage } from '../services/api';

export const SmartHealthScorePage: React.FC = () => {
  const [data, setData] = useState<any | null>(null);
  const [loading, setLoading] = useState(true);
  const [recalculating, setRecalculating] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadScore = async (force = false) => {
    setError(null);
    try {
      const res = force
        ? await intelligenceApi.recalculateHealthScore()
        : await intelligenceApi.getHealthScore(false);
      setData(res.data);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Unable to load financial health score.'));
    } finally {
      setLoading(false);
      setRecalculating(false);
    }
  };

  useEffect(() => {
    loadScore(false);
  }, []);

  const handleRecalc = () => {
    setRecalculating(true);
    loadScore(true);
  };

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
            Module C • Feature 9
          </span>
          <h1 className="text-2xl font-extrabold text-finova-text mt-2">Personalised Financial Health Score</h1>
          <p className="text-xs text-finova-muted mt-1">
            Transparent 100-point scoring across savings behaviour, expense management, budget discipline, goal funding, and emergency reserves.
          </p>
        </div>
        <button
          onClick={handleRecalc}
          disabled={recalculating || loading}
          className="inline-flex items-center gap-2 px-5 py-2.5 rounded-2xl bg-primary hover:bg-primary-dark text-white text-xs font-bold shadow-sm"
        >
          <RefreshCw className={`w-4 h-4 ${recalculating ? 'animate-spin' : ''}`} />
          <span>{recalculating ? 'Recalculating...' : 'Recalculate Score'}</span>
        </button>
      </div>

      {error && (
        <div className="p-3.5 rounded-2xl bg-red-50 border border-red-200 text-xs text-finova-danger font-medium">
          {error}
        </div>
      )}

      {data && (
        <>
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
            <div className="lg:col-span-4 bg-white rounded-3xl p-6 border border-finova-border shadow-sm flex flex-col justify-between space-y-4">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold text-finova-muted">Overall Score</span>
                <HeartPulse className="w-5 h-5 text-primary" />
              </div>
              <div className="text-center py-4">
                <p className="text-5xl font-extrabold text-primary">{data.overallScore}</p>
                <p className="text-xs font-bold text-finova-muted mt-1">out of 100 • Grade: {data.grade}</p>
              </div>
              <div className="p-3.5 rounded-2xl bg-secondary-bg border border-finova-border text-[11px] text-finova-muted leading-relaxed">
                <strong className="text-finova-text">Scoring Methodology:</strong> {data.methodology}
              </div>
            </div>

            <div className="lg:col-span-8 bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-4">
              <h2 className="text-sm font-bold text-finova-text">Category Score Breakdown (Max 20 pts each)</h2>
              <div className="h-60 w-full">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={data.categories || []}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#EEEEF2" />
                    <XAxis dataKey="category" tick={{ fontSize: 11, fill: '#858392' }} />
                    <YAxis domain={[0, 20]} tick={{ fontSize: 11, fill: '#858392' }} />
                    <Tooltip />
                    <Bar dataKey="score" name="Score (/20)" fill="#9B87F5" radius={[8, 8, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-5 gap-4">
            {(data.categories || []).map((c: any) => (
              <div key={c.category} className="bg-white rounded-3xl p-4 border border-finova-border shadow-sm space-y-2">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-bold text-finova-text">{c.category}</span>
                  <span className="text-xs font-extrabold text-primary">{c.score}/{c.maxScore}</span>
                </div>
                <p className="text-[11px] text-finova-muted">{c.explanation}</p>
              </div>
            ))}
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-3">
              <h3 className="text-sm font-bold text-finova-text">Improvement Recommendations</h3>
              {(data.recommendations || []).map((rec: string, i: number) => (
                <div key={i} className="p-3 rounded-2xl bg-sage-50 border border-sage-200 text-xs text-sage-800 flex items-start gap-2">
                  <CheckCircle2 className="w-4 h-4 flex-shrink-0 mt-0.5" />
                  <span>{rec}</span>
                </div>
              ))}
              <p className="text-[11px] text-finova-muted flex items-start gap-1.5 pt-2">
                <Info className="w-3.5 h-3.5 flex-shrink-0 mt-0.5 text-primary" />
                <span>{data.disclaimer}</span>
              </p>
            </div>

            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-3">
              <h3 className="text-sm font-bold text-finova-text">Health Score History</h3>
              <div className="h-48 w-full">
                <ResponsiveContainer width="100%" height="100%">
                  <LineChart data={[...(data.history || [])].reverse()}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#EEEEF2" />
                    <XAxis dataKey="grade" tick={{ fontSize: 10, fill: '#858392' }} />
                    <YAxis domain={[0, 100]} tick={{ fontSize: 10, fill: '#858392' }} />
                    <Tooltip />
                    <Line type="monotone" dataKey="overallScore" stroke="#65A982" strokeWidth={2.5} />
                  </LineChart>
                </ResponsiveContainer>
              </div>
            </div>
          </div>
        </>
      )}
    </div>
  );
};
