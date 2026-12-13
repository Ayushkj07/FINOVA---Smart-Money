import React, { useEffect, useState } from 'react';
import {
  TrendingUp,
  RotateCcw,
  Star,
  Trophy,
  Search,
  AlertCircle,
} from 'lucide-react';
import {
  ResponsiveContainer,
  LineChart,
  Line,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
} from 'recharts';
import { tradingApi } from '../services/api';
import { formatCurrency } from '../utils/formatters';

export const VirtualTradingPage: React.FC = () => {
  const [portfolio, setPortfolio] = useState<any | null>(null);
  const [instruments, setInstruments] = useState<any[]>([]);
  const [leaderboard, setLeaderboard] = useState<any[]>([]);
  const [query, setQuery] = useState('');
  const [selectedSymbol, setSelectedSymbol] = useState('RELIANCE');
  const [orderType, setOrderType] = useState<'BUY' | 'SELL'>('BUY');
  const [quantity, setQuantity] = useState(5);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const loadAll = async () => {
    try {
      const [pRes, iRes, lRes] = await Promise.all([
        tradingApi.getPortfolio(),
        tradingApi.searchInstruments(query, 'ALL'),
        tradingApi.getLeaderboard(),
      ]);
      setPortfolio(pRes.data);
      setInstruments(iRes.data || []);
      setLeaderboard(lRes.data || []);
    } catch {}
  };

  useEffect(() => {
    loadAll();
  }, []);

  const handleSearch = async (q: string) => {
    setQuery(q);
    try {
      const res = await tradingApi.searchInstruments(q, 'ALL');
      setInstruments(res.data || []);
    } catch {}
  };

  const handleOrder = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setNotice(null);
    setSubmitting(true);
    try {
      const res = await tradingApi.placeOrder({
        symbol: selectedSymbol,
        orderType,
        quantity: Number(quantity),
      });
      setPortfolio(res.data);
      setNotice(`Simulated ${orderType} of ${quantity} ${selectedSymbol} executed.`);
      const lRes = await tradingApi.getLeaderboard();
      setLeaderboard(lRes.data || []);
    } catch (err: any) {
      setError(err.response?.data?.message || 'Simulated order failed.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleReset = async () => {
    if (!window.confirm('Reset virtual portfolio holdings back to ₹1,00,000 starting capital?')) return;
    try {
      const res = await tradingApi.resetPortfolio();
      setPortfolio(res.data);
      setNotice('Virtual simulation reset to ₹1,00,000.');
      const lRes = await tradingApi.getLeaderboard();
      setLeaderboard(lRes.data || []);
    } catch {}
  };

  const toggleWatchlist = async (symbol: string) => {
    const exists = portfolio?.watchlist?.some((w: any) => w.symbol === symbol);
    try {
      const res = exists ? await tradingApi.removeWatchlist(symbol) : await tradingApi.addWatchlist(symbol);
      setPortfolio((prev: any) => (prev ? { ...prev, watchlist: res.data } : prev));
    } catch {}
  };

  const selectedInst = instruments.find((i) => i.symbol === selectedSymbol);

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
            Module B • Feature 7
          </span>
          <h1 className="text-2xl font-extrabold text-finova-text mt-2">Virtual Trading Simulator</h1>
          <p className="text-xs text-finova-muted mt-1 max-w-2xl">
            Practice order execution, portfolio diversification, and P&amp;L tracking risk-free with ₹1,00,000 virtual capital. Never executes real exchange transactions.
          </p>
        </div>
        <button
          onClick={handleReset}
          className="inline-flex items-center gap-2 px-4 py-2.5 rounded-2xl border border-finova-border bg-secondary-bg hover:bg-slate-100 text-xs font-bold text-finova-text"
        >
          <RotateCcw className="w-3.5 h-3.5" />
          <span>Reset Simulation (₹1,00,000)</span>
        </button>
      </div>

      {portfolio?.simulationDisclaimer && (
        <div className="p-3.5 rounded-2xl bg-lavender-50 border border-lavender-200 text-xs text-finova-text flex items-start gap-2">
          <AlertCircle className="w-4 h-4 text-primary flex-shrink-0 mt-0.5" />
          <span>{portfolio.simulationDisclaimer}</span>
        </div>
      )}

      {portfolio && (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          <div className="bg-white rounded-3xl p-5 border border-finova-border shadow-sm">
            <p className="text-xs text-finova-muted">Total Portfolio Value</p>
            <p className="text-2xl font-extrabold text-finova-text mt-1">{formatCurrency(portfolio.totalPortfolioValue)}</p>
          </div>
          <div className="bg-white rounded-3xl p-5 border border-finova-border shadow-sm">
            <p className="text-xs text-finova-muted">Virtual Cash Available</p>
            <p className="text-2xl font-extrabold text-primary mt-1">{formatCurrency(portfolio.cashBalance)}</p>
          </div>
          <div className="bg-white rounded-3xl p-5 border border-finova-border shadow-sm">
            <p className="text-xs text-finova-muted">Holdings Value</p>
            <p className="text-2xl font-extrabold text-finova-text mt-1">{formatCurrency(portfolio.holdingsValue)}</p>
          </div>
          <div className="bg-white rounded-3xl p-5 border border-finova-border shadow-sm">
            <p className="text-xs text-finova-muted">Total Return / P&amp;L</p>
            <p className={`text-2xl font-extrabold mt-1 ${portfolio.totalPnl >= 0 ? 'text-finova-success' : 'text-finova-danger'}`}>
              {portfolio.totalPnl >= 0 ? '+' : ''}{formatCurrency(portfolio.totalPnl)} ({portfolio.totalReturnPct}%)
            </p>
          </div>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-4 bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-4">
          <h2 className="text-sm font-bold text-finova-text flex items-center gap-2">
            <Search className="w-4 h-4 text-primary" /> Market Search & Order Ticket
          </h2>

          <input
            type="text"
            value={query}
            onChange={(e) => handleSearch(e.target.value)}
            placeholder="Search RELIANCE, TCS, NIFTYBEES..."
            className="w-full rounded-2xl border border-finova-border bg-secondary-bg px-3.5 py-2.5 text-xs"
          />

          <div className="max-h-52 overflow-y-auto space-y-1.5 pr-1">
            {instruments.map((i) => {
              const watched = portfolio?.watchlist?.some((w: any) => w.symbol === i.symbol);
              return (
                <div
                  key={i.symbol}
                  onClick={() => setSelectedSymbol(i.symbol)}
                  className={`p-2.5 rounded-2xl border cursor-pointer flex items-center justify-between gap-2 ${
                    selectedSymbol === i.symbol ? 'bg-lavender-50 border-primary' : 'border-finova-border hover:bg-secondary-bg'
                  }`}
                >
                  <div className="min-w-0">
                    <p className="text-xs font-bold text-finova-text">{i.symbol}</p>
                    <p className="text-[10px] text-finova-muted truncate">{i.name}</p>
                  </div>
                  <div className="flex items-center gap-2">
                    <span className="text-xs font-bold text-finova-text">₹{i.currentPrice}</span>
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        toggleWatchlist(i.symbol);
                      }}
                      className={`p-1 rounded-lg ${watched ? 'text-amber-500' : 'text-finova-muted hover:text-amber-500'}`}
                      title="Toggle Watchlist"
                    >
                      <Star className="w-3.5 h-3.5" fill={watched ? 'currentColor' : 'none'} />
                    </button>
                  </div>
                </div>
              );
            })}
          </div>

          <form onSubmit={handleOrder} className="pt-3 border-t border-finova-border space-y-3">
            {error && <div className="p-2.5 rounded-xl bg-red-50 text-xs text-finova-danger">{error}</div>}
            {notice && <div className="p-2.5 rounded-xl bg-sage-50 text-xs text-sage-700">{notice}</div>}

            <div className="flex items-center justify-between text-xs">
              <span className="font-bold text-finova-text">{selectedSymbol}</span>
              <span className="text-finova-muted">Ref Price: ₹{selectedInst?.currentPrice || '--'}</span>
            </div>

            <div className="grid grid-cols-2 gap-2">
              {(['BUY', 'SELL'] as const).map((side) => (
                <button
                  key={side}
                  type="button"
                  onClick={() => setOrderType(side)}
                  className={`py-2 rounded-xl text-xs font-bold border ${
                    orderType === side
                      ? side === 'BUY'
                        ? 'bg-sage-600 text-white border-sage-600'
                        : 'bg-finova-danger text-white border-finova-danger'
                      : 'bg-secondary-bg text-finova-muted border-finova-border'
                  }`}
                >
                  {side}
                </button>
              ))}
            </div>

            <div>
              <label className="block text-[11px] font-semibold text-finova-muted mb-1">Quantity</label>
              <input
                type="number"
                min={1}
                max={10000}
                value={quantity}
                onChange={(e) => setQuantity(Math.max(1, Number(e.target.value)))}
                className="w-full rounded-xl border border-finova-border bg-secondary-bg px-3 py-2 text-xs"
              />
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="w-full py-2.5 rounded-2xl bg-primary hover:bg-primary-dark text-white text-xs font-bold shadow-sm"
            >
              {submitting ? 'Placing Order...' : `Execute Simulated ${orderType}`}
            </button>
          </form>
        </div>

        <div className="lg:col-span-8 space-y-6">
          {portfolio?.performanceSeries && (
            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm">
              <h3 className="text-sm font-bold text-finova-text mb-3 flex items-center gap-2">
                <TrendingUp className="w-4 h-4 text-primary" /> Portfolio Performance Curve
              </h3>
              <div className="h-56 w-full">
                <ResponsiveContainer width="100%" height="100%">
                  <LineChart data={portfolio.performanceSeries}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#EEEEF2" />
                    <XAxis dataKey="label" tick={{ fontSize: 11, fill: '#858392' }} />
                    <YAxis tick={{ fontSize: 11, fill: '#858392' }} domain={['auto', 'auto']} />
                    <Tooltip />
                    <Line type="monotone" dataKey="portfolioValue" name="Portfolio (₹)" stroke="#9B87F5" strokeWidth={2.5} />
                    <Line type="monotone" dataKey="benchmarkCapital" name="Initial Capital" stroke="#A8C9B5" strokeDasharray="4 4" />
                  </LineChart>
                </ResponsiveContainer>
              </div>
            </div>
          )}

          <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm">
            <h3 className="text-sm font-bold text-finova-text mb-3">Virtual Holdings ({portfolio?.holdings?.length || 0})</h3>
            {!portfolio?.holdings?.length ? (
              <p className="text-xs text-finova-muted">No open holdings yet. Execute a simulated BUY order to begin.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-xs text-left">
                  <thead>
                    <tr className="text-finova-muted border-b border-finova-border">
                      <th className="py-2 pr-3">Symbol</th>
                      <th className="py-2 pr-3">Qty</th>
                      <th className="py-2 pr-3">Avg Buy</th>
                      <th className="py-2 pr-3">Current</th>
                      <th className="py-2 pr-3">Value</th>
                      <th className="py-2">Unrealized P&amp;L</th>
                    </tr>
                  </thead>
                  <tbody>
                    {portfolio.holdings.map((h: any) => (
                      <tr key={h.symbol} className="border-b border-finova-border/50">
                        <td className="py-2.5 pr-3 font-bold text-finova-text">{h.symbol}</td>
                        <td className="py-2.5 pr-3">{h.quantity}</td>
                        <td className="py-2.5 pr-3">₹{h.averageBuyPrice}</td>
                        <td className="py-2.5 pr-3">₹{h.currentPrice}</td>
                        <td className="py-2.5 pr-3 font-semibold">₹{h.marketValue}</td>
                        <td className={`py-2.5 font-bold ${h.unrealizedPnl >= 0 ? 'text-finova-success' : 'text-finova-danger'}`}>
                          {h.unrealizedPnl >= 0 ? '+' : ''}₹{h.unrealizedPnl} ({h.unrealizedPnlPct}%)
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm">
              <h3 className="text-sm font-bold text-finova-text mb-3">Recent Simulated Orders</h3>
              <div className="space-y-2 max-h-52 overflow-y-auto">
                {(portfolio?.transactions || []).map((tx: any) => (
                  <div key={tx.id} className="p-2.5 rounded-xl bg-secondary-bg border border-finova-border flex items-center justify-between text-[11px]">
                    <div>
                      <span className={`font-bold ${tx.orderType === 'BUY' ? 'text-sage-700' : 'text-finova-danger'}`}>{tx.orderType}</span>{' '}
                      <span className="font-semibold text-finova-text">{tx.quantity} {tx.symbol}</span> @ ₹{tx.price}
                    </div>
                    <span className="font-bold text-finova-text">₹{tx.totalValue}</span>
                  </div>
                ))}
                {!portfolio?.transactions?.length && <p className="text-xs text-finova-muted">No simulated orders recorded yet.</p>}
              </div>
            </div>

            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm">
              <h3 className="text-sm font-bold text-finova-text mb-3 flex items-center gap-1.5">
                <Trophy className="w-4 h-4 text-amber-500" /> Simulation Leaderboard
              </h3>
              <div className="space-y-2 max-h-52 overflow-y-auto">
                {leaderboard.map((row) => (
                  <div
                    key={row.rank}
                    className={`p-2.5 rounded-xl border flex items-center justify-between text-[11px] ${
                      row.currentUser ? 'bg-lavender-50 border-primary' : 'bg-secondary-bg border-finova-border'
                    }`}
                  >
                    <span className="font-bold text-finova-text">#{row.rank} {row.displayName}</span>
                    <span className={`font-bold ${row.totalReturnPct >= 0 ? 'text-finova-success' : 'text-finova-danger'}`}>
                      {row.totalReturnPct >= 0 ? '+' : ''}{row.totalReturnPct}%
                    </span>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
