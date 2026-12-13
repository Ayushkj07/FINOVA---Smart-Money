import React, { useEffect, useState } from 'react';
import {
  ShieldAlert,
  UploadCloud,
  FileText,
  AlertTriangle,
  CheckCircle2,
  Trash2,
  Download,
  History,
  Flag,
  Sparkles,
  Info,
} from 'lucide-react';
import { documentsApi, protectionApi, userReportsApi } from '../services/api';
import { useLanguage } from '../contexts/LanguageContext';

const RISK_STYLES: Record<string, string> = {
  LOW: 'bg-sage-100 text-sage-700 border-sage-200',
  MEDIUM: 'bg-amber-50 text-amber-700 border-amber-200',
  HIGH: 'bg-orange-50 text-orange-700 border-orange-200',
  CRITICAL: 'bg-red-50 text-finova-danger border-red-200',
};

export const ScamDetectorPage: React.FC = () => {
  const { t } = useLanguage();
  const [text, setText] = useState('');
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [analyzing, setAnalyzing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<any | null>(null);
  const [history, setHistory] = useState<any[]>([]);
  const [documents, setDocuments] = useState<any[]>([]);
  const [reportNotice, setReportNotice] = useState<string | null>(null);

  const loadData = async () => {
    try {
      const [hRes, dRes] = await Promise.all([
        protectionApi.getScamHistory(),
        documentsApi.list(),
      ]);
      setHistory(hRes.data || []);
      setDocuments(dRes.data || []);
      if (!result && hRes.data?.length > 0) {
        setResult(hRes.data[0]);
      }
    } catch {
      // Initial empty history allowed
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  const handleAnalyze = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setReportNotice(null);
    if (!text.trim() && !selectedFile) {
      setError('Paste suspicious message text or attach a JPG, PNG, PDF, or TXT file.');
      return;
    }
    setAnalyzing(true);
    try {
      const res = selectedFile
        ? await protectionApi.analyzeScamFile({ text: text.trim() || undefined, file: selectedFile })
        : await protectionApi.analyzeScamText(text.trim());
      setResult(res.data);
      setSelectedFile(null);
      await loadData();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Unable to complete scam analysis. Please retry.');
    } finally {
      setAnalyzing(false);
    }
  };

  const handleReportCurrent = async () => {
    if (!result) return;
    try {
      await userReportsApi.submit({
        reportCategory: 'SCAM_SCHEME',
        referenceType: 'SCAM_ANALYSIS',
        referenceId: result.id,
        documentId: result.documentId || undefined,
        title: `Reported ${result.riskCategory} Risk Investment Scheme (Score ${result.riskScore}/100)`,
        description: result.extractedText || result.summary,
      });
      setReportNotice('Scam incident submitted for admin review.');
    } catch (err: any) {
      setError(err.response?.data?.message || 'Failed to submit scam report.');
    }
  };

  const handleDownloadDoc = async (doc: any) => {
    try {
      const res = await documentsApi.download(doc.id);
      const url = URL.createObjectURL(res.data);
      const a = document.createElement('a');
      a.href = url;
      a.download = doc.originalFilename;
      a.click();
      URL.revokeObjectURL(url);
    } catch {
      setError('Failed to download document.');
    }
  };

  const handleDeleteDoc = async (id: number) => {
    try {
      await documentsApi.delete(id);
      setDocuments((prev) => prev.filter((d) => d.id !== id));
    } catch {
      setError('Failed to delete document securely.');
    }
  };

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
            Module A • Feature 1 & 16
          </span>
          <h1 className="text-2xl font-extrabold text-finova-text mt-2">AI Investment Scam Detector</h1>
          <p className="text-xs text-finova-muted mt-1 max-w-2xl">
            Screen suspicious messages, WhatsApp/Telegram pitches, screenshots (JPG/PNG), PDFs, or text files for guaranteed-return, impersonation, urgency, and advance-fee red flags.
          </p>
        </div>
        <div className="text-[11px] bg-secondary-bg border border-finova-border rounded-2xl px-4 py-3 text-finova-muted max-w-sm">
          <strong className="text-finova-text">Evidence-Based Note:</strong> {t('common.educationalOnly')}
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <form onSubmit={handleAnalyze} className="lg:col-span-5 bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-5">
          <div className="flex items-center gap-2">
            <ShieldAlert className="w-5 h-5 text-primary" />
            <h2 className="text-sm font-bold text-finova-text">Submit Message or Document</h2>
          </div>

          {error && (
            <div className="p-3 rounded-2xl bg-red-50 border border-red-200 text-xs text-finova-danger flex items-start gap-2">
              <AlertTriangle className="w-4 h-4 flex-shrink-0 mt-0.5" />
              <span>{error}</span>
            </div>
          )}

          {reportNotice && (
            <div className="p-3 rounded-2xl bg-sage-50 border border-sage-200 text-xs text-sage-700 flex items-center gap-2">
              <CheckCircle2 className="w-4 h-4 flex-shrink-0" />
              <span>{reportNotice}</span>
            </div>
          )}

          <div>
            <label className="block text-xs font-semibold text-finova-text mb-1.5">
              Suspicious Pitch / Message Text
            </label>
            <textarea
              rows={5}
              value={text}
              onChange={(e) => setText(e.target.value)}
              placeholder="Example: 'SEBI approved Telegram VIP group offering 100% guaranteed daily profit. Send ₹5,000 fee via UPI immediately...'"
              className="w-full rounded-2xl border border-finova-border bg-secondary-bg px-4 py-3 text-xs text-finova-text focus:outline-none focus:ring-2 focus:ring-primary/30"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-finova-text mb-1.5">
              Optional Screenshot / Document Upload (JPG, PNG, PDF, TXT • max 5 MB)
            </label>
            <label className="flex flex-col items-center justify-center border-2 border-dashed border-lavender-200 hover:border-primary rounded-2xl p-5 bg-lavender-50/40 cursor-pointer transition-colors">
              <UploadCloud className="w-6 h-6 text-primary mb-2" />
              <span className="text-xs font-semibold text-finova-text">
                {selectedFile ? selectedFile.name : 'Choose JPG, PNG, PDF, or TXT file'}
              </span>
              <span className="text-[11px] text-finova-muted mt-1">
                Private encrypted storage • Signature & script screened • OCR text extraction
              </span>
              <input
                type="file"
                accept=".jpg,.jpeg,.png,.pdf,.txt"
                className="hidden"
                onChange={(e) => setSelectedFile(e.target.files?.[0] || null)}
              />
            </label>
          </div>

          <button
            type="submit"
            disabled={analyzing}
            className="w-full py-3 rounded-2xl bg-primary hover:bg-primary-dark text-white text-xs font-bold shadow-sm transition-all disabled:opacity-60 flex items-center justify-center gap-2"
          >
            <Sparkles className="w-4 h-4" />
            <span>{analyzing ? 'Analyzing Evidence...' : 'Run Scam Risk Assessment'}</span>
          </button>

          <div className="pt-2 border-t border-finova-border">
            <h3 className="text-xs font-bold text-finova-text mb-2 flex items-center gap-1.5">
              <FileText className="w-3.5 h-3.5 text-primary" />
              <span>Your Securely Stored Documents ({documents.length})</span>
            </h3>
            <div className="space-y-2 max-h-48 overflow-y-auto">
              {documents.length === 0 ? (
                <p className="text-[11px] text-finova-muted">No uploaded documents stored.</p>
              ) : (
                documents.map((doc) => (
                  <div key={doc.id} className="flex items-center justify-between gap-2 p-2.5 rounded-xl bg-secondary-bg border border-finova-border text-[11px]">
                    <div className="min-w-0">
                      <p className="font-semibold text-finova-text truncate">{doc.originalFilename}</p>
                      <p className="text-finova-muted">{doc.ocrMethod} • {Math.max(1, Math.round(doc.fileSize / 1024))} KB</p>
                    </div>
                    <div className="flex items-center gap-1.5">
                      <button type="button" onClick={() => handleDownloadDoc(doc)} className="p-1.5 rounded-lg hover:bg-white text-primary" title="Download">
                        <Download className="w-3.5 h-3.5" />
                      </button>
                      <button type="button" onClick={() => handleDeleteDoc(doc.id)} className="p-1.5 rounded-lg hover:bg-white text-finova-danger" title="Secure Delete">
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </div>
                ))
              )}
            </div>
          </div>
        </form>

        <div className="lg:col-span-7 space-y-6">
          {result ? (
            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-5">
              <div className="flex flex-wrap items-center justify-between gap-4">
                <div>
                  <span className="text-[11px] font-semibold text-finova-muted">Assessment Mode: {result.analysisMode}</span>
                  <h2 className="text-lg font-extrabold text-finova-text">Risk Score: {result.riskScore} / 100</h2>
                </div>
                <div className="flex items-center gap-2">
                  <span className={`px-3 py-1 rounded-full text-xs font-bold border ${RISK_STYLES[result.riskCategory] || RISK_STYLES.LOW}`}>
                    {result.riskCategory} RISK
                  </span>
                  <span className="px-3 py-1 rounded-full text-xs font-semibold bg-lavender-50 text-primary border border-lavender-200">
                    Confidence: {result.confidenceScore}%
                  </span>
                </div>
              </div>

              <div className="w-full h-3 rounded-full bg-secondary-bg overflow-hidden border border-finova-border">
                <div
                  className={`h-full transition-all ${
                    result.riskScore >= 75 ? 'bg-finova-danger' : result.riskScore >= 50 ? 'bg-orange-400' : result.riskScore >= 25 ? 'bg-amber-400' : 'bg-finova-success'
                  }`}
                  style={{ width: `${Math.min(100, Math.max(4, result.riskScore))}%` }}
                />
              </div>

              {result.insufficientInformation && (
                <div className="p-3 rounded-2xl bg-amber-50 border border-amber-200 text-xs text-amber-800 flex items-start gap-2">
                  <Info className="w-4 h-4 flex-shrink-0 mt-0.5" />
                  <span>Insufficient readable text extracted to complete a high-confidence assessment.</span>
                </div>
              )}

              <p className="text-xs text-finova-text leading-relaxed bg-secondary-bg p-4 rounded-2xl border border-finova-border">
                {result.summary}
              </p>

              {result.extractedText && (
                <div>
                  <h3 className="text-xs font-bold text-finova-text mb-1.5">Evidence / Extracted Text</h3>
                  <pre className="text-[11px] text-finova-muted bg-secondary-bg p-3 rounded-2xl border border-finova-border whitespace-pre-wrap max-h-36 overflow-y-auto font-sans">
                    {result.extractedText}
                  </pre>
                </div>
              )}

              <div>
                <h3 className="text-xs font-bold text-finova-text mb-2">
                  Detected Warning Indicators ({result.evidenceItems?.length || 0})
                </h3>
                {result.evidenceItems?.length > 0 ? (
                  <div className="space-y-2.5">
                    {result.evidenceItems.map((ev: any, idx: number) => (
                      <div key={idx} className="p-3.5 rounded-2xl bg-white border border-finova-border shadow-xs space-y-1">
                        <div className="flex items-center justify-between gap-2">
                          <span className="text-[11px] font-bold text-finova-text">{ev.indicatorType.replace(/_/g, ' ')}</span>
                          <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-lavender-50 text-primary">
                            {ev.verifiedFact ? 'Observed Pattern Match' : 'AI Risk Signal'} • {ev.severity}
                          </span>
                        </div>
                        {ev.matchedExcerpt && (
                          <p className="text-[11px] text-finova-danger font-medium">Excerpt: &ldquo;{ev.matchedExcerpt}&rdquo;</p>
                        )}
                        <p className="text-[11px] text-finova-muted">{ev.explanation}</p>
                      </div>
                    ))}
                  </div>
                ) : (
                  <p className="text-xs text-finova-muted">No overt scam keywords matched. Continue verifying official registrations before transacting.</p>
                )}
              </div>

              <div>
                <h3 className="text-xs font-bold text-finova-text mb-2">Recommended Verification Steps</h3>
                <ul className="space-y-1.5">
                  {(result.recommendedActions || []).map((act: string, idx: number) => (
                    <li key={idx} className="flex items-start gap-2 text-xs text-finova-text">
                      <CheckCircle2 className="w-4 h-4 text-finova-success flex-shrink-0 mt-0.5" />
                      <span>{act}</span>
                    </li>
                  ))}
                </ul>
              </div>

              <div className="pt-3 border-t border-finova-border flex flex-wrap items-center justify-between gap-3">
                <p className="text-[11px] text-finova-muted max-w-md">{result.disclaimer}</p>
                <button
                  type="button"
                  onClick={handleReportCurrent}
                  className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl border border-red-200 bg-red-50 hover:bg-red-100 text-finova-danger text-xs font-semibold"
                >
                  <Flag className="w-3.5 h-3.5" />
                  <span>Report Scam Scheme</span>
                </button>
              </div>
            </div>
          ) : (
            <div className="bg-white rounded-3xl p-10 border border-finova-border text-center text-xs text-finova-muted">
              Submit suspicious text or upload a file on the left to inspect evidence-backed scam indicators.
            </div>
          )}

          <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm">
            <h3 className="text-sm font-bold text-finova-text mb-3 flex items-center gap-2">
              <History className="w-4 h-4 text-primary" />
              <span>Analysis History ({history.length})</span>
            </h3>
            <div className="space-y-2 max-h-60 overflow-y-auto">
              {history.map((item) => (
                <button
                  key={item.id}
                  onClick={() => setResult(item)}
                  className="w-full text-left p-3 rounded-2xl border border-finova-border hover:border-lavender-200 hover:bg-lavender-50/40 flex items-center justify-between gap-3 transition-colors"
                >
                  <div className="min-w-0">
                    <p className="text-xs font-semibold text-finova-text truncate">{item.extractedText || item.summary}</p>
                    <p className="text-[11px] text-finova-muted">{item.inputType} • {new Date(item.createdAt).toLocaleString()}</p>
                  </div>
                  <span className={`px-2.5 py-1 rounded-full text-[10px] font-bold border ${RISK_STYLES[item.riskCategory] || RISK_STYLES.LOW}`}>
                    {item.riskScore}/100
                  </span>
                </button>
              ))}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
