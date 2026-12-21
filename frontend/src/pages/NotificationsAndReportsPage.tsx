import React, { useEffect, useState } from 'react';
import { Bell, Flag, CheckCheck, ShieldAlert, Settings } from 'lucide-react';
import { alertsApi, notificationApi, preferencesApi, userReportsApi, getApiErrorMessage } from '../services/api';
import { NotificationItem } from '../types';

export const NotificationsAndReportsPage: React.FC<{ defaultTab?: 'NOTIFICATIONS' | 'REPORT' }> = ({
  defaultTab = 'NOTIFICATIONS',
}) => {
  const [tab, setTab] = useState<'NOTIFICATIONS' | 'REPORT'>(defaultTab);
  const [notifications, setNotifications] = useState<NotificationItem[]>([]);
  const [prefs, setPrefs] = useState({
    language: 'en',
    aiLearningLevel: 'BEGINNER',
    inAppAlerts: true,
    emailAlerts: true,
    fraudAlerts: true,
    goalReminders: true,
    learningReminders: true,
  });
  const [reports, setReports] = useState<any[]>([]);
  const [reportForm, setReportForm] = useState({
    reportCategory: 'SCAM_SCHEME',
    title: '',
    description: '',
    suspectedEntity: '',
    suspectedContactOrUrl: '',
  });
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    setTab(defaultTab);
  }, [defaultTab]);

  const loadAll = async () => {
    setError(null);
    try {
      const [nRes, pRes, rRes] = await Promise.all([
        notificationApi.getAll(),
        preferencesApi.get(),
        userReportsApi.list(),
      ]);
      setNotifications(Array.isArray(nRes.data) ? nRes.data : []);
      if (pRes.data && typeof pRes.data === 'object') setPrefs(pRes.data);
      setReports(Array.isArray(rRes.data) ? rRes.data : []);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Unable to load notifications and alert preferences.'));
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  const handleEvaluateAlerts = async () => {
    setError(null);
    try {
      const res = await alertsApi.evaluate();
      setNotice(`Evaluated alerts: ${res.data.triggeredCount} notification(s) dispatched.`);
      await loadAll();
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to evaluate alerts.'));
    }
  };

  const handleSavePrefs = async () => {
    setError(null);
    try {
      await preferencesApi.update(prefs);
      setNotice('Notification preferences saved.');
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to save notification preferences.'));
    }
  };

  const handleSubmitReport = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!reportForm.title.trim() || !reportForm.description.trim()) return;
    await userReportsApi.submit(reportForm);
    setReportForm({
      reportCategory: 'SCAM_SCHEME',
      title: '',
      description: '',
      suspectedEntity: '',
      suspectedContactOrUrl: '',
    });
    setNotice('Report submitted cleanly and tracked below.');
    await loadAll();
  };

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm flex flex-wrap items-center justify-between gap-4">
        <div>
          <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
            Module D • Features 14 & 17
          </span>
          <h1 className="text-2xl font-extrabold text-finova-text mt-2">
            Notifications, Fraud Alerts &amp; Scam Reporting
          </h1>
        </div>
        <div className="flex gap-2">
          <button
            onClick={() => setTab('NOTIFICATIONS')}
            className={`px-4 py-2 rounded-2xl text-xs font-bold ${
              tab === 'NOTIFICATIONS' ? 'bg-primary text-white' : 'bg-secondary-bg text-finova-muted'
            }`}
          >
            Alerts &amp; Preferences
          </button>
          <button
            onClick={() => setTab('REPORT')}
            className={`px-4 py-2 rounded-2xl text-xs font-bold ${
              tab === 'REPORT' ? 'bg-primary text-white' : 'bg-secondary-bg text-finova-muted'
            }`}
          >
            Report Scam / Feedback
          </button>
        </div>
      </div>

      {error && <div className="p-3.5 rounded-2xl bg-red-50 border border-red-200 text-xs text-finova-danger font-semibold">{error}</div>}
      {notice && <div className="p-3.5 rounded-2xl bg-sage-50 border border-sage-200 text-xs text-sage-700 font-semibold">{notice}</div>}

      {tab === 'NOTIFICATIONS' ? (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-7 bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-sm font-bold text-finova-text flex items-center gap-2">
                <Bell className="w-4 h-4 text-primary" /> Alerts Feed ({notifications.length})
              </h2>
              <div className="flex gap-2">
                <button
                  onClick={handleEvaluateAlerts}
                  className="px-3 py-1.5 rounded-xl bg-lavender-50 text-primary text-[11px] font-bold"
                >
                  Run Alert Check
                </button>
                <button
                  onClick={async () => {
                    await notificationApi.markAllRead();
                    await loadAll();
                  }}
                  className="px-3 py-1.5 rounded-xl bg-secondary-bg text-finova-text text-[11px] font-bold inline-flex items-center gap-1"
                >
                  <CheckCheck className="w-3.5 h-3.5" /> Mark All Read
                </button>
              </div>
            </div>

            <div className="space-y-2.5 max-h-[500px] overflow-y-auto">
              {notifications.map((n) => (
                <div
                  key={n.id}
                  className={`p-3.5 rounded-2xl border text-xs ${
                    n.type === 'FRAUD_ALERT'
                      ? 'bg-red-50/50 border-red-200'
                      : !n.isRead
                        ? 'bg-lavender-50/50 border-lavender-200'
                        : 'bg-secondary-bg border-finova-border'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-bold text-finova-text flex items-center gap-1.5">
                      {n.type === 'FRAUD_ALERT' && <ShieldAlert className="w-3.5 h-3.5 text-finova-danger" />}
                      {n.title}
                    </span>
                    <span className="text-[10px] font-bold text-primary">{n.type}</span>
                  </div>
                  <p className="text-finova-muted mt-1">{n.message}</p>
                </div>
              ))}
              {notifications.length === 0 && <p className="text-xs text-finova-muted">No notifications yet.</p>}
            </div>
          </div>

          <div className="lg:col-span-5 bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-4">
            <h2 className="text-sm font-bold text-finova-text flex items-center gap-2">
              <Settings className="w-4 h-4 text-primary" /> Alert Channel Preferences
            </h2>
            {(
              [
                ['inAppAlerts', 'In-App Notifications'],
                ['emailAlerts', 'Email Notifications (when Resend/SMTP configured)'],
                ['fraudAlerts', 'Suspicious Activity & Scam Risk Alerts'],
                ['goalReminders', 'Financial Goal Deadline Reminders'],
                ['learningReminders', 'Investor Literacy Learning Reminders'],
              ] as const
            ).map(([key, label]) => (
              <label key={key} className="flex items-center justify-between p-3 rounded-2xl bg-secondary-bg border border-finova-border text-xs font-semibold text-finova-text cursor-pointer">
                <span>{label}</span>
                <input
                  type="checkbox"
                  checked={Boolean((prefs as any)[key])}
                  onChange={(e) => setPrefs((p) => ({ ...p, [key]: e.target.checked }))}
                />
              </label>
            ))}
            <button
              onClick={handleSavePrefs}
              className="w-full py-3 rounded-2xl bg-primary hover:bg-primary-dark text-white text-xs font-bold shadow-sm"
            >
              Save Alert Preferences
            </button>
          </div>
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <form onSubmit={handleSubmitReport} className="lg:col-span-5 bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-4">
            <h2 className="text-sm font-bold text-finova-text flex items-center gap-2">
              <Flag className="w-4 h-4 text-finova-danger" /> Submit Scam Report or AI Feedback
            </h2>
            <select
              value={reportForm.reportCategory}
              onChange={(e) => setReportForm((f) => ({ ...f, reportCategory: e.target.value }))}
              className="w-full rounded-2xl border border-finova-border bg-secondary-bg px-3.5 py-2.5 text-xs font-semibold"
            >
              <option value="SCAM_SCHEME">Report Suspicious Investment Scheme</option>
              <option value="AI_FEEDBACK">Provide Feedback on AI Analysis</option>
              <option value="MISINFORMATION_DISPUTE">Report Incorrect Information</option>
            </select>
            <input
              type="text"
              required
              value={reportForm.title}
              onChange={(e) => setReportForm((f) => ({ ...f, title: e.target.value }))}
              placeholder="Short summary title..."
              className="w-full rounded-2xl border border-finova-border bg-secondary-bg px-3.5 py-2.5 text-xs"
            />
            <input
              type="text"
              value={reportForm.suspectedEntity}
              onChange={(e) => setReportForm((f) => ({ ...f, suspectedEntity: e.target.value }))}
              placeholder="Suspected group / app / handle (optional)"
              className="w-full rounded-2xl border border-finova-border bg-secondary-bg px-3.5 py-2.5 text-xs"
            />
            <input
              type="text"
              value={reportForm.suspectedContactOrUrl}
              onChange={(e) => setReportForm((f) => ({ ...f, suspectedContactOrUrl: e.target.value }))}
              placeholder="Suspected URL / UPI / phone (optional)"
              className="w-full rounded-2xl border border-finova-border bg-secondary-bg px-3.5 py-2.5 text-xs"
            />
            <textarea
              rows={4}
              required
              value={reportForm.description}
              onChange={(e) => setReportForm((f) => ({ ...f, description: e.target.value }))}
              placeholder="Describe what happened or what needs correction..."
              className="w-full rounded-2xl border border-finova-border bg-secondary-bg p-3.5 text-xs"
            />
            <button
              type="submit"
              className="w-full py-3 rounded-2xl bg-primary hover:bg-primary-dark text-white text-xs font-bold shadow-sm"
            >
              Submit Report
            </button>
          </form>

          <div className="lg:col-span-7 bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-3">
            <h2 className="text-sm font-bold text-finova-text">My Submitted Reports ({reports.length})</h2>
            <div className="space-y-2.5 max-h-[480px] overflow-y-auto">
              {reports.map((r) => (
                <div key={r.id} className="p-4 rounded-2xl bg-secondary-bg border border-finova-border text-xs space-y-1.5">
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-bold text-finova-text">{r.title}</span>
                    <span className="px-2.5 py-0.5 rounded-full text-[10px] font-bold bg-lavender-100 text-primary">
                      {r.status}
                    </span>
                  </div>
                  <p className="text-finova-muted">{r.description}</p>
                  {r.adminNotes && (
                    <p className="text-[11px] text-sage-700 font-semibold">Admin Review Note: {r.adminNotes}</p>
                  )}
                </div>
              ))}
              {reports.length === 0 && <p className="text-xs text-finova-muted">You have not submitted any scam reports or disputes.</p>}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
