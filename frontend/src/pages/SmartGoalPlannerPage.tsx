import React, { useEffect, useState } from 'react';
import { Target, Bell, Plus, Calendar } from 'lucide-react';
import {
  ResponsiveContainer,
  BarChart,
  Bar,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  Legend,
} from 'recharts';
import { intelligenceApi, savingsApi, getApiErrorMessage } from '../services/api';
import { formatCurrency } from '../utils/formatters';

export const SmartGoalPlannerPage: React.FC = () => {
  const [plan, setPlan] = useState<any | null>(null);
  const [name, setName] = useState('');
  const [targetAmount, setTargetAmount] = useState('');
  const [currentAmount, setCurrentAmount] = useState('0');
  const [targetDate, setTargetDate] = useState(
    new Date(Date.now() + 180 * 24 * 60 * 60 * 1000).toISOString().split('T')[0]
  );
  const [saving, setSaving] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadPlan = async () => {
    setError(null);
    try {
      const res = await intelligenceApi.getGoalPlan();
      setPlan(res.data);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Unable to load smart goal plan.'));
    }
  };

  useEffect(() => {
    loadPlan();
  }, []);

  const handleCreateGoal = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim() || !targetAmount) return;
    setSaving(true);
    setNotice(null);
    setError(null);
    try {
      await savingsApi.create({
        name: name.trim(),
        targetAmount: Number(targetAmount),
        currentAmount: Number(currentAmount || 0),
        targetDate,
        category: 'SMART_PLAN',
      });
      setName('');
      setTargetAmount('');
      setCurrentAmount('0');
      setNotice('Smart savings goal created and monthly savings target calculated.');
      await loadPlan();
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to create savings goal.'));
    } finally {
      setSaving(false);
    }
  };

  const handleSendReminders = async () => {
    setError(null);
    try {
      const res = await intelligenceApi.triggerGoalReminders();
      setNotice(`Dispatched ${res.data.remindersSent} goal reminder(s) to Notifications.`);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to send goal reminders.'));
    }
  };

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
            Module C • Feature 10
          </span>
          <h1 className="text-2xl font-extrabold text-finova-text mt-2">Smart Financial Goal Planner</h1>
          <p className="text-xs text-finova-muted mt-1">
            Set target amounts and deadlines, compute exact monthly & daily savings required, visualize goal completion charts, and trigger smart reminders.
          </p>
        </div>
        <button
          onClick={handleSendReminders}
          className="inline-flex items-center gap-2 px-5 py-2.5 rounded-2xl bg-lavender-50 hover:bg-lavender-100 border border-lavender-200 text-primary text-xs font-bold"
        >
          <Bell className="w-4 h-4" />
          <span>Send Goal Reminders</span>
        </button>
      </div>

      {error && (
        <div className="p-3.5 rounded-2xl bg-red-50 border border-red-200 text-xs text-finova-danger font-medium">
          {error}
        </div>
      )}

      {notice && (
        <div className="p-3.5 rounded-2xl bg-sage-50 border border-sage-200 text-xs text-sage-700 font-medium">
          {notice}
        </div>
      )}

      {plan && (
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <div className="bg-white rounded-3xl p-5 border border-finova-border shadow-sm">
            <p className="text-xs text-finova-muted">Total Target Across Goals</p>
            <p className="text-2xl font-extrabold text-finova-text mt-1">{formatCurrency(plan.totalTargetAmount)}</p>
          </div>
          <div className="bg-white rounded-3xl p-5 border border-finova-border shadow-sm">
            <p className="text-xs text-finova-muted">Total Saved So Far</p>
            <p className="text-2xl font-extrabold text-finova-success mt-1">{formatCurrency(plan.totalSavedAmount)}</p>
          </div>
          <div className="bg-white rounded-3xl p-5 border border-finova-border shadow-sm">
            <p className="text-xs text-finova-muted">Required Monthly Savings</p>
            <p className="text-2xl font-extrabold text-primary mt-1">{formatCurrency(plan.totalMonthlyRequired)} / mo</p>
          </div>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <form onSubmit={handleCreateGoal} className="lg:col-span-4 bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-4">
          <h2 className="text-sm font-bold text-finova-text flex items-center gap-2">
            <Plus className="w-4 h-4 text-primary" /> New Smart Savings Goal
          </h2>
          <div>
            <label className="block text-xs font-semibold text-finova-text mb-1">Goal Name</label>
            <input
              type="text"
              required
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="e.g. 6-Month Emergency Fund"
              className="w-full rounded-2xl border border-finova-border bg-secondary-bg px-3.5 py-2.5 text-xs"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-finova-text mb-1">Target Amount (₹)</label>
            <input
              type="number"
              required
              min={1}
              value={targetAmount}
              onChange={(e) => setTargetAmount(e.target.value)}
              placeholder="50000"
              className="w-full rounded-2xl border border-finova-border bg-secondary-bg px-3.5 py-2.5 text-xs"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-finova-text mb-1">Initial Saved (₹)</label>
            <input
              type="number"
              min={0}
              value={currentAmount}
              onChange={(e) => setCurrentAmount(e.target.value)}
              className="w-full rounded-2xl border border-finova-border bg-secondary-bg px-3.5 py-2.5 text-xs"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-finova-text mb-1">Target Deadline</label>
            <input
              type="date"
              required
              value={targetDate}
              onChange={(e) => setTargetDate(e.target.value)}
              className="w-full rounded-2xl border border-finova-border bg-secondary-bg px-3.5 py-2.5 text-xs"
            />
          </div>
          <button
            type="submit"
            disabled={saving}
            className="w-full py-3 rounded-2xl bg-primary hover:bg-primary-dark text-white text-xs font-bold shadow-sm"
          >
            {saving ? 'Creating Goal...' : 'Add Smart Goal'}
          </button>
        </form>

        <div className="lg:col-span-8 space-y-6">
          {plan?.goals?.length > 0 && (
            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm">
              <h3 className="text-sm font-bold text-finova-text mb-3">Goal Progress Comparison</h3>
              <div className="h-56 w-full">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={plan.goals}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#EEEEF2" />
                    <XAxis dataKey="name" tick={{ fontSize: 10, fill: '#858392' }} />
                    <YAxis tick={{ fontSize: 10, fill: '#858392' }} />
                    <Tooltip />
                    <Legend />
                    <Bar dataKey="currentAmount" name="Saved (₹)" fill="#65A982" radius={[6, 6, 0, 0]} />
                    <Bar dataKey="remainingAmount" name="Remaining (₹)" fill="#E3DCFE" radius={[6, 6, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </div>
          )}

          <div className="space-y-3">
            {(plan?.goals || []).map((g: any) => (
              <div key={g.id} className="bg-white rounded-3xl p-5 border border-finova-border shadow-sm space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <Target className="w-4 h-4 text-primary" />
                    <h3 className="text-sm font-bold text-finova-text">{g.name}</h3>
                  </div>
                  <span className="text-xs font-bold text-primary">{g.completionPct}% funded</span>
                </div>
                <div className="w-full h-2.5 rounded-full bg-secondary-bg overflow-hidden">
                  <div className="h-full bg-primary" style={{ width: `${Math.min(100, g.completionPct)}%` }} />
                </div>
                <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
                  <div>
                    <span className="text-finova-muted">Saved / Target</span>
                    <p className="font-bold text-finova-text">{formatCurrency(g.currentAmount)} / {formatCurrency(g.targetAmount)}</p>
                  </div>
                  <div>
                    <span className="text-finova-muted">Monthly Needed</span>
                    <p className="font-bold text-primary">{formatCurrency(g.requiredMonthlySavings)}/mo</p>
                  </div>
                  <div>
                    <span className="text-finova-muted">Daily Equivalent</span>
                    <p className="font-bold text-finova-text">{formatCurrency(g.requiredDailySavings)}/day</p>
                  </div>
                  <div>
                    <span className="text-finova-muted flex items-center gap-1"><Calendar className="w-3 h-3" /> Deadline</span>
                    <p className="font-bold text-finova-text">{g.targetDate} ({g.daysRemaining}d)</p>
                  </div>
                </div>
              </div>
            ))}
            {(!plan || plan.goals.length === 0) && (
              <div className="bg-white rounded-3xl p-8 border border-finova-border text-center text-xs text-finova-muted">
                Add your first savings goal on the left to calculate monthly savings milestones.
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
