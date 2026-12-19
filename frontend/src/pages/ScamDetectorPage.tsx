import React, { useEffect, useState } from 'react';
import {
  ShieldAlert,
  ShieldCheck,
  ShieldX,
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
  Lock,
  ScanLine,
  RefreshCw,
} from 'lucide-react';
import { documentsApi, getApiErrorMessage, protectionApi, userReportsApi } from '../services/api';
import { useLanguage } from '../contexts/LanguageContext';
import { ScannerHealthStatus, SecureImageScanResponse } from '../types';

const RISK_STYLES: Record<string, string> = {
  LOW: 'bg-sage-100 text-sage-700 border-sage-200',
  MEDIUM: 'bg-amber-50 text-amber-700 border-amber-200',
  HIGH: 'bg-orange-50 text-orange-700 border-orange-200',
  CRITICAL: 'bg-red-50 text-finova-danger border-red-200',
  UNANALYZED: 'bg-slate-100 text-slate-700 border-slate-200',
};

const AV_STATUS_STYLES: Record<string, string> = {
  CLEAN: 'bg-sage-100 text-sage-700 border-sage-200',
  MALICIOUS: 'bg-red-50 text-finova-danger border-red-300',
  SUSPICIOUS: 'bg-orange-50 text-orange-700 border-orange-300',
  SCAN_FAILED: 'bg-amber-50 text-amber-800 border-amber-300',
};

const IMAGE_EXTENSIONS = new Set(['jpg', 'jpeg', 'png', 'webp']);

