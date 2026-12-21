import React, { useEffect, useState } from 'react';
import { FileBarChart, Download, Sparkles } from 'lucide-react';
import { intelligenceApi, getApiErrorMessage } from '../services/api';
import { formatCurrency } from '../utils/formatters';

export const AiReportsPage: React.FC = () => {
  const [period, setPeriod] = useState<'MONTHLY' | 'YEARLY'>('MONTHLY');
  const [reports, setReports] = useState<any[]>([]);
  const [active, setActive] = useState<any | null>(null);
  const [generating, setGenerating] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadReports = async () => {
    setError(null);
    try {
      const res = await intelligenceApi.listReports();
      setReports(res.data || []);
      if (!active && res.data?.length > 0) setActive(res.data[0]);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Unable to load AI financial reports.'));
    }
  };

  useEffect(() => {
    loadReports();
  }, []);

  const handleGenerate = async () => {
    setGenerating(true);
    setError(null);
    try {
      const res = await intelligenceApi.generateReport(period);
      setActive(res.data);
      await loadReports();
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to generate AI financial report.'));
    } finally {
      setGenerating(false);
    }
  };

  const handleDownloadPdf = async (reportId: number) => {
    setError(null);
    try {
      const res = await intelligenceApi.downloadReportPdf(reportId);
      const url = URL.createObjectURL(res.data);
      const a = document.createElement('a');
      a.href = url;
      a.download = `finova_ai_report_${reportId}.pdf`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to download PDF report.'));
    }
  };

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
            Module C • Feature 12
          </span>
          <h1 className="text-2xl font-extrabold text-finova-text mt-2">AI Financial Report Generator</h1>
          <p className="text-xs text-finova-muted mt-1">
            Generate comprehensive monthly or yearly statements with income, expenses, budgets, goals, Financial Health Score, AI observations, and PDF export.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <select
            value={period}
            onChange={(e) => setPeriod(e.target.value as 'MONTHLY' | 'YEARLY')}
            className="rounded-2xl border border-finova-border bg-secondary-bg px-3.5 py-2.5 text-xs font-semibold"
          >
            <option value="MONTHLY">Monthly Report</option>
            <option value="YEARLY">Yearly Report</option>
          </select>
          <button
            onClick={handleGenerate}
            disabled={generating}
            className="px-5 py-2.5 rounded-2xl bg-primary hover:bg-primary-dark text-white text-xs font-bold inline-flex items-center gap-1.5 shadow-sm"
          >
            <Sparkles className="w-4 h-4" />
            <span>{generating ? 'Generating...' : 'Generate AI Report'}</span>
          </button>
        </div>
      </div>

      {error && (
        <div className="p-3.5 rounded-2xl bg-red-50 border border-red-200 text-xs text-finova-danger font-medium">
          {error}
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-4 bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-3">
          <h2 className="text-sm font-bold text-finova-text flex items-center gap-2">
            <FileBarChart className="w-4 h-4 text-primary" /> Saved Reports ({reports.length})
          </h2>
          <div className="space-y-2 max-h-96 overflow-y-auto">
            {reports.map((r) => (
              <button
                key={r.id}
                onClick={() => setActive(r)}
                className={`w-full text-left p-3.5 rounded-2xl border ${
                  active?.id === r.id ? 'bg-lavender-50 border-primary' : 'border-finova-border hover:bg-secondary-bg'
                }`}
              >
                <div className="flex items-center justify-between text-xs font-bold text-finova-text">
                  <span>{r.reportType}</span>
                  <span className="text-primary">Health {r.healthScore}/100</span>
                </div>
                <p className="text-[11px] text-finova-muted mt-0.5">{r.periodLabel}</p>
              </button>
            ))}
            {reports.length === 0 && <p className="text-xs text-finova-muted">No generated AI reports yet.</p>}
          </div>
        </div>

        <div className="lg:col-span-8">
          {active ? (
            <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm space-y-5">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <span className="text-[11px] font-bold text-primary">{active.reportType} • {active.periodLabel}</span>
                  <h2 className="text-xl font-extrabold text-finova-text">Financial Statement Summary</h2>
                </div>
                <button
                  onClick={() => handleDownloadPdf(active.id)}
                  className="px-4 py-2.5 rounded-2xl bg-sage-600 hover:bg-sage-700 text-white text-xs font-bold inline-flex items-center gap-1.5"
                >
                  <Download className="w-4 h-4" />
                  <span>Download PDF</span>
                </button>
              </div>

              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                <div className="p-3.5 rounded-2xl bg-secondary-bg border border-finova-border">
                  <span className="text-[11px] text-finova-muted">Income</span>
                  <p className="text-sm font-extrabold text-finova-success mt-1">{formatCurrency(active.totalIncome)}</p>
                </div>
                <div className="p-3.5 rounded-2xl bg-secondary-bg border border-finova-border">
                  <span className="text-[11px] text-finova-muted">Expenses</span>
                  <p className="text-sm font-extrabold text-finova-danger mt-1">{formatCurrency(active.totalExpenses)}</p>
                </div>
                <div className="p-3.5 rounded-2xl bg-secondary-bg border border-finova-border">
                  <span className="text-[11px] text-finova-muted">Net Savings</span>
                  <p className="text-sm font-extrabold text-finova-text mt-1">{formatCurrency(active.netSavings)} ({active.savingsRate}%)</p>
                </div>
                <div className="p-3.5 rounded-2xl bg-secondary-bg border border-finova-border">
                  <span className="text-[11px] text-finova-muted">Health Score</span>
                  <p className="text-sm font-extrabold text-primary mt-1">{active.healthScore} / 100</p>
                </div>
              </div>

              <div className="p-4 rounded-2xl bg-lavender-50 border border-lavender-200 space-y-1.5">
                <p className="text-xs font-bold text-primary">AI Observations ({active.analysisMode})</p>
                <p className="text-xs text-finova-text leading-relaxed whitespace-pre-line">{active.aiObservations}</p>
              </div>

              {active.categoryBreakdown?.length > 0 && (
                <div>
                  <h3 className="text-xs font-bold text-finova-text mb-2">Spending Categories</h3>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                    {active.categoryBreakdown.map((c: any, idx: number) => (
                      <div key={idx} className="p-3 rounded-xl bg-secondary-bg border border-finova-border flex justify-between text-xs">
                        <span className="font-semibold text-finova-text">{c.category}</span>
                        <span className="font-bold text-finova-text">{formatCurrency(c.amount)}</span>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
          ) : (
            <div className="bg-white rounded-3xl p-10 border border-finova-border text-center text-xs text-finova-muted">
              Click &ldquo;Generate AI Report&rdquo; to compile your latest financial summary and PDF export.
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
