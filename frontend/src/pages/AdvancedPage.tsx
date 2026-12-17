import React, { useState, useEffect } from 'react';
import {
  Users2,
  Calendar as CalendarIcon,
  Award,
  BookOpen,
  LineChart as LineChartIcon,
  Plus,
  X,
  Smile,
  Frown,
  Meh,
  Flame,
  ChevronLeft,
  ChevronRight,
  Trash2,
  Edit2,
  TrendingUp
} from 'lucide-react';
import { featuresApi, getApiErrorMessage } from '../services/api';
import { ExpenseSplit, FinancialJournal, ChallengeParticipant, SentimentType, SplitType } from '../types';
import { formatCurrency, formatDate } from '../utils/formatters';

export const AdvancedPage: React.FC = () => {
  const [activeTab, setActiveTab] = useState<'SPLITS' | 'CALENDAR' | 'CHALLENGES' | 'JOURNAL' | 'PREDICTOR'>('SPLITS');
  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  // --- 1. BILL SPLITTER STATE ---
  const [splits, setSplits] = useState<ExpenseSplit[]>([]);
  const [isSplitModalOpen, setIsSplitModalOpen] = useState(false);
  const [splitTitle, setSplitTitle] = useState('');
  const [splitAmount, setSplitAmount] = useState('');
  const [splitType, setSplitType] = useState<SplitType>('EQUAL');
  const [membersInput, setMembersInput] = useState('Rahul, Priya');
  const [customSharesInput, setCustomSharesInput] = useState('Rahul:1500, Priya:1500');

  // --- 2. CALENDAR STATE ---
  const [calMonth, setCalMonth] = useState(new Date().getMonth() + 1);
  const [calYear, setCalYear] = useState(new Date().getFullYear());
  const [calData, setCalData] = useState<{ events?: any[]; totalEvents?: number }>({ events: [] });

  // --- 3. CHALLENGES STATE ---
  const [challenges, setChallenges] = useState<ChallengeParticipant[]>([]);
  const [availableChallenges, setAvailableChallenges] = useState<any[]>([]);
  const [isChallengeModalOpen, setIsChallengeModalOpen] = useState(false);
  const [challengeForm, setChallengeForm] = useState({
    title: '',
    description: '',
    targetSavings: '3000',
    durationDays: '30',
    badgeName: 'Sprint Achiever',
    category: 'SAVINGS',
  });
  const [progressAmounts, setProgressAmounts] = useState<Record<number, string>>({});

  // --- 4. JOURNAL STATE ---
  const [journals, setJournals] = useState<FinancialJournal[]>([]);
  const [isJournalModalOpen, setIsJournalModalOpen] = useState(false);
  const [editingJournal, setEditingJournal] = useState<FinancialJournal | null>(null);
  const [journalForm, setJournalForm] = useState({
    title: '',
    notes: '',
    sentiment: 'PROUD' as SentimentType,
    entryDate: new Date().toISOString().split('T')[0],
    category: 'GENERAL',
  });

  // --- 5. PREDICTOR STATE ---
  const [predictorData, setPredictorData] = useState<any>(null);

  const loadTabData = async () => {
    setErrorMsg(null);
    try {
      if (activeTab === 'SPLITS') {
        const res = await featuresApi.getSplits();
        setSplits(Array.isArray(res.data) ? res.data : []);
      } else if (activeTab === 'CALENDAR') {
        const res = await featuresApi.getCalendar(calMonth, calYear);
        setCalData(res.data || { events: [] });
      } else if (activeTab === 'CHALLENGES') {
        const [myRes, availRes] = await Promise.all([
          featuresApi.getChallenges(),
          featuresApi.getAvailableChallenges(),
        ]);
        setChallenges(Array.isArray(myRes.data) ? myRes.data : []);
        setAvailableChallenges(Array.isArray(availRes.data) ? availRes.data : []);
      } else if (activeTab === 'JOURNAL') {
        const res = await featuresApi.getJournal();
        setJournals(Array.isArray(res.data) ? res.data : []);
      } else if (activeTab === 'PREDICTOR') {
        const res = await featuresApi.getPredictor();
        setPredictorData(res.data);
      }
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err, 'Failed to load data from server.'));
    }
  };

  useEffect(() => {
    loadTabData();
  }, [activeTab, calMonth, calYear]);

  // --- SPLITS HANDLERS ---
  const handleCreateSplit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (submitting) return;
    setErrorMsg(null);
    const total = parseFloat(splitAmount);
    if (!Number.isFinite(total) || total <= 0) {
      setErrorMsg('Total amount must be greater than zero.');
      return;
    }

    let members: { name: string; customAmount?: number }[] = [];
    if (splitType === 'EXACT') {
      const pairs = customSharesInput
        .split(',')
        .map((chunk) => chunk.trim())
        .filter(Boolean);
      members = pairs.map((pair) => {
        const [rawName, rawAmt] = pair.split(':').map((s) => s.trim());
        return {
          name: rawName || 'Member',
          customAmount: parseFloat(rawAmt || '0'),
        };
      });
    } else {
      const names = membersInput
        .split(',')
        .map((n) => n.trim())
        .filter(Boolean);
      members = names.map((name) => ({ name }));
    }

    if (members.length === 0) {
      setErrorMsg('Please enter at least one participant.');
      return;
    }

    setSubmitting(true);
    try {
      const res = await featuresApi.createSplit({
        title: splitTitle.trim(),
        totalAmount: total,
        splitType,
        members,
      });
      setSplits((prev) => [res.data, ...prev]);
      setSuccessMsg('Expense split saved to database.');
      setIsSplitModalOpen(false);
      setSplitTitle('');
      setSplitAmount('');
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err, 'Failed to create expense split.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleMarkPaid = async (splitId: number, memberId: number) => {
    setErrorMsg(null);
    try {
      const res = await featuresApi.markMemberPaid(splitId, memberId);
      setSplits((prev) => prev.map((s) => (s.id === splitId ? res.data : s)));
      setSuccessMsg('Participant payment updated in database.');
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err, 'Failed to mark participant payment.'));
    }
  };

  const handleSettleSplit = async (splitId: number) => {
    setErrorMsg(null);
    try {
      const res = await featuresApi.settleSplit(splitId);
      setSplits((prev) => prev.map((s) => (s.id === splitId ? res.data : s)));
      setSuccessMsg('Split marked settled in database.');
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err, 'Failed to settle split.'));
    }
  };

  const handleDeleteSplit = async (splitId: number) => {
    if (!window.confirm('Delete this expense split record?')) return;
    setErrorMsg(null);
    try {
      await featuresApi.deleteSplit(splitId);
      setSplits((prev) => prev.filter((s) => s.id !== splitId));
      setSuccessMsg('Expense split deleted from database.');
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err, 'Failed to delete expense split.'));
    }
  };

  // --- JOURNAL HANDLERS ---
  const handleOpenAddJournal = () => {
    setEditingJournal(null);
    setErrorMsg(null);
    setJournalForm({
      title: '',
      notes: '',
      sentiment: 'PROUD',
      entryDate: new Date().toISOString().split('T')[0],
      category: 'GENERAL',
    });
    setIsJournalModalOpen(true);
  };

  const handleOpenEditJournal = (entry: FinancialJournal) => {
    setEditingJournal(entry);
    setErrorMsg(null);
    setJournalForm({
      title: entry.title,
      notes: entry.notes || entry.reflectionText || '',
      sentiment: entry.sentiment || 'NEUTRAL',
      entryDate: entry.entryDate || new Date().toISOString().split('T')[0],
      category: entry.category || 'GENERAL',
    });
    setIsJournalModalOpen(true);
  };

  const handleSaveJournal = async (e: React.FormEvent) => {
    e.preventDefault();
    if (submitting) return;
    setSubmitting(true);
    setErrorMsg(null);
    try {
      const payload = {
        title: journalForm.title.trim(),
        notes: journalForm.notes.trim(),
        sentiment: journalForm.sentiment,
        entryDate: journalForm.entryDate,
        category: journalForm.category,
      };
      if (editingJournal) {
        const res = await featuresApi.updateJournal(editingJournal.id, payload);
        setJournals((prev) => prev.map((j) => (j.id === editingJournal.id ? res.data : j)));
        setSuccessMsg('Journal entry updated in database.');
      } else {
        const res = await featuresApi.createJournal(payload);
        setJournals((prev) => [res.data, ...prev]);
        setSuccessMsg('Journal entry saved to database.');
      }
      setIsJournalModalOpen(false);
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err, 'Failed to save journal entry.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleDeleteJournal = async (id: number) => {
    if (!window.confirm('Delete this journal entry?')) return;
    setErrorMsg(null);
    try {
      await featuresApi.deleteJournal(id);
      setJournals((prev) => prev.filter((j) => j.id !== id));
      setSuccessMsg('Journal entry deleted.');
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err, 'Failed to delete journal entry.'));
    }
  };

  // --- CHALLENGES HANDLERS ---
  const handleCreateChallenge = async (e: React.FormEvent) => {
    e.preventDefault();
    if (submitting) return;
    setSubmitting(true);
    setErrorMsg(null);
    try {
      const res = await featuresApi.createChallenge({
        title: challengeForm.title.trim(),
        description: challengeForm.description.trim(),
        targetSavings: parseFloat(challengeForm.targetSavings),
        durationDays: Number(challengeForm.durationDays),
        badgeName: challengeForm.badgeName.trim() || 'Sprint Achiever',
        category: challengeForm.category,
      });
      setChallenges((prev) => [res.data, ...prev]);
      const availRes = await featuresApi.getAvailableChallenges();
      setAvailableChallenges(Array.isArray(availRes.data) ? availRes.data : []);
      setSuccessMsg('Challenge created and joined in database.');
      setIsChallengeModalOpen(false);
      setChallengeForm({
        title: '',
        description: '',
        targetSavings: '3000',
        durationDays: '30',
        badgeName: 'Sprint Achiever',
        category: 'SAVINGS',
      });
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err, 'Failed to create challenge.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleJoinChallenge = async (challengeId: number) => {
    setErrorMsg(null);
    try {
      const res = await featuresApi.joinChallenge(challengeId);
      setChallenges((prev) => {
        const exists = prev.some((c) => c.challengeId === challengeId);
        return exists ? prev : [res.data, ...prev];
      });
      setSuccessMsg('Joined challenge!');
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err, 'Failed to join challenge.'));
    }
  };

  const handleLogChallengeProgress = async (participantId: number) => {
    const raw = progressAmounts[participantId] || '250';
    const amt = parseFloat(raw);
    if (!Number.isFinite(amt) || amt <= 0) {
      setErrorMsg('Enter a positive savings amount to log.');
      return;
    }
    setErrorMsg(null);
    try {
      const res = await featuresApi.logChallengeProgress(participantId, amt);
      setChallenges((prev) => prev.map((c) => (c.id === participantId ? res.data : c)));
      setSuccessMsg(`Logged ₹${amt} challenge progress.`);
    } catch (err) {
      setErrorMsg(getApiErrorMessage(err, 'Failed to update challenge progress.'));
    }
  };

  const getSentimentIcon = (sentiment: SentimentType) => {
    switch (sentiment) {
      case 'PROUD':
        return <Smile className="w-4 h-4 text-sage-700" />;
      case 'MOTIVATED':
        return <Flame className="w-4 h-4 text-primary" />;
      case 'REGRETFUL':
        return <Frown className="w-4 h-4 text-finova-danger" />;
      default:
        return <Meh className="w-4 h-4 text-finova-warning" />;
    }
  };

  const daysInCalMonth = new Date(calYear, calMonth, 0).getDate();
  const joinedChallengeIds = new Set(challenges.map((c) => c.challengeId));

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      {errorMsg && !isSplitModalOpen && !isJournalModalOpen && !isChallengeModalOpen && (
        <div className="p-3.5 rounded-xl bg-red-50 border border-red-200 text-xs font-semibold text-finova-danger">
          {errorMsg}
        </div>
      )}
      {successMsg && (
        <div className="p-3.5 rounded-xl bg-sage-50 border border-sage-200 text-xs font-semibold text-sage-800">
          {successMsg}
        </div>
      )}

      {/* HEADER & TAB BUTTONS */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-extrabold text-finova-text">Advanced Financial Suite</h1>
          <p className="text-xs text-finova-muted mt-0.5">
            Bill splitting, monthly calendar events, savings challenges, and emotional spending journals.
          </p>
        </div>

        <div className="flex items-center gap-1.5 p-1 bg-white border border-finova-border rounded-xl shadow-xs overflow-x-auto">
          {[
            { id: 'SPLITS', label: 'Bill Splitter', icon: <Users2 className="w-3.5 h-3.5" /> },
            { id: 'JOURNAL', label: 'Money Journal', icon: <BookOpen className="w-3.5 h-3.5" /> },
            { id: 'CHALLENGES', label: 'Savings Challenges', icon: <Award className="w-3.5 h-3.5" /> },
            { id: 'CALENDAR', label: 'Financial Calendar', icon: <CalendarIcon className="w-3.5 h-3.5" /> },
            { id: 'PREDICTOR', label: 'Expense Predictor', icon: <LineChartIcon className="w-3.5 h-3.5" /> },
          ].map((tab) => (
            <button
              key={tab.id}
              onClick={() => {
                setSuccessMsg(null);
                setActiveTab(tab.id as any);
              }}
              className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-bold whitespace-nowrap transition-all ${
                activeTab === tab.id
                  ? 'bg-lavender-100 text-primary-dark shadow-xs'
                  : 'text-finova-muted hover:text-finova-text'
              }`}
            >
              {tab.icon}
              <span>{tab.label}</span>
            </button>
          ))}
        </div>
      </div>

      {/* 1. ROOMMATE BILL SPLITTER TAB */}
      {activeTab === 'SPLITS' && (
        <div className="space-y-6">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-extrabold text-finova-text">Shared Expense Splits ({splits.length})</h2>
            <button
              onClick={() => {
                setErrorMsg(null);
                setIsSplitModalOpen(true);
              }}
              className="inline-flex items-center gap-1.5 bg-primary text-white text-xs font-bold px-4 py-2 rounded-xl hover:bg-primary-dark"
            >
              <Plus className="w-4 h-4" />
              <span>Create New Split</span>
            </button>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {splits.length === 0 ? (
              <div className="col-span-full p-12 rounded-2xl bg-white border border-finova-border text-center">
                <Users2 className="w-10 h-10 text-primary mx-auto mb-3 opacity-60" />
                <h3 className="text-base font-bold text-finova-text">No Split Expenses Recorded</h3>
                <p className="text-xs text-finova-muted mt-1">
                  Split apartment WiFi, groceries, weekend trips, or group dinners with roommates.
                </p>
              </div>
            ) : (
              splits.map((s) => (
                <div key={s.id} className="p-6 rounded-2xl bg-white border border-finova-border shadow-xs flex flex-col justify-between">
                  <div>
                    <div className="flex items-start justify-between gap-2 mb-2">
                      <h3 className="text-sm font-extrabold text-finova-text">{s.title}</h3>
                      <div className="flex items-center gap-1.5">
                        <span
                          className={`px-2 py-0.5 rounded-md text-[10px] font-bold border ${
                            s.isSettled ? 'bg-sage-100 text-sage-800 border-sage-200' : 'bg-lavender-50 text-primary-dark border-lavender-200'
                          }`}
                        >
                          {s.isSettled ? 'Fully Settled' : 'Pending'}
                        </span>
                        <button
                          onClick={() => handleDeleteSplit(s.id)}
                          title="Delete split"
                          className="p-1 rounded-lg text-finova-muted hover:text-finova-danger hover:bg-red-50"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    </div>

                    <div className="text-xl font-black text-finova-text my-2">
                      {formatCurrency(s.totalAmount)}
                    </div>

                    <div className="mt-4 pt-3 border-t border-finova-border space-y-2">
                      <span className="text-[10px] uppercase font-bold text-finova-muted block">Members Breakdown ({s.splitType}):</span>
                      {s.members?.map((m) => (
                        <div key={m.id} className="flex items-center justify-between text-xs py-1">
                          <span className="font-semibold text-finova-text">{m.name || m.memberName}</span>
                          <div className="flex items-center gap-2">
                            <span className="font-bold text-finova-muted">
                              {formatCurrency(m.owedAmount ?? m.allocatedAmount ?? 0)}
                            </span>
                            {m.isPaid ?? m.hasPaid ? (
                              <span className="px-2 py-0.5 rounded-md bg-sage-50 text-sage-800 text-[10px] font-bold">
                                Paid
                              </span>
                            ) : (
                              <button
                                onClick={() => handleMarkPaid(s.id, m.id)}
                                className="px-2 py-0.5 rounded-md bg-secondary-bg hover:bg-sage-100 text-finova-muted hover:text-sage-800 text-[10px] font-bold border border-finova-border"
                              >
                                Mark Paid
                              </button>
                            )}
                          </div>
                        </div>
                      ))}
                    </div>
                  </div>

                  {!s.isSettled && (
                    <button
                      onClick={() => handleSettleSplit(s.id)}
                      className="mt-4 w-full py-2 rounded-xl bg-sage-50 hover:bg-sage-100 text-sage-800 border border-sage-200 font-bold text-xs transition-colors"
                    >
                      Settle All & Close
                    </button>
                  )}
                </div>
              ))
            )}
          </div>
        </div>
      )}

      {/* 2. FINANCIAL JOURNAL TAB */}
      {activeTab === 'JOURNAL' && (
        <div className="space-y-6">
          <div className="flex items-center justify-between">
            <div>
              <h2 className="text-base font-extrabold text-finova-text">Daily Money Reflection Journal ({journals.length})</h2>
              <p className="text-xs text-finova-muted mt-0.5">
                Understand the psychology behind your spending. Track emotional triggers and financial pride.
              </p>
            </div>
            <button
              onClick={handleOpenAddJournal}
              className="inline-flex items-center gap-1.5 bg-primary text-white text-xs font-bold px-4 py-2 rounded-xl hover:bg-primary-dark"
            >
              <Plus className="w-4 h-4" />
              <span>New Journal Entry</span>
            </button>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {journals.length === 0 ? (
              <div className="col-span-full p-12 rounded-2xl bg-white border border-finova-border text-center">
                <BookOpen className="w-10 h-10 text-primary mx-auto mb-3 opacity-60" />
                <h3 className="text-base font-bold text-finova-text">No Journal Entries Yet</h3>
                <p className="text-xs text-finova-muted mt-1">
                  Start logging your daily thoughts to curb impulse buying and build mindfulness.
                </p>
              </div>
            ) : (
              journals.map((j) => (
                <div key={j.id} className="p-5 rounded-2xl bg-white border border-finova-border shadow-xs space-y-2">
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex items-center gap-2 min-w-0">
                      {getSentimentIcon(j.sentiment)}
                      <span className="font-extrabold text-xs text-finova-text truncate">{j.title}</span>
                    </div>
                    <div className="flex items-center gap-1.5 flex-shrink-0">
                      <span className="text-[10px] text-finova-muted font-medium">{formatDate(j.entryDate)}</span>
                      <button
                        onClick={() => handleOpenEditJournal(j)}
                        title="Edit entry"
                        className="p-1 rounded-lg hover:bg-secondary-bg text-finova-muted hover:text-finova-text"
                      >
                        <Edit2 className="w-3.5 h-3.5" />
                      </button>
                      <button
                        onClick={() => handleDeleteJournal(j.id)}
                        title="Delete entry"
                        className="p-1 rounded-lg hover:bg-red-50 text-finova-muted hover:text-finova-danger"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </div>
                  <p className="text-xs text-finova-muted leading-relaxed whitespace-pre-wrap">{j.notes || j.reflectionText}</p>
                </div>
              ))
            )}
          </div>
        </div>
      )}

      {/* 3. SAVINGS CHALLENGES TAB */}
      {activeTab === 'CHALLENGES' && (
        <div className="space-y-6">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="text-base font-extrabold text-finova-text">My Active &amp; Completed Challenges ({challenges.length})</h2>
              <p className="text-xs text-finova-muted mt-0.5">
                Every rupee logged here persists to your account in MySQL.
              </p>
            </div>
            <button
              onClick={() => {
                setErrorMsg(null);
                setIsChallengeModalOpen(true);
              }}
              className="inline-flex items-center gap-1.5 bg-primary text-white text-xs font-bold px-4 py-2 rounded-xl hover:bg-primary-dark"
            >
              <Plus className="w-4 h-4" />
              <span>Create Custom Challenge</span>
            </button>
          </div>

          {challenges.length === 0 ? (
            <div className="p-10 rounded-2xl bg-white border border-finova-border text-center">
              <Award className="w-10 h-10 text-primary mx-auto mb-3 opacity-60" />
              <h3 className="text-base font-bold text-finova-text">No Joined Challenges Yet</h3>
              <p className="text-xs text-finova-muted mt-1">
                Join an available challenge below or create your own savings sprint.
              </p>
            </div>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
              {challenges.map((c) => {
                const pct = Math.min(100, Math.round(Number(c.progressPercentage || 0)));
                const isDone = c.status === 'COMPLETED' || pct >= 100;
                return (
                  <div key={c.id} className="p-6 rounded-2xl bg-white border border-finova-border shadow-xs flex flex-col justify-between">
                    <div>
                      <div className="flex items-center justify-between mb-2">
                        <span className="px-2.5 py-1 rounded-full bg-lavender-100 text-primary-dark text-[10px] font-extrabold">
                          {c.badgeName || 'Savings Sprint'}
                        </span>
                        <span className={`text-[11px] font-bold ${isDone ? 'text-sage-700' : 'text-primary'}`}>
                          {isDone ? 'COMPLETED' : 'IN PROGRESS'}
                        </span>
                      </div>

                      <h3 className="text-sm font-extrabold text-finova-text mt-2">{c.challengeTitle}</h3>
                      <p className="text-xs text-finova-muted mt-1 leading-relaxed">{c.challengeDescription}</p>

                      <div className="my-4">
                        <div className="flex items-center justify-between text-xs mb-1">
                          <span className="font-semibold text-finova-muted">
                            {formatCurrency(c.currentProgress)} / {formatCurrency(c.targetSavings)}
                          </span>
                          <span className="font-bold text-primary">{pct}%</span>
                        </div>
                        <div className="w-full h-2 rounded-full bg-secondary-bg overflow-hidden">
                          <div
                            className={`h-full rounded-full ${isDone ? 'bg-sage-600' : 'bg-primary'}`}
                            style={{ width: `${pct}%` }}
                          />
                        </div>
                        <span className="text-[10px] text-finova-muted mt-1 block">
                          Ends {formatDate(c.endDate)} ({c.durationDays} days)
                        </span>
                      </div>
                    </div>

                    {!isDone && (
                      <div className="flex items-center gap-2 pt-2 border-t border-finova-border">
                        <input
                          type="number"
                          min="1"
                          placeholder="₹250"
                          value={progressAmounts[c.id] ?? '250'}
                          onChange={(e) => setProgressAmounts((prev) => ({ ...prev, [c.id]: e.target.value }))}
                          className="w-24 px-2.5 py-2 rounded-xl border border-finova-border text-xs font-bold text-finova-text"
                        />
                        <button
                          onClick={() => handleLogChallengeProgress(c.id)}
                          className="flex-1 py-2 rounded-xl bg-primary hover:bg-primary-dark text-white text-xs font-bold transition-all shadow-xs"
                        >
                          Log Progress
                        </button>
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          )}

          {availableChallenges.length > 0 && (
            <div className="space-y-3 pt-4 border-t border-finova-border">
              <h3 className="text-sm font-extrabold text-finova-text">Available Challenges to Join</h3>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                {availableChallenges.map((avail) => {
                  const alreadyJoined = joinedChallengeIds.has(avail.id);
                  return (
                    <div key={avail.id} className="p-5 rounded-2xl bg-white border border-finova-border shadow-xs flex flex-col justify-between">
                      <div>
                        <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-secondary-bg text-primary">
                          {avail.category || 'SAVINGS'} • {avail.durationDays} days
                        </span>
                        <h4 className="text-sm font-bold text-finova-text mt-2">{avail.title}</h4>
                        <p className="text-xs text-finova-muted mt-1">{avail.description}</p>
                        <p className="text-xs font-extrabold text-sage-700 mt-2">
                          Target: {formatCurrency(avail.targetSavings)}
                        </p>
                      </div>
                      <button
                        disabled={alreadyJoined}
                        onClick={() => handleJoinChallenge(avail.id)}
                        className="mt-4 w-full py-2 rounded-xl bg-lavender-50 hover:bg-lavender-100 text-primary-dark border border-lavender-200 text-xs font-bold disabled:opacity-50"
                      >
                        {alreadyJoined ? 'Already Enrolled' : 'Join Challenge'}
                      </button>
                    </div>
                  );
                })}
              </div>
            </div>
          )}
        </div>
      )}

      {/* 4. FINANCIAL CALENDAR TAB */}
      {activeTab === 'CALENDAR' && (
        <div className="p-6 rounded-2xl bg-white border border-finova-border shadow-xs space-y-4">
          <div className="flex items-center justify-between pb-3 border-b border-finova-border">
            <h2 className="text-base font-extrabold text-finova-text">
              Monthly Financial Calendar ({new Date(calYear, calMonth - 1).toLocaleString('default', { month: 'long' })}{' '}
              {calYear})
            </h2>
            <div className="flex items-center gap-2">
              <button
                onClick={() => {
                  if (calMonth === 1) {
                    setCalMonth(12);
                    setCalYear((y) => y - 1);
                  } else {
                    setCalMonth((m) => m - 1);
                  }
                }}
                className="p-1.5 rounded-lg border border-finova-border hover:bg-secondary-bg"
              >
                <ChevronLeft className="w-4 h-4" />
              </button>
              <button
                onClick={() => {
                  if (calMonth === 12) {
                    setCalMonth(1);
                    setCalYear((y) => y + 1);
                  } else {
                    setCalMonth((m) => m + 1);
                  }
                }}
                className="p-1.5 rounded-lg border border-finova-border hover:bg-secondary-bg"
              >
                <ChevronRight className="w-4 h-4" />
              </button>
            </div>
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-4 md:grid-cols-7 gap-2">
            {Array.from({ length: daysInCalMonth }, (_, i) => i + 1).map((day) => {
              const isoDay = `${calYear}-${String(calMonth).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
              const dayEvents = (calData.events || []).filter((ev) => ev.date === isoDay);
              const isToday = isoDay === new Date().toISOString().split('T')[0];

              return (
                <div
                  key={day}
                  className={`min-h-[80px] p-2 rounded-xl border text-left flex flex-col justify-between transition-all ${
                    isToday ? 'border-primary bg-lavender-50/40' : 'border-finova-border bg-white'
                  }`}
                >
                  <span className="text-[11px] font-bold text-finova-text">{day}</span>
                  <div className="space-y-1">
                    {dayEvents.map((ev) => (
                      <span
                        key={ev.id}
                        title={`${ev.title}: ${formatCurrency(ev.amount)}`}
                        className="block px-1.5 py-0.5 rounded bg-lavender-100 text-primary-dark text-[9px] font-bold truncate"
                      >
                        {ev.title} ({formatCurrency(ev.amount)})
                      </span>
                    ))}
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* 5. FUTURE EXPENSE PREDICTOR TAB */}
      {activeTab === 'PREDICTOR' && (
        <div className="p-6 rounded-2xl bg-white border border-finova-border shadow-xs space-y-6">
          <div>
            <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-lavender-100 text-primary-dark text-xs font-bold mb-2">
              <LineChartIcon className="w-3.5 h-3.5 text-primary" />
              <span>Persisted Transaction &amp; Subscription Forecast</span>
            </div>
            <h2 className="text-lg font-extrabold text-finova-text">Next Month Expense Forecast</h2>
            <p className="text-xs text-finova-muted mt-1 max-w-2xl">
              {predictorData?.methodologyNote || 'Calculated directly from your saved monthly expenses and active subscriptions.'}
            </p>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
            <div className="p-5 rounded-2xl bg-secondary-bg border border-finova-border">
              <span className="text-[11px] font-bold text-finova-muted uppercase">Projected Spend</span>
              <p className="text-2xl font-black text-finova-danger mt-1">
                {formatCurrency(predictorData?.totalPredictedExpense || 0)}
              </p>
            </div>
            <div className="p-5 rounded-2xl bg-secondary-bg border border-finova-border">
              <span className="text-[11px] font-bold text-finova-muted uppercase">This Month Actual Spend</span>
              <p className="text-2xl font-black text-primary mt-1">
                {formatCurrency(predictorData?.currentMonthSpending || 0)}
              </p>
            </div>
            <div className="p-5 rounded-2xl bg-secondary-bg border border-finova-border">
              <span className="text-[11px] font-bold text-finova-muted uppercase">Projected Delta</span>
              <p className="text-2xl font-black text-sage-800 mt-1 flex items-center gap-1">
                <TrendingUp className="w-5 h-5" />
                {predictorData?.projectedIncreasePercentage ?? 0}%
              </p>
            </div>
          </div>

          {Array.isArray(predictorData?.categoryPredictions) && predictorData.categoryPredictions.length > 0 && (
            <div className="space-y-2">
              <h3 className="text-xs font-extrabold uppercase text-finova-muted">Category Forecasts</h3>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                {predictorData.categoryPredictions.map((cp: any) => (
                  <div key={cp.category} className="p-3.5 rounded-xl border border-finova-border bg-secondary-bg flex items-center justify-between text-xs">
                    <div>
                      <p className="font-bold text-finova-text">{cp.category}</p>
                      <p className="text-[11px] text-finova-muted">{cp.reason}</p>
                    </div>
                    <span className="font-black text-primary ml-3">{formatCurrency(cp.predictedAmount)}</span>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      )}

      {/* CREATE SPLIT MODAL */}
      {isSplitModalOpen && (
        <div className="fixed inset-0 z-50 bg-black/40 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl border border-finova-border shadow-xl max-w-md w-full p-6 space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-finova-border">
              <h3 className="text-base font-extrabold text-finova-text">New Shared Expense Split</h3>
              <button onClick={() => setIsSplitModalOpen(false)} className="text-finova-muted hover:text-finova-text">
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleCreateSplit} className="space-y-4 text-xs">
              {errorMsg && (
                <div className="p-3 rounded-xl bg-red-50 border border-red-200 text-xs font-semibold text-finova-danger">
                  {errorMsg}
                </div>
              )}
              <div>
                <label className="block font-bold text-finova-text uppercase tracking-wider mb-1">
                  Expense Title / Occasion
                </label>
                <input
                  type="text"
                  required
                  placeholder="e.g. Apartment WiFi, Goa Hotel Booking"
                  value={splitTitle}
                  onChange={(e) => setSplitTitle(e.target.value)}
                  className="w-full px-3.5 py-2.5 rounded-xl border border-finova-border focus:outline-none focus:border-primary text-finova-text"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block font-bold text-finova-text uppercase tracking-wider mb-1">
                    Total Bill (₹)
                  </label>
                  <input
                    type="number"
                    min="1"
                    step="0.01"
                    required
                    placeholder="3000"
                    value={splitAmount}
                    onChange={(e) => setSplitAmount(e.target.value)}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-finova-border focus:outline-none focus:border-primary text-finova-text font-bold"
                  />
                </div>
                <div>
                  <label className="block font-bold text-finova-text uppercase tracking-wider mb-1">
                    Split Method
                  </label>
                  <select
                    value={splitType}
                    onChange={(e) => setSplitType(e.target.value as SplitType)}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-finova-border bg-white text-finova-text"
                  >
                    <option value="EQUAL">Equal Split</option>
                    <option value="EXACT">Exact Custom Shares</option>
                  </select>
                </div>
              </div>

              {splitType === 'EQUAL' ? (
                <div>
                  <label className="block font-bold text-finova-text uppercase tracking-wider mb-1">
                    Participants (Comma-separated)
                  </label>
                  <input
                    type="text"
                    required
                    placeholder="Me, Rahul, Priya"
                    value={membersInput}
                    onChange={(e) => setMembersInput(e.target.value)}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-finova-border focus:outline-none focus:border-primary text-finova-text"
                  />
                </div>
              ) : (
                <div>
                  <label className="block font-bold text-finova-text uppercase tracking-wider mb-1">
                    Exact Shares (Name:Amount comma-separated)
                  </label>
                  <input
                    type="text"
                    required
                    placeholder="Rahul:1200, Priya:1800"
                    value={customSharesInput}
                    onChange={(e) => setCustomSharesInput(e.target.value)}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-finova-border focus:outline-none focus:border-primary text-finova-text"
                  />
                </div>
              )}

              <div className="flex items-center justify-end gap-3 pt-3 border-t border-finova-border">
                <button
                  type="button"
                  onClick={() => setIsSplitModalOpen(false)}
                  className="px-4 py-2 rounded-xl border border-finova-border font-bold text-finova-muted"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={submitting}
                  className="px-5 py-2 rounded-xl bg-primary hover:bg-primary-dark font-bold text-white shadow-xs disabled:opacity-50"
                >
                  {submitting ? 'Saving...' : 'Create Split'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* CREATE / EDIT JOURNAL ENTRY MODAL */}
      {isJournalModalOpen && (
        <div className="fixed inset-0 z-50 bg-black/40 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl border border-finova-border shadow-xl max-w-md w-full p-6 space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-finova-border">
              <h3 className="text-base font-extrabold text-finova-text">
                {editingJournal ? 'Edit Reflection Entry' : 'New Reflection Entry'}
              </h3>
              <button onClick={() => setIsJournalModalOpen(false)} className="text-finova-muted hover:text-finova-text">
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleSaveJournal} className="space-y-4 text-xs">
              {errorMsg && (
                <div className="p-3 rounded-xl bg-red-50 border border-red-200 text-xs font-semibold text-finova-danger">
                  {errorMsg}
                </div>
              )}
              <div>
                <label className="block font-bold text-finova-text uppercase tracking-wider mb-1">
                  Entry Title
                </label>
                <input
                  type="text"
                  required
                  placeholder="e.g. Resisted buying sneakers on sale!"
                  value={journalForm.title}
                  onChange={(e) => setJournalForm({ ...journalForm, title: e.target.value })}
                  className="w-full px-3.5 py-2.5 rounded-xl border border-finova-border focus:outline-none focus:border-primary text-finova-text"
                />
              </div>

              <div>
                <label className="block font-bold text-finova-text uppercase tracking-wider mb-1">
                  Entry Date
                </label>
                <input
                  type="date"
                  required
                  value={journalForm.entryDate}
                  onChange={(e) => setJournalForm({ ...journalForm, entryDate: e.target.value })}
                  className="w-full px-3.5 py-2.5 rounded-xl border border-finova-border focus:outline-none focus:border-primary text-finova-text"
                />
              </div>

              <div>
                <label className="block font-bold text-finova-text uppercase tracking-wider mb-1">
                  Sentiment
                </label>
                <div className="grid grid-cols-4 gap-2">
                  {(['PROUD', 'MOTIVATED', 'NEUTRAL', 'REGRETFUL'] as SentimentType[]).map((s) => (
                    <button
                      key={s}
                      type="button"
                      onClick={() => setJournalForm({ ...journalForm, sentiment: s })}
                      className={`p-2 rounded-xl border text-[11px] font-bold flex flex-col items-center gap-1 transition-all ${
                        journalForm.sentiment === s
                          ? 'border-primary bg-lavender-50 text-primary-dark'
                          : 'border-finova-border text-finova-muted hover:bg-secondary-bg'
                      }`}
                    >
                      {getSentimentIcon(s)}
                      <span>{s}</span>
                    </button>
                  ))}
                </div>
              </div>

              <div>
                <label className="block font-bold text-finova-text uppercase tracking-wider mb-1">
                  Reflection Notes
                </label>
                <textarea
                  rows={3}
                  required
                  placeholder="Write a few lines on what triggered today's decisions..."
                  value={journalForm.notes}
                  onChange={(e) => setJournalForm({ ...journalForm, notes: e.target.value })}
                  className="w-full px-3.5 py-2 rounded-xl border border-finova-border focus:outline-none focus:border-primary text-finova-text"
                />
              </div>

              <div className="flex items-center justify-end gap-3 pt-3 border-t border-finova-border">
                <button
                  type="button"
                  onClick={() => setIsJournalModalOpen(false)}
                  className="px-4 py-2 rounded-xl border border-finova-border font-bold text-finova-muted"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={submitting}
                  className="px-5 py-2 rounded-xl bg-primary hover:bg-primary-dark font-bold text-white shadow-xs disabled:opacity-50"
                >
                  {submitting ? 'Saving...' : editingJournal ? 'Update Entry' : 'Save Entry'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* CREATE CUSTOM CHALLENGE MODAL */}
      {isChallengeModalOpen && (
        <div className="fixed inset-0 z-50 bg-black/40 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl border border-finova-border shadow-xl max-w-md w-full p-6 space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-finova-border">
              <h3 className="text-base font-extrabold text-finova-text">Create Savings Challenge</h3>
              <button onClick={() => setIsChallengeModalOpen(false)} className="text-finova-muted hover:text-finova-text">
                <X className="w-4 h-4" />
              </button>
            </div>
            <form onSubmit={handleCreateChallenge} className="space-y-4 text-xs">
              {errorMsg && (
                <div className="p-3 rounded-xl bg-red-50 border border-red-200 text-xs font-semibold text-finova-danger">
                  {errorMsg}
                </div>
              )}
              <input
                type="text"
                required
                placeholder="Challenge title (e.g. No-Coffee 14-Day Sprint)"
                value={challengeForm.title}
                onChange={(e) => setChallengeForm({ ...challengeForm, title: e.target.value })}
                className="w-full px-3.5 py-2.5 rounded-xl border border-finova-border"
              />
              <textarea
                rows={2}
                required
                placeholder="Challenge description..."
                value={challengeForm.description}
                onChange={(e) => setChallengeForm({ ...challengeForm, description: e.target.value })}
                className="w-full px-3.5 py-2.5 rounded-xl border border-finova-border"
              />
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block font-bold text-finova-text mb-1">Target Savings (₹)</label>
                  <input
                    type="number"
                    min="1"
                    required
                    value={challengeForm.targetSavings}
                    onChange={(e) => setChallengeForm({ ...challengeForm, targetSavings: e.target.value })}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-finova-border font-bold"
                  />
                </div>
                <div>
                  <label className="block font-bold text-finova-text mb-1">Duration (Days)</label>
                  <input
                    type="number"
                    min="1"
                    required
                    value={challengeForm.durationDays}
                    onChange={(e) => setChallengeForm({ ...challengeForm, durationDays: e.target.value })}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-finova-border font-bold"
                  />
                </div>
              </div>
              <div className="flex justify-end gap-2 pt-3 border-t border-finova-border">
                <button
                  type="button"
                  onClick={() => setIsChallengeModalOpen(false)}
                  className="px-4 py-2 rounded-xl border border-finova-border font-bold text-finova-muted"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={submitting}
                  className="px-5 py-2 rounded-xl bg-primary text-white font-bold disabled:opacity-50"
                >
                  {submitting ? 'Creating...' : 'Create & Join'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