export const ScamDetectorPage: React.FC = () => {
  const { t } = useLanguage();
  const [text, setText] = useState('');
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [analyzing, setAnalyzing] = useState(false);
  const [scanStage, setScanStage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<any | null>(null);
  const [imageScanResult, setImageScanResult] = useState<SecureImageScanResponse | null>(null);
  const [scannerHealth, setScannerHealth] = useState<ScannerHealthStatus | null>(null);
  const [securityScans, setSecurityScans] = useState<SecureImageScanResponse[]>([]);
  const [history, setHistory] = useState<any[]>([]);
  const [documents, setDocuments] = useState<any[]>([]);
  const [reportNotice, setReportNotice] = useState<string | null>(null);

  const loadData = async () => {
    try {
      const [hRes, dRes, scanHealthRes, secScansRes] = await Promise.all([
        protectionApi.getScamHistory(),
        documentsApi.list(),
        protectionApi.getScannerStatus(),
        protectionApi.getSecurityScans(),
      ]);
      setHistory(hRes.data || []);
      setDocuments(dRes.data || []);
      setScannerHealth(scanHealthRes.data || null);
      setSecurityScans(secScansRes.data || []);
      if (!result && hRes.data?.length > 0) {
        setResult(hRes.data[0]);
      }
      if (!imageScanResult && secScansRes.data?.length > 0) {
        setImageScanResult(secScansRes.data[0]);
      }
    } catch {
      // Initial empty history allowed
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  const isImageFile = (file: File | null): boolean => {
    if (!file) return false;
    const ext = file.name.split('.').pop()?.toLowerCase() || '';
    return IMAGE_EXTENSIONS.has(ext) || file.type.startsWith('image/');
  };

  const handleAnalyze = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setReportNotice(null);

    if (!text.trim() && !selectedFile) {
      setError('Paste suspicious message text or attach a JPG, JPEG, PNG, WEBP, PDF, or TXT file.');
      return;
    }

    setAnalyzing(true);
    try {
      if (selectedFile && isImageFile(selectedFile)) {
        setScanStage('Running ClamAV malware scan, structural image verification & safe AI check...');
        const scanRes = await protectionApi.scanImageSecurity(selectedFile, text.trim() || undefined);
        setImageScanResult(scanRes.data);
        setSelectedFile(null);
        await loadData();
      } else {
        setScanStage('Analyzing text / document evidence...');
        const res = selectedFile
          ? await protectionApi.analyzeScamFile({ text: text.trim() || undefined, file: selectedFile })
          : await protectionApi.analyzeScamText(text.trim());
        setResult(res.data);
        setSelectedFile(null);
        await loadData();
      }
    } catch (err: any) {
      setError(getApiErrorMessage(err, 'Unable to complete security scan / scam analysis. Please retry.'));
    } finally {
      setAnalyzing(false);
      setScanStage(null);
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
      setError(getApiErrorMessage(err, 'Failed to submit scam report.'));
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

  const refreshScannerHealth = async () => {
    try {
      const res = await protectionApi.getScannerStatus();
      setScannerHealth(res.data);
    } catch {
      // Ignore refresh failure
    }
  };

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
              Module A • Feature 1 & 16
            </span>
            {scannerHealth && (
              <button
                type="button"
                onClick={refreshScannerHealth}
                className={`text-[11px] font-bold px-2.5 py-1 rounded-lg border flex items-center gap-1.5 ${
                  scannerHealth.daemonReachable && scannerHealth.signaturesLoaded
                    ? 'bg-sage-50 text-sage-700 border-sage-200'
                    : 'bg-amber-50 text-amber-800 border-amber-200'
                }`}
                title={scannerHealth.message}
              >
                <ShieldCheck className="w-3.5 h-3.5" />
                <span>
                  {scannerHealth.daemonReachable
                    ? `ClamAV Live (${scannerHealth.engineVersion})`
                    : 'ClamAV Offline (Strict Block Active)'}
                </span>
                <RefreshCw className="w-3 h-3" />
              </button>
            )}
          </div>
          <h1 className="text-2xl font-extrabold text-finova-text mt-2">
            AI Investment Scam Detector &amp; Malware Image Scanner
          </h1>
          <p className="text-xs text-finova-muted mt-1 max-w-2xl">
            Every uploaded image (JPG, JPEG, PNG, WEBP) undergoes mandatory ClamAV malware scanning, magic-byte &amp; ImageIO structural verification, and quarantine isolation before Google Gemini visually inspects financial scam &amp; phishing content.
          </p>
        </div>
        <div className="text-[11px] bg-secondary-bg border border-finova-border rounded-2xl px-4 py-3 text-finova-muted max-w-sm">
          <strong className="text-finova-text">Defense-in-Depth Security:</strong> {t('common.educationalOnly')}
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <form onSubmit={handleAnalyze} className="lg:col-span-5 bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-5">
          <div className="flex items-center gap-2">
            <ShieldAlert className="w-5 h-5 text-primary" />
            <h2 className="text-sm font-bold text-finova-text">Submit Message or Upload Image / Document</h2>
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
              rows={4}
              value={text}
              onChange={(e) => setText(e.target.value)}
              placeholder="Example: 'SEBI approved Telegram VIP group offering 100% guaranteed daily profit. Send ₹5,000 fee via UPI immediately...'"
              className="w-full rounded-2xl border border-finova-border bg-secondary-bg px-4 py-3 text-xs text-finova-text focus:outline-none focus:ring-2 focus:ring-primary/30"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-finova-text mb-1.5">
              Image Malware Scan or Document Upload (JPG, JPEG, PNG, WEBP, PDF, TXT • max 5 MB)
            </label>
            <label className="flex flex-col items-center justify-center border-2 border-dashed border-lavender-200 hover:border-primary rounded-2xl p-5 bg-lavender-50/40 cursor-pointer transition-colors">
              <UploadCloud className="w-6 h-6 text-primary mb-2" />
              <span className="text-xs font-semibold text-finova-text text-center">
                {selectedFile
                  ? `${selectedFile.name} (${Math.max(1, Math.round(selectedFile.size / 1024))} KB)`
                  : 'Choose JPG, JPEG, PNG, WEBP, PDF, or TXT file'}
              </span>
              <span className="text-[11px] text-finova-muted mt-1 text-center">
                ClamAV scan → Magic-byte &amp; ImageIO sanitization → Quarantine on threat → Gemini AI
              </span>
              <input
                type="file"
                accept=".jpg,.jpeg,.png,.webp,.pdf,.txt"
                className="hidden"
                onChange={(e) => setSelectedFile(e.target.files?.[0] || null)}
              />
            </label>
          </div>

          {analyzing && scanStage && (
            <div className="p-3.5 rounded-2xl bg-lavender-50 border border-lavender-200 text-xs text-primary flex items-center gap-2.5">
              <ScanLine className="w-4 h-4 animate-pulse flex-shrink-0" />
              <span className="font-semibold">{scanStage}</span>
            </div>
          )}

          <button
            type="submit"
            disabled={analyzing}
            className="w-full py-3 rounded-2xl bg-primary hover:bg-primary-dark text-white text-xs font-bold shadow-sm transition-all disabled:opacity-60 flex items-center justify-center gap-2"
          >
            <Sparkles className="w-4 h-4" />
            <span>
              {analyzing
                ? 'Scanning & Analyzing...'
                : selectedFile && isImageFile(selectedFile)
                ? 'Run Malware Scan & Gemini Image Analysis'
                : 'Run Scam Risk Assessment'}
            </span>
          </button>

          <div className="pt-2 border-t border-finova-border">
            <h3 className="text-xs font-bold text-finova-text mb-2 flex items-center gap-1.5">
              <Lock className="w-3.5 h-3.5 text-primary" />
              <span>Recent Image Security Scans ({securityScans.length})</span>
            </h3>
            <div className="space-y-2 max-h-52 overflow-y-auto">
              {securityScans.length === 0 ? (
                <p className="text-[11px] text-finova-muted">No image security scans recorded yet.</p>
              ) : (
                securityScans.map((scan) => (
                  <button
                    key={scan.scanId}
                    type="button"
                    onClick={() => setImageScanResult(scan)}
                    className="w-full text-left flex items-center justify-between gap-2 p-2.5 rounded-xl bg-secondary-bg border border-finova-border hover:border-primary text-[11px]"
                  >
                    <div className="min-w-0">
                      <p className="font-semibold text-finova-text truncate">{scan.originalFilename}</p>
                      <p className="text-finova-muted">
                        {scan.fileType} • {Math.max(1, Math.round(scan.fileSize / 1024))} KB • AI: {scan.aiAnalysisStatus}
                      </p>
                    </div>
                    <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${AV_STATUS_STYLES[scan.antivirusStatus] || AV_STATUS_STYLES.SCAN_FAILED}`}>
                      {scan.antivirusStatus}
                    </span>
                  </button>
                ))
              )}
            </div>
          </div>

          <div className="pt-2 border-t border-finova-border">
            <h3 className="text-xs font-bold text-finova-text mb-2 flex items-center gap-1.5">
              <FileText className="w-3.5 h-3.5 text-primary" />
              <span>Your Securely Stored Documents ({documents.length})</span>
            </h3>
            <div className="space-y-2 max-h-40 overflow-y-auto">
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
          {/* DEDICATED MALICIOUS FILE & IMAGE SECURITY SCAN CARD */}
          {imageScanResult && (
            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="flex items-center gap-2">
                  {imageScanResult.antivirusStatus === 'MALICIOUS' ? (
                    <ShieldX className="w-5 h-5 text-finova-danger" />
                  ) : imageScanResult.antivirusStatus === 'CLEAN' ? (
                    <ShieldCheck className="w-5 h-5 text-sage-600" />
                  ) : (
                    <ShieldAlert className="w-5 h-5 text-amber-600" />
                  )}
                  <div>
                    <span className="text-[10px] font-bold uppercase tracking-wider text-finova-muted">
                      Image Security Scan • {imageScanResult.scanId}
                    </span>
                    <h2 className="text-base font-extrabold text-finova-text">
                      {imageScanResult.originalFilename}
                    </h2>
                  </div>
                </div>
                <div className="flex flex-wrap items-center gap-2">
                  <span className={`px-3 py-1 rounded-full text-xs font-bold border ${AV_STATUS_STYLES[imageScanResult.antivirusStatus] || AV_STATUS_STYLES.SCAN_FAILED}`}>
                    AV: {imageScanResult.antivirusStatus}
                  </span>
                  <span className="px-3 py-1 rounded-full text-xs font-semibold bg-lavender-50 text-primary border border-lavender-200">
                    Gemini AI: {imageScanResult.aiAnalysisStatus}
                  </span>
                </div>
              </div>

              {/* Metadata Grid */}
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-[11px]">
                <div className="p-2.5 rounded-xl bg-secondary-bg border border-finova-border">
                  <span className="text-finova-muted block">File Type</span>
                  <strong className="text-finova-text">{imageScanResult.fileType}</strong>
                </div>
                <div className="p-2.5 rounded-xl bg-secondary-bg border border-finova-border">
                  <span className="text-finova-muted block">File Size</span>
                  <strong className="text-finova-text">
                    {imageScanResult.fileSize} bytes ({Math.max(1, Math.round(imageScanResult.fileSize / 1024))} KB)
                  </strong>
                </div>
                <div className="p-2.5 rounded-xl bg-secondary-bg border border-finova-border">
                  <span className="text-finova-muted block">Final Security Result</span>
                  <strong className="text-finova-text">{imageScanResult.finalSecurityResult}</strong>
                </div>
                <div className="p-2.5 rounded-xl bg-secondary-bg border border-finova-border">
                  <span className="text-finova-muted block">Scanner Engine</span>
                  <strong className="text-finova-text truncate block">{imageScanResult.scannerEngine || 'ClamAV'}</strong>
                </div>
              </div>

              {/* Prominent Required Security Notice Banner */}
              <div
                className={`p-4 rounded-2xl border text-xs leading-relaxed flex items-start gap-2.5 ${
                  imageScanResult.antivirusStatus === 'MALICIOUS'
                    ? 'bg-red-50 border-red-300 text-red-900 font-bold'
                    : imageScanResult.antivirusStatus === 'CLEAN'
                    ? 'bg-sage-50 border-sage-200 text-sage-900'
                    : imageScanResult.antivirusStatus === 'SUSPICIOUS'
                    ? 'bg-orange-50 border-orange-300 text-orange-900 font-semibold'
                    : 'bg-amber-50 border-amber-300 text-amber-900 font-semibold'
                }`}
              >
                <AlertTriangle className="w-4 h-4 flex-shrink-0 mt-0.5" />
                <div>
                  <p>{imageScanResult.securityNotice}</p>
                  {imageScanResult.detectedThreat && (
                    <p className="mt-1 font-extrabold">Detected Threat / Anomaly: {imageScanResult.detectedThreat}</p>
                  )}
                  {imageScanResult.quarantined && (
                    <p className="mt-1 text-[11px] font-semibold">Quarantine Status: Payload isolated in private non-public quarantine vault.</p>
                  )}
                </div>
              </div>

              {/* Structural Validation Details */}
              {imageScanResult.structuralChecks && (
                <div className="p-3.5 rounded-2xl bg-secondary-bg border border-finova-border text-[11px] flex flex-wrap gap-3 items-center justify-between">
                  <span>
                    Magic Bytes: <strong>{imageScanResult.structuralChecks.magicBytesValid ? 'Valid' : 'Invalid'}</strong> • MIME Match:{' '}
                    <strong>{imageScanResult.structuralChecks.mimeMatched ? 'Matched' : 'Mismatch'}</strong> • Decoded:{' '}
                    <strong>
                      {imageScanResult.structuralChecks.imageDecoded
                        ? `${imageScanResult.structuralChecks.width}x${imageScanResult.structuralChecks.height}px`
                        : 'Blocked'}
                    </strong>
                  </span>
                  <span>
                    Re-encoded Safe Copy: <strong>{imageScanResult.structuralChecks.reEncodedSanitized ? 'Yes (EXIF stripped)' : 'No'}</strong>
                  </span>
                </div>
              )}

              {/* Gemini Visual Scam Analysis (Separate from Malware Scan) */}
              {imageScanResult.aiScamAnalysis && (
                <div className="p-4 rounded-2xl border border-lavender-200 bg-lavender-50/40 space-y-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div>
                      <span className="text-[10px] font-bold uppercase text-primary">
                        Gemini Visual Financial Scam Analysis ({imageScanResult.aiScamAnalysis.modelUsed})
                      </span>
                      <h3 className="text-sm font-extrabold text-finova-text">
                        Scam Risk Score: {imageScanResult.aiScamAnalysis.riskScore} / 100
                      </h3>
                    </div>
                    <span className={`px-2.5 py-1 rounded-full text-[11px] font-bold border ${RISK_STYLES[imageScanResult.aiScamAnalysis.riskCategory] || RISK_STYLES.LOW}`}>
                      {imageScanResult.aiScamAnalysis.riskCategory}
                    </span>
                  </div>

                  <p className="text-xs text-finova-text font-semibold">
                    {imageScanResult.aiScamAnalysis.detectedSuspiciousContent}
                  </p>
                  <p className="text-xs text-finova-muted leading-relaxed">
                    {imageScanResult.aiScamAnalysis.explanation}
                  </p>

                  {imageScanResult.aiScamAnalysis.warningSigns?.length > 0 && (
                    <div>
                      <p className="text-[11px] font-bold text-finova-text mb-1">Warning Signs</p>
                      <ul className="list-disc pl-4 space-y-1 text-xs text-finova-text">
                        {imageScanResult.aiScamAnalysis.warningSigns.map((w, i) => <li key={i}>{w}</li>)}
                      </ul>
                    </div>
                  )}

                  {imageScanResult.aiScamAnalysis.recommendedActions?.length > 0 && (
                    <div>
                      <p className="text-[11px] font-bold text-finova-text mb-1">Recommended Actions</p>
                      <ul className="space-y-1">
                        {imageScanResult.aiScamAnalysis.recommendedActions.map((a, i) => (
                          <li key={i} className="flex items-start gap-1.5 text-xs text-finova-text">
                            <CheckCircle2 className="w-3.5 h-3.5 text-sage-600 flex-shrink-0 mt-0.5" />
                            <span>{a}</span>
                          </li>
                        ))}
                      </ul>
                    </div>
                  )}
                </div>
              )}

              <p className="text-[11px] text-finova-muted">{imageScanResult.safetyDisclaimer}</p>
            </div>
          )}

          {/* EXISTING TEXT / DOCUMENT SCAM ASSESSMENT PANEL */}
          {result ? (
            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-5">
              <div className="flex flex-wrap items-center justify-between gap-4">
                <div>
                  <span className="text-[11px] font-semibold text-finova-muted">Assessment Mode: {result.analysisMode}</span>
                  <h2 className="text-lg font-extrabold text-finova-text">Scam Risk Score: {result.riskScore} / 100</h2>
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
              Submit suspicious text or upload an image/document on the left to inspect security &amp; scam results.
            </div>
          )}

          <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm">
            <h3 className="text-sm font-bold text-finova-text mb-3 flex items-center gap-2">
              <History className="w-4 h-4 text-primary" />
              <span>Scam Analysis History ({history.length})</span>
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
