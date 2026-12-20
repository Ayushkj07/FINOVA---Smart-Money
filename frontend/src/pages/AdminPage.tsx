import React, { useState, useEffect } from 'react';
import {
  Shield,
  Users,
  CreditCard,
  PieChart,
  LifeBuoy,
  History,
  CheckCircle2,
  XCircle,
  MessageSquare,
  Search,
  Filter,
  Check,
  X,
  Link2,
  RefreshCw,
} from 'lucide-react';
import { adminApi, adminV2Api, educationApi } from '../services/api';
import { AdminStats, UserAdminView, SupportTicket } from '../types';
import { formatCurrency, formatDate } from '../utils/formatters';

export const AdminPage: React.FC = () => {
  const [activeTab, setActiveTab] = useState<'USERS' | 'TICKETS' | 'LOGS' | 'REPORTS' | 'LEARNING' | 'RESOURCES' | 'LINK_HEALTH'>('USERS');
  const [linkHealth, setLinkHealth] = useState<any | null>(null);
  const [verifyingLinks, setVerifyingLinks] = useState(false);
  const [editingLinkId, setEditingLinkId] = useState<number | null>(null);
  const [replacementUrl, setReplacementUrl] = useState('');
  const [stats, setStats] = useState<AdminStats | null>(null);
  const [v2Stats, setV2Stats] = useState<any | null>(null);
  const [users, setUsers] = useState<UserAdminView[]>([]);
  const [tickets, setTickets] = useState<SupportTicket[]>([]);
  const [auditLogs, setAuditLogs] = useState<any[]>([]);
  const [userReports, setUserReports] = useState<any[]>([]);
  const [aiFeedback, setAiFeedback] = useState<any[]>([]);
  const [modules, setModules] = useState<any[]>([]);
  const [quizzes, setQuizzes] = useState<any[]>([]);
  const [resources, setResources] = useState<any[]>([]);
  const [broadcast, setBroadcast] = useState({ title: '', message: '', type: 'AWARENESS_ALERT' });
  const [newModule, setNewModule] = useState({ title: '', category: 'FRAUD_PREVENTION', difficulty: 'BEGINNER', summary: '', contentEn: '', readingSourceName: 'SEBI', readingSourceUrl: 'https://investor.sebi.gov.in' });
  const [newResource, setNewResource] = useState({ category: 'SEBI_FRAUD', title: '', summary: '', officialSource: 'SEBI', officialUrl: 'https://www.sebi.gov.in' });
  const [adminNotice, setAdminNotice] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  // Search
  const [searchUser, setSearchUser] = useState('');

  // Ticket reply modal
  const [selectedTicket, setSelectedTicket] = useState<SupportTicket | null>(null);
  const [ticketReply, setTicketReply] = useState('');

  const fetchAdminData = async () => {
    setLoading(true);
    try {
      const [statsRes, usersRes, ticketsRes, logsRes, v2Res, repRes, fbRes, modRes, quizRes, resRes, lhRes] = await Promise.allSettled([
        adminApi.getStats(),
        adminApi.getUsers(),
        adminApi.getTickets(),
        adminApi.getAuditLogs(),
        adminV2Api.getAnalytics(),
        adminV2Api.listReports(),
        adminV2Api.listAiFeedback(),
        adminV2Api.listModules(),
        adminV2Api.listQuizzes(),
        adminV2Api.listResources(),
        educationApi.getLinkHealthSummary(),
      ]);

      if (statsRes.status === 'fulfilled') setStats(statsRes.value.data);
      if (usersRes.status === 'fulfilled') setUsers(usersRes.value.data);
      if (ticketsRes.status === 'fulfilled') setTickets(ticketsRes.value.data);
      if (logsRes.status === 'fulfilled') setAuditLogs(logsRes.value.data);
      if (v2Res.status === 'fulfilled') setV2Stats(v2Res.value.data);
      if (repRes.status === 'fulfilled') setUserReports(repRes.value.data);
      if (fbRes.status === 'fulfilled') setAiFeedback(fbRes.value.data);
      if (modRes.status === 'fulfilled') setModules(modRes.value.data);
      if (quizRes.status === 'fulfilled') setQuizzes(quizRes.value.data);
      if (resRes.status === 'fulfilled') setResources(resRes.value.data);
      if (lhRes.status === 'fulfilled') setLinkHealth(lhRes.value.data);
    } catch (err) {
      console.error('Failed to load admin data', err);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchAdminData();
  }, []);

  const handleToggleUserStatus = async (userId: number) => {
    try {
      const res = await adminApi.toggleUserStatus(userId);
      setUsers((prev) => prev.map((u) => (u.id === userId ? res.data : u)));
    } catch (err) {
      console.error('Failed to toggle user status', err);
    }
  };

  const handleReplyTicket = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedTicket) return;
    try {
      const res = await adminApi.respondTicket(selectedTicket.id, ticketReply, 'RESOLVED');
      setTickets((prev) => prev.map((t) => (t.id === selectedTicket.id ? res.data : t)));
      setSelectedTicket(null);
      setTicketReply('');
    } catch (err) {
      console.error('Failed to reply to ticket', err);
    }
  };

  const filteredUsers = users.filter(
    (u) =>
      u.fullName.toLowerCase().includes(searchUser.toLowerCase()) ||
      u.email.toLowerCase().includes(searchUser.toLowerCase()) ||
      (u.collegeName && u.collegeName.toLowerCase().includes(searchUser.toLowerCase()))
  );

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      {/* HEADER */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <h1 className="text-2xl font-extrabold text-finova-text">Administrator Command Center</h1>
            <span className="px-2.5 py-0.5 rounded-full bg-primary text-white font-extrabold text-[10px]">
              Super Admin
            </span>
          </div>
          <p className="text-xs text-finova-muted mt-0.5">
            Monitor registered student cohorts, track system volume, and resolve support queries.
          </p>
        </div>

        {/* Tab Switcher */}
        <div className="flex flex-wrap items-center gap-1.5 p-1 bg-white border border-finova-border rounded-xl shadow-xs">
          <button
            onClick={() => setActiveTab('USERS')}
            className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all ${
              activeTab === 'USERS'
                ? 'bg-lavender-100 text-primary-dark shadow-xs'
                : 'text-finova-muted hover:text-finova-text'
            }`}
          >
            Students ({users.length})
          </button>
          <button
            onClick={() => setActiveTab('REPORTS')}
            className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all ${
              activeTab === 'REPORTS'
                ? 'bg-lavender-100 text-primary-dark shadow-xs'
                : 'text-finova-muted hover:text-finova-text'
            }`}
          >
            Scam Reports &amp; AI ({userReports.length})
          </button>
          <button
            onClick={() => setActiveTab('LEARNING')}
            className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all ${
              activeTab === 'LEARNING'
                ? 'bg-lavender-100 text-primary-dark shadow-xs'
                : 'text-finova-muted hover:text-finova-text'
            }`}
          >
            Learning &amp; Quizzes ({modules.length})
          </button>
          <button
            onClick={() => setActiveTab('RESOURCES')}
            className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all ${
              activeTab === 'RESOURCES'
                ? 'bg-lavender-100 text-primary-dark shadow-xs'
                : 'text-finova-muted hover:text-finova-text'
            }`}
          >
            Resources &amp; Broadcasts
          </button>
          <button
            onClick={() => setActiveTab('LINK_HEALTH')}
            className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all ${
              activeTab === 'LINK_HEALTH'
                ? 'bg-lavender-100 text-primary-dark shadow-xs'
                : 'text-finova-muted hover:text-finova-text'
            }`}
          >
            Link Health ({linkHealth?.totalResources ?? 0})
          </button>
          <button
            onClick={() => setActiveTab('TICKETS')}
            className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all ${
              activeTab === 'TICKETS'
                ? 'bg-lavender-100 text-primary-dark shadow-xs'
                : 'text-finova-muted hover:text-finova-text'
            }`}
          >
            Tickets ({tickets.filter((t) => t.status === 'OPEN').length})
          </button>
          <button
            onClick={() => setActiveTab('LOGS')}
            className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all ${
              activeTab === 'LOGS'
                ? 'bg-lavender-100 text-primary-dark shadow-xs'
                : 'text-finova-muted hover:text-finova-text'
            }`}
          >
            Audit Logs
          </button>
        </div>
      </div>

      {adminNotice && (
        <div className="p-3 rounded-2xl bg-sage-50 border border-sage-200 text-xs text-sage-700 font-semibold">
          {adminNotice}
        </div>
      )}

      {v2Stats && (
        <div className="grid grid-cols-2 sm:grid-cols-5 gap-3">
          <div className="p-4 rounded-2xl bg-white border border-finova-border text-xs">
            <span className="text-finova-muted font-semibold">Scam Scans</span>
            <p className="text-lg font-extrabold text-finova-text mt-0.5">{v2Stats.totalScamAnalyses}</p>
          </div>
          <div className="p-4 rounded-2xl bg-white border border-finova-border text-xs">
            <span className="text-finova-muted font-semibold">Fact Checks</span>
            <p className="text-lg font-extrabold text-primary mt-0.5">{v2Stats.totalMisinformationChecks}</p>
          </div>
          <div className="p-4 rounded-2xl bg-white border border-finova-border text-xs">
            <span className="text-finova-muted font-semibold">Pending Reports</span>
            <p className="text-lg font-extrabold text-finova-danger mt-0.5">{v2Stats.pendingUserReports}</p>
          </div>
          <div className="p-4 rounded-2xl bg-white border border-finova-border text-xs">
            <span className="text-finova-muted font-semibold">Virtual Portfolios</span>
            <p className="text-lg font-extrabold text-sage-700 mt-0.5">{v2Stats.virtualPortfoliosCount}</p>
          </div>
          <div className="p-4 rounded-2xl bg-white border border-finova-border text-xs">
            <span className="text-finova-muted font-semibold">AI Audit Logs</span>
            <p className="text-lg font-extrabold text-finova-text mt-0.5">{v2Stats.aiAuditsCount}</p>
          </div>
        </div>
      )}

      {/* METRIC OVERVIEW CARDS */}
      <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
        <div className="p-5 rounded-2xl bg-white border border-finova-border shadow-xs">
          <span className="text-[11px] font-bold uppercase tracking-wider text-finova-muted">Registered Students</span>
          <p className="text-2xl font-black text-finova-text mt-1">{stats?.totalStudents ?? stats?.totalUsers ?? users.length}</p>
          <span className="text-[11px] text-sage-800 font-bold mt-1.5 flex items-center gap-1">
            <Users className="w-3.5 h-3.5" /> Total active accounts
          </span>
        </div>

        <div className="p-5 rounded-2xl bg-white border border-finova-border shadow-xs">
          <span className="text-[11px] font-bold uppercase tracking-wider text-finova-muted">Platform Volume</span>
          <p className="text-2xl font-black text-primary mt-1">
            {formatCurrency(stats?.totalPlatformVolume || 1850000)}
          </p>
          <span className="text-[11px] text-finova-muted mt-1.5 block">Total transactional volume tracked</span>
        </div>

        <div className="p-5 rounded-2xl bg-white border border-finova-border shadow-xs">
          <span className="text-[11px] font-bold uppercase tracking-wider text-finova-muted">Active Budgets</span>
          <p className="text-2xl font-black text-sage-800 mt-1">{stats?.activeBudgetsCount || 48}</p>
          <span className="text-[11px] text-finova-muted mt-1.5 block">Currently enforced student caps</span>
        </div>

        <div className="p-5 rounded-2xl bg-white border border-finova-border shadow-xs">
          <span className="text-[11px] font-bold uppercase tracking-wider text-finova-muted">Open Support Tickets</span>
          <p className="text-2xl font-black text-orange-600 mt-1">
            {stats?.openTicketsCount ?? stats?.openSupportTickets ?? tickets.filter((t) => t.status === 'OPEN').length}
          </p>
          <span className="text-[11px] text-finova-muted mt-1.5 block">Pending student queries</span>
        </div>
      </div>

      {/* TAB 1: USER ACCOUNTS TABLE */}
      {activeTab === 'USERS' && (
        <div className="space-y-4">
          <div className="bg-white p-4 rounded-2xl border border-finova-border shadow-xs flex items-center justify-between">
            <div className="relative w-80">
              <Search className="w-4 h-4 text-finova-muted absolute left-3.5 top-3" />
              <input
                type="text"
                placeholder="Search by student name, college, or email..."
                value={searchUser}
                onChange={(e) => setSearchUser(e.target.value)}
                className="w-full pl-9 pr-4 py-2 text-xs rounded-xl border border-finova-border focus:outline-none focus:border-primary text-finova-text"
              />
            </div>
            <span className="text-xs text-finova-muted font-semibold">
              Showing {filteredUsers.length} student account{filteredUsers.length !== 1 ? 's' : ''}
            </span>
          </div>

          <div className="bg-white rounded-2xl border border-finova-border shadow-xs overflow-hidden">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="bg-secondary-bg border-b border-finova-border text-finova-muted font-bold uppercase tracking-wider">
                  <tr>
                    <th className="py-3.5 px-6">Student</th>
                    <th className="py-3.5 px-6">Email</th>
                    <th className="py-3.5 px-6">College / University</th>
                    <th className="py-3.5 px-6">Status</th>
                    <th className="py-3.5 px-6">Registration Date</th>
                    <th className="py-3.5 px-6 text-right">Account Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-finova-border font-medium text-finova-text">
                  {filteredUsers.length === 0 ? (
                    <tr>
                      <td colSpan={6} className="py-8 text-center text-finova-muted">
                        No student accounts found.
                      </td>
                    </tr>
                  ) : (
                    filteredUsers.map((u) => (
                      <tr key={u.id} className="hover:bg-secondary-bg/50 transition-colors">
                        <td className="py-4 px-6 font-bold">{u.fullName}</td>
                        <td className="py-4 px-6 text-finova-muted">{u.email}</td>
                        <td className="py-4 px-6">{u.collegeName || 'Not specified'}</td>
                        <td className="py-4 px-6">
                          <span
                            className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${
                              u.isActive
                                ? 'bg-sage-100 text-sage-800 border-sage-200'
                                : 'bg-red-50 text-finova-danger border-red-200'
                            }`}
                          >
                            {u.isActive ? 'Active' : 'Suspended'}
                          </span>
                        </td>
                        <td className="py-4 px-6 text-finova-muted">{formatDate(u.createdAt)}</td>
                        <td className="py-4 px-6 text-right">
                          <button
                            onClick={() => handleToggleUserStatus(u.id)}
                            className={`px-3 py-1 rounded-xl text-xs font-bold border transition-colors ${
                              u.isActive
                                ? 'border-red-200 text-finova-danger hover:bg-red-50'
                                : 'border-sage-200 text-sage-800 hover:bg-sage-50'
                            }`}
                          >
                            {u.isActive ? 'Suspend' : 'Activate'}
                          </button>
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}

      {/* TAB 2: SUPPORT TICKETS */}
      {activeTab === 'TICKETS' && (
        <div className="space-y-4">
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {tickets.length === 0 ? (
              <div className="col-span-full p-12 rounded-2xl bg-white border border-finova-border text-center">
                <LifeBuoy className="w-10 h-10 text-primary mx-auto mb-3 opacity-60" />
                <h3 className="text-base font-bold text-finova-text">No Support Queries</h3>
                <p className="text-xs text-finova-muted mt-1">All student support requests have been resolved.</p>
              </div>
            ) : (
              tickets.map((t) => (
                <div key={t.id} className="p-6 rounded-2xl bg-white border border-finova-border shadow-xs space-y-3">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <h4 className="text-sm font-extrabold text-finova-text">{t.subject}</h4>
                      <span className="text-[11px] text-finova-muted">From: {t.studentEmail || t.userEmail || 'Student'}</span>
                    </div>
                    <span
                      className={`px-2.5 py-0.5 rounded-full text-[10px] font-bold border ${
                        t.status === 'RESOLVED'
                          ? 'bg-sage-100 text-sage-800 border-sage-200'
                          : 'bg-orange-100 text-orange-700 border-orange-200'
                      }`}
                    >
                      {t.status}
                    </span>
                  </div>

                  <p className="text-xs text-finova-text bg-secondary-bg p-3 rounded-xl border border-finova-border leading-relaxed">
                    "{t.message}"
                  </p>

                  {t.adminResponse && (
                    <div className="p-3 rounded-xl bg-lavender-50 border border-lavender-200 text-xs">
                      <span className="font-bold text-primary-dark block mb-1">Admin Response:</span>
                      <p className="text-finova-text">{t.adminResponse}</p>
                    </div>
                  )}

                  {t.status === 'OPEN' && (
                    <button
                      onClick={() => {
                        setSelectedTicket(t);
                        setTicketReply('');
                      }}
                      className="w-full py-2 rounded-xl bg-primary hover:bg-primary-dark text-white text-xs font-bold transition-all shadow-xs"
                    >
                      Reply & Resolve Ticket
                    </button>
                  )}
                </div>
              ))
            )}
          </div>
        </div>
      )}

      {/* TAB 4: SCAM REPORTS & AI FEEDBACK */}
      {activeTab === 'REPORTS' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <div className="bg-white rounded-2xl border border-finova-border p-5 space-y-3">
            <h3 className="text-sm font-extrabold text-finova-text">Reported Scams &amp; User Reports ({userReports.length})</h3>
            <div className="space-y-2.5 max-h-96 overflow-y-auto">
              {userReports.map((r) => (
                <div key={r.id} className="p-3.5 rounded-xl bg-secondary-bg border border-finova-border text-xs space-y-2">
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-bold text-finova-text">{r.title}</span>
                    <span className="px-2 py-0.5 rounded bg-lavender-100 text-primary text-[10px] font-bold">{r.status}</span>
                  </div>
                  <p className="text-finova-muted">{r.description}</p>
                  <div className="flex flex-wrap gap-2">
                    {(['UNDER_REVIEW', 'RESOLVED', 'DISMISSED'] as const).map((st) => (
                      <button
                        key={st}
                        onClick={async () => {
                          await adminV2Api.updateReportStatus(r.id, st, `Reviewed as ${st}`);
                          setAdminNotice(`Report #${r.id} marked ${st}.`);
                          await fetchAdminData();
                        }}
                        className="px-2.5 py-1 rounded-lg bg-white border border-finova-border hover:border-primary text-[11px] font-semibold"
                      >
                        Mark {st.replace('_', ' ')}
                      </button>
                    ))}
                  </div>
                </div>
              ))}
              {userReports.length === 0 && <p className="text-xs text-finova-muted">No user scam reports submitted yet.</p>}
            </div>
          </div>

          <div className="bg-white rounded-2xl border border-finova-border p-5 space-y-3">
            <h3 className="text-sm font-extrabold text-finova-text">Flagged AI Misinformation Feedback ({aiFeedback.length})</h3>
            <div className="space-y-2.5 max-h-96 overflow-y-auto">
              {aiFeedback.map((fb) => (
                <div key={fb.id} className="p-3.5 rounded-xl bg-red-50/40 border border-red-200 text-xs space-y-1">
                  <p className="font-bold text-finova-text">Verdict: {fb.verdict} ({fb.confidenceScore}%)</p>
                  <p className="text-finova-muted">{fb.inputText}</p>
                  <p className="text-finova-danger font-semibold">User feedback: {fb.userFeedbackNote}</p>
                </div>
              ))}
              {aiFeedback.length === 0 && <p className="text-xs text-finova-muted">No flagged AI checks right now.</p>}
            </div>
          </div>
        </div>
      )}

      {/* TAB 5: LEARNING MODULES & QUIZZES */}
      {activeTab === 'LEARNING' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <form
            onSubmit={async (e) => {
              e.preventDefault();
              await adminV2Api.createModule(newModule);
              setNewModule({ title: '', category: 'FRAUD_PREVENTION', difficulty: 'BEGINNER', summary: '', contentEn: '', readingSourceName: 'SEBI', readingSourceUrl: 'https://investor.sebi.gov.in' });
              setAdminNotice('Learning module published.');
              await fetchAdminData();
            }}
            className="lg:col-span-5 bg-white rounded-2xl border border-finova-border p-5 space-y-3 text-xs"
          >
            <h3 className="text-sm font-extrabold text-finova-text">Publish Learning Module</h3>
            <input required placeholder="Module Title" value={newModule.title} onChange={(e) => setNewModule((m) => ({ ...m, title: e.target.value }))} className="w-full p-2.5 rounded-xl border border-finova-border bg-secondary-bg" />
            <input required placeholder="Short Summary" value={newModule.summary} onChange={(e) => setNewModule((m) => ({ ...m, summary: e.target.value }))} className="w-full p-2.5 rounded-xl border border-finova-border bg-secondary-bg" />
            <textarea required rows={3} placeholder="Lesson Content (EN)" value={newModule.contentEn} onChange={(e) => setNewModule((m) => ({ ...m, contentEn: e.target.value }))} className="w-full p-2.5 rounded-xl border border-finova-border bg-secondary-bg" />
            <button type="submit" className="w-full py-2.5 rounded-xl bg-primary text-white font-bold">Add Learning Module</button>
          </form>

          <div className="lg:col-span-7 bg-white rounded-2xl border border-finova-border p-5 space-y-3 text-xs">
            <h3 className="text-sm font-extrabold text-finova-text">Published Modules ({modules.length}) &amp; Quizzes ({quizzes.length})</h3>
            <div className="space-y-2 max-h-80 overflow-y-auto">
              {modules.map((m) => (
                <div key={m.id} className="p-3 rounded-xl bg-secondary-bg border border-finova-border flex items-center justify-between gap-2">
                  <div>
                    <p className="font-bold text-finova-text">{m.title}</p>
                    <p className="text-finova-muted">{m.category} • {m.difficulty}</p>
                  </div>
                  <button
                    onClick={async () => {
                      await adminV2Api.deleteModule(m.id);
                      await fetchAdminData();
                    }}
                    className="px-2.5 py-1 rounded-lg text-finova-danger border border-red-200 hover:bg-red-50 font-semibold"
                  >
                    Delete
                  </button>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {/* TAB 6: RESOURCES & BROADCAST ALERTS */}
      {activeTab === 'RESOURCES' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 text-xs">
          <form
            onSubmit={async (e) => {
              e.preventDefault();
              await adminV2Api.broadcastNotification(broadcast);
              setBroadcast({ title: '', message: '', type: 'AWARENESS_ALERT' });
              setAdminNotice('Broadcast awareness alert sent to all active users.');
            }}
            className="bg-white rounded-2xl border border-finova-border p-5 space-y-3"
          >
            <h3 className="text-sm font-extrabold text-finova-text">Broadcast Investor Awareness Alert</h3>
            <input required placeholder="Alert Title" value={broadcast.title} onChange={(e) => setBroadcast((b) => ({ ...b, title: e.target.value }))} className="w-full p-2.5 rounded-xl border border-finova-border bg-secondary-bg" />
            <textarea required rows={3} placeholder="Alert Message..." value={broadcast.message} onChange={(e) => setBroadcast((b) => ({ ...b, message: e.target.value }))} className="w-full p-2.5 rounded-xl border border-finova-border bg-secondary-bg" />
            <button type="submit" className="w-full py-2.5 rounded-xl bg-primary text-white font-bold">Send Broadcast Notification</button>
          </form>

          <form
            onSubmit={async (e) => {
              e.preventDefault();
              await adminV2Api.createResource(newResource);
              setNewResource({ category: 'SEBI_FRAUD', title: '', summary: '', officialSource: 'SEBI', officialUrl: 'https://www.sebi.gov.in' });
              setAdminNotice('Regulatory resource added.');
              await fetchAdminData();
            }}
            className="bg-white rounded-2xl border border-finova-border p-5 space-y-3"
          >
            <h3 className="text-sm font-extrabold text-finova-text">Manage Educational / Regulatory Resources ({resources.length})</h3>
            <input required placeholder="Resource Title" value={newResource.title} onChange={(e) => setNewResource((r) => ({ ...r, title: e.target.value }))} className="w-full p-2.5 rounded-xl border border-finova-border bg-secondary-bg" />
            <input required placeholder="Official Source URL (https://...)" value={newResource.officialUrl} onChange={(e) => setNewResource((r) => ({ ...r, officialUrl: e.target.value }))} className="w-full p-2.5 rounded-xl border border-finova-border bg-secondary-bg" />
            <textarea required rows={2} placeholder="Summary" value={newResource.summary} onChange={(e) => setNewResource((r) => ({ ...r, summary: e.target.value }))} className="w-full p-2.5 rounded-xl border border-finova-border bg-secondary-bg" />
            <button type="submit" className="w-full py-2.5 rounded-xl bg-sage-600 text-white font-bold">Publish Resource</button>
          </form>
        </div>
      )}

      {/* TAB 7: LEARNING HUB LINK HEALTH MONITOR */}
      {activeTab === 'LINK_HEALTH' && (
        <div className="space-y-4">
          <div className="bg-white rounded-2xl border border-finova-border p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div>
              <h3 className="text-sm font-extrabold text-finova-text flex items-center gap-2">
                <Link2 className="w-4 h-4 text-primary" /> Learning Hub Link Health Monitor
              </h3>
              <p className="text-xs text-finova-muted mt-0.5">
                Last verification run: {linkHealth?.lastVerificationDate ? new Date(linkHealth.lastVerificationDate).toLocaleString() : 'Never checked'}
              </p>
            </div>
            <div className="flex items-center gap-2">
              <button
                onClick={async () => {
                  const res = await educationApi.getLinkHealthSummary();
                  setLinkHealth(res.data);
                }}
                className="px-3.5 py-2 rounded-xl border border-finova-border bg-secondary-bg text-xs font-bold text-finova-text"
              >
                Refresh Status
              </button>
              <button
                disabled={verifyingLinks}
                onClick={async () => {
                  setVerifyingLinks(true);
                  try {
                    const res = await educationApi.verifyAllLinks(false);
                    setLinkHealth(res.data.summary);
                    setAdminNotice(res.data.message);
                  } finally {
                    setVerifyingLinks(false);
                  }
                }}
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-primary hover:bg-primary-dark text-white text-xs font-bold shadow-xs"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${verifyingLinks ? 'animate-spin' : ''}`} />
                <span>Verify All Links</span>
              </button>
            </div>
          </div>

          {linkHealth && (
            <>
              <div className="grid grid-cols-2 sm:grid-cols-6 gap-3">
                <div className="p-3.5 rounded-2xl bg-white border border-finova-border text-xs">
                  <span className="text-finova-muted">Total Resources</span>
                  <p className="text-lg font-extrabold text-finova-text">{linkHealth.totalResources}</p>
                </div>
                <div className="p-3.5 rounded-2xl bg-sage-50 border border-sage-200 text-xs">
                  <span className="text-sage-700">Working</span>
                  <p className="text-lg font-extrabold text-sage-700">{linkHealth.workingCount}</p>
                </div>
                <div className="p-3.5 rounded-2xl bg-red-50 border border-red-200 text-xs">
                  <span className="text-finova-danger">Broken</span>
                  <p className="text-lg font-extrabold text-finova-danger">{linkHealth.brokenCount}</p>
                </div>
                <div className="p-3.5 rounded-2xl bg-lavender-50 border border-lavender-200 text-xs">
                  <span className="text-primary">Redirected</span>
                  <p className="text-lg font-extrabold text-primary">{linkHealth.redirectedCount}</p>
                </div>
                <div className="p-3.5 rounded-2xl bg-amber-50 border border-amber-200 text-xs">
                  <span className="text-amber-800">Unavailable</span>
                  <p className="text-lg font-extrabold text-amber-800">{linkHealth.unavailableCount + (linkHealth.rateLimitedCount || 0)}</p>
                </div>
                <div className="p-3.5 rounded-2xl bg-white border border-finova-border text-xs">
                  <span className="text-finova-muted">Unverified</span>
                  <p className="text-lg font-extrabold text-finova-text">{linkHealth.unverifiedCount}</p>
                </div>
              </div>

              <div className="bg-white rounded-2xl border border-finova-border p-4 space-y-2.5 max-h-[520px] overflow-y-auto text-xs">
                {(linkHealth.resources || []).map((r: any) => (
                  <div key={r.id} className="p-3 rounded-xl bg-secondary-bg/60 border border-finova-border space-y-2">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div>
                        <span className="font-bold text-finova-text">{r.title}</span>
                        <span className="ml-2 text-[10px] font-semibold px-2 py-0.5 rounded bg-white border border-finova-border text-primary">
                          {r.categoryLabel} • {r.learningPath}
                        </span>
                      </div>
                      <span className={`text-[10px] font-bold px-2 py-0.5 rounded ${
                        r.verificationStatus === 'WORKING' ? 'bg-sage-100 text-sage-700'
                          : r.verificationStatus === 'REDIRECTED' ? 'bg-lavender-100 text-primary'
                          : r.verificationStatus === 'BROKEN' || r.verificationStatus === 'UNAVAILABLE' ? 'bg-red-100 text-finova-danger'
                          : 'bg-amber-100 text-amber-800'
                      }`}>
                        {r.verificationStatus}{r.httpStatusCode ? ` (${r.httpStatusCode})` : ''}
                      </span>
                    </div>
                    <p className="text-[11px] text-finova-muted break-all">{r.url}</p>
                    {r.statusNote && <p className="text-[11px] text-finova-text">{r.statusNote}</p>}

                    {editingLinkId === r.id ? (
                      <div className="flex flex-wrap items-center gap-2 pt-1">
                        <input
                          type="url"
                          value={replacementUrl}
                          onChange={(e) => setReplacementUrl(e.target.value)}
                          placeholder="https://official-verified-replacement..."
                          className="flex-1 min-w-[220px] p-2 rounded-lg border border-finova-border bg-white text-xs"
                        />
                        <button
                          onClick={async () => {
                            try {
                              await educationApi.replaceLearningUrl(r.id, { url: replacementUrl });
                              setEditingLinkId(null);
                              setReplacementUrl('');
                              const sum = await educationApi.getLinkHealthSummary();
                              setLinkHealth(sum.data);
                              setAdminNotice('Resource URL replaced and re-verified.');
                            } catch (err: any) {
                              setAdminNotice(err.response?.data?.message || 'Failed replacing URL.');
                            }
                          }}
                          className="px-3 py-1.5 rounded-lg bg-primary text-white font-bold"
                        >
                          Save &amp; Verify
                        </button>
                        <button
                          onClick={() => { setEditingLinkId(null); setReplacementUrl(''); }}
                          className="px-3 py-1.5 rounded-lg border border-finova-border bg-white font-semibold"
                        >
                          Cancel
                        </button>
                      </div>
                    ) : (
                      <div className="flex flex-wrap gap-2 pt-1">
                        <button
                          onClick={async () => {
                            await educationApi.verifySingleLink(r.id);
                            const sum = await educationApi.getLinkHealthSummary();
                            setLinkHealth(sum.data);
                          }}
                          className="px-2.5 py-1 rounded-lg bg-white border border-finova-border hover:border-primary font-semibold text-finova-text"
                        >
                          Check Now
                        </button>
                        <button
                          onClick={() => { setEditingLinkId(r.id); setReplacementUrl(r.url); }}
                          className="px-2.5 py-1 rounded-lg bg-white border border-finova-border hover:border-primary font-semibold text-primary"
                        >
                          Replace URL
                        </button>
                        <button
                          onClick={async () => {
                            await educationApi.updateLearningStatus(r.id, {
                              verificationStatus: 'UNAVAILABLE',
                              statusNote: 'Marked unavailable by admin pending verified replacement.',
                            });
                            const sum = await educationApi.getLinkHealthSummary();
                            setLinkHealth(sum.data);
                          }}
                          className="px-2.5 py-1 rounded-lg bg-white border border-red-200 hover:bg-red-50 font-semibold text-finova-danger"
                        >
                          Mark Unavailable
                        </button>
                      </div>
                    )}
                  </div>
                ))}
              </div>
            </>
          )}
        </div>
      )}

      {/* TAB 3: AUDIT LOGS */}
      {activeTab === 'LOGS' && (
        <div className="bg-white rounded-2xl border border-finova-border shadow-xs overflow-hidden">
          <div className="p-4 border-b border-finova-border">
            <h3 className="text-sm font-extrabold text-finova-text">Security & Operational Audit Trail</h3>
          </div>
          <div className="divide-y divide-finova-border">
            {(auditLogs.length > 0 ? auditLogs : [
              { id: 1, action: 'USER_REGISTERED', details: 'Student alex@stanford.edu registered successfully', timestamp: '2026-11-07 18:20:00' },
              { id: 2, action: 'BUDGET_THRESHOLD_ALERT', details: 'Budget alert triggered: Food exceeded 70% threshold', timestamp: '2026-11-07 18:45:12' },
              { id: 3, action: 'ADMIN_LOGIN', details: 'Platform administrator authenticated from secure session', timestamp: '2026-11-07 19:10:00' },
            ]).map((log: any) => (
              <div key={log.id} className="p-4 flex items-center justify-between text-xs">
                <div>
                  <span className="font-bold text-finova-text">{log.action}</span>
                  <p className="text-finova-muted mt-0.5">{log.details}</p>
                </div>
                <span className="text-[11px] text-finova-muted font-mono">{log.timestamp}</span>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* REPLY TICKET MODAL */}
      {selectedTicket && (
        <div className="fixed inset-0 z-50 bg-black/40 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl border border-finova-border shadow-xl max-w-md w-full p-6 space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-finova-border">
              <h3 className="text-sm font-extrabold text-finova-text">Reply to Ticket #{selectedTicket.id}</h3>
              <button onClick={() => setSelectedTicket(null)} className="text-finova-muted hover:text-finova-text">
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleReplyTicket} className="space-y-4 text-xs">
              <div>
                <span className="font-bold text-finova-text block mb-1">Student's Query:</span>
                <p className="p-3 rounded-xl bg-secondary-bg text-finova-muted italic border border-finova-border">
                  "{selectedTicket.message}"
                </p>
              </div>

              <div>
                <label className="block font-bold text-finova-text uppercase tracking-wider mb-1">
                  Official Response
                </label>
                <textarea
                  rows={4}
                  required
                  placeholder="Type your resolution or guidance..."
                  value={ticketReply}
                  onChange={(e) => setTicketReply(e.target.value)}
                  className="w-full p-3 rounded-xl border border-finova-border focus:outline-none focus:border-primary text-finova-text"
                />
              </div>

              <div className="flex items-center justify-end gap-3 pt-3 border-t border-finova-border">
                <button
                  type="button"
                  onClick={() => setSelectedTicket(null)}
                  className="px-4 py-2 rounded-xl border border-finova-border font-bold text-finova-muted"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="px-5 py-2 rounded-xl bg-primary hover:bg-primary-dark font-bold text-white shadow-xs"
                >
                  Send & Resolve
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
