import React, { useEffect, useState } from 'react';
import {
  Activity,
  Search,
  Info,
  TrendingUp,
  AlertTriangle,
} from 'lucide-react';
import {
  ResponsiveContainer,
  AreaChart,
  Area,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
} from 'recharts';
import { protectionApi } from '../services/api';

const RISK_COLOR: Record<string, string> = {
  LOW: 'bg-sage-100 text-sage-700 border-sage-200',
  MODERATE: 'bg-lavender-100 text-primary border-lavender-200',
  HIGH: 'bg-amber-50 text-amber-700 border-amber-200',
  VERY_HIGH: 'bg-red-50 text-finova-danger border-red-200',
};

export const InvestmentRiskAnalyzerPage: React.FC = () => {
  const [query, setQuery] = useState('');
  const [assetType, setAssetType] = useState('ALL');
  const [instruments, setInstruments] = useState<any[]>([]);
  const [selectedSymbol, setSelectedSymbol] = useState('NIFTYBEES');
  const [report, setReport] = useState<any | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const search = async (q = query, type = assetType) => {
    try {
      const res = await protectionApi.searchRiskInstruments(q, type);
      setInstruments(res.data || []);
    } catch {}
  };

  useEffect(() => {
    search('', 'ALL');
    handleAnalyze('NIFTYBEES');
  }, []);

  const handleAnalyze = async (symbolToRun: string) => {
    setError(null);
    setSelectedSymbol(symbolToRun);
    setLoading(true);
    try {
      const res = await protectionApi.analyzeRisk(symbolToRun);
      setReport(res.data);
    } catch (err: any) {
      setError(err.response?.data?.message || 'Unable to analyze security.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm">
        <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
          Module A • Feature 4
        </span>
        <h1 className="text-2xl font-extrabold text-finova-text mt-2">Explainable Investment Risk Analyzer</h1>
        <p className="text-xs text-finova-muted mt-1 max-w-3xl">
          Inspect historical volatility, maximum drawdown, and concentration risk across equities, index ETFs, and mutual funds with transparent scoring methodology.
        </p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-4 bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-4">
          <div className="flex items-center gap-2">
            <Search className="w-4 h-4 text-primary" />
            <h2 className="text-sm font-bold text-finova-text">Select Security (Stocks, ETFs, MFs)</h2>
          </div>

          <input
            type="text"
            value={query}
            onChange={(e) => {
              setQuery(e.target.value);
              search(e.target.value, assetType);
            }}
            placeholder="Search RELIANCE, NIFTYBEES, PARAG..."
            className="w-full rounded-2xl border border-finova-border bg-secondary-bg px-3.5 py-2.5 text-xs"
          />

          <div className="flex flex-wrap gap-1.5">
            {['ALL', 'STOCK', 'ETF', 'MUTUAL_FUND'].map((t) => (
              <button
                key={t}
                type="button"
                onClick={() => {
                  setAssetType(t);
                  search(query, t);
                }}
                className={`px-3 py-1 rounded-xl text-[11px] font-semibold border transition-colors ${
                  assetType === t
                    ? 'bg-primary text-white border-primary'
                    : 'bg-secondary-bg text-finova-muted border-finova-border hover:text-finova-text'
                }`}
              >
                {t.replace('_', ' ')}
              </button>
            ))}
          </div>

          <div className="space-y-2 max-h-96 overflow-y-auto pr-1">
            {instruments.map((inst) => (
              <button
                key={inst.symbol}
                onClick={() => handleAnalyze(inst.symbol)}
                className={`w-full text-left p-3 rounded-2xl border transition-all ${
                  selectedSymbol === inst.symbol
                    ? 'bg-lavender-50 border-primary shadow-xs'
                    : 'bg-white border-finova-border hover:bg-secondary-bg'
                }`}
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="text-xs font-bold text-finova-text">{inst.symbol}</span>
                  <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-secondary-bg text-finova-muted">
                    {inst.assetType.replace('_', ' ')}
                  </span>
                </div>
                <p className="text-[11px] text-finova-muted truncate mt-0.5">{inst.name}</p>
                <div className="flex items-center justify-between text-[11px] mt-1.5">
                  <span className="font-semibold text-finova-text">₹{inst.currentPrice}</span>
                  <span className={inst.changePct >= 0 ? 'text-finova-success font-semibold' : 'text-finova-danger font-semibold'}>
                    {inst.changePct >= 0 ? '+' : ''}{inst.changePct}%
                  </span>
                </div>
              </button>
            ))}
          </div>
        </div>

        <div className="lg:col-span-8 space-y-6">
          {error && <div className="p-4 rounded-2xl bg-red-50 border border-red-200 text-xs text-finova-danger">{error}</div>}

          {report && (
            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-6">
              <div className="flex flex-wrap items-start justify-between gap-4">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="text-xs font-bold px-2.5 py-0.5 rounded-lg bg-lavender-100 text-primary">
                      {report.assetType.replace('_', ' ')}
                    </span>
                    <span className="text-[11px] text-finova-muted">
                      Source: {report.dataSource}
                    </span>
                  </div>
                  <h2 className="text-xl font-extrabold text-finova-text mt-2">
                    {report.assetName} ({report.symbol})
                  </h2>
                </div>
                <div className="text-right">
                  <span className={`inline-block px-3 py-1 rounded-full text-xs font-bold border ${RISK_COLOR[report.riskCategory] || RISK_COLOR.MODERATE}`}>
                    {report.riskCategory.replace('_', ' ')} • {report.riskScore}/100
                  </span>
                  <p className="text-[11px] text-finova-muted mt-1">Confidence: {report.confidenceScore}%</p>
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
                <div className="p-4 rounded-2xl bg-secondary-bg border border-finova-border">
                  <p className="text-[11px] text-finova-muted">Annualized Volatility</p>
                  <p className="text-lg font-extrabold text-finova-text mt-1">{report.volatilityPct}%</p>
                </div>
                <div className="p-4 rounded-2xl bg-secondary-bg border border-finova-border">
                  <p className="text-[11px] text-finova-muted">Max Historical Drawdown</p>
                  <p className="text-lg font-extrabold text-finova-danger mt-1">-{report.maxDrawdownPct}%</p>
                </div>
                <div className="p-4 rounded-2xl bg-secondary-bg border border-finova-border">
                  <p className="text-[11px] text-finova-muted">Data Classification</p>
                  <p className="text-xs font-bold text-primary mt-1.5">
                    {report.sampleData ? 'Sample Historical Series' : 'Live Quote + Baseline'}
                  </p>
                </div>
              </div>

              <div>
                <h3 className="text-xs font-bold text-finova-text mb-3 flex items-center gap-1.5">
                  <TrendingUp className="w-4 h-4 text-primary" />
                  <span>12-Period Historical Price Trajectory ({loading ? 'Refreshing...' : report.symbol})</span>
                </h3>
                <div className="h-64 w-full">
                  <ResponsiveContainer width="100%" height="100%">
                    <AreaChart data={report.historicalSeries || []}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#EEEEF2" />
                      <XAxis dataKey="period" tick={{ fontSize: 11, fill: '#858392' }} />
                      <YAxis tick={{ fontSize: 11, fill: '#858392' }} domain={['auto', 'auto']} />
                      <Tooltip />
                      <Area type="monotone" dataKey="price" stroke="#9B87F5" fill="#F1EDFF" strokeWidth={2.5} />
                    </AreaChart>
                  </ResponsiveContainer>
                </div>
              </div>

              <div className="p-4 rounded-2xl bg-secondary-bg border border-finova-border space-y-2">
                <h3 className="text-xs font-bold text-finova-text flex items-center gap-1.5">
                  <Activity className="w-4 h-4 text-primary" /> Explainable Assessment & Concentration
                </h3>
                <p className="text-xs text-finova-text leading-relaxed">{report.explanation}</p>
                <p className="text-[11px] text-finova-muted pt-1"><strong>Methodology:</strong> {report.methodology}</p>
              </div>

              <div>
                <h3 className="text-xs font-bold text-finova-text mb-2">Key Risk Factors</h3>
                <ul className="space-y-1.5">
                  {(report.riskFactors || []).map((f: string, idx: number) => (
                    <li key={idx} className="text-xs text-finova-muted flex items-start gap-2">
                      <AlertTriangle className="w-3.5 h-3.5 text-amber-500 flex-shrink-0 mt-0.5" />
                      <span>{f}</span>
                    </li>
                  ))}
                </ul>
              </div>

              <div className="p-3.5 rounded-2xl bg-lavender-50 border border-lavender-200 text-[11px] text-finova-text flex items-start gap-2">
                <Info className="w-4 h-4 text-primary flex-shrink-0 mt-0.5" />
                <span>{report.disclaimer}</span>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
