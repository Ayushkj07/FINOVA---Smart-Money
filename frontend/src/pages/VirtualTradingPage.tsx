import React, { useEffect, useState } from 'react';
import {
  TrendingUp,
  RotateCcw,
  Star,
  Trophy,
  Search,
  CandlestickChart,
  XCircle,
  Clock,
  ShieldAlert,
  Radio,
  CheckCircle2,
  ArrowRight,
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
import { TradingViewChart } from '../components/TradingViewChart';

const MARKET_CATEGORIES = [
  { key: 'ALL', label: 'All Markets' },
  { key: 'NSE', label: 'NSE Stocks & ETFs' },
  { key: 'BSE', label: 'BSE' },
  { key: 'US', label: 'International (NASDAQ)' },
  { key: 'INDEX', label: 'Indices' },
  { key: 'FOREX', label: 'Forex' },
  { key: 'COMMODITY', label: 'Commodities' },
];

const TIMEFRAMES = [
  { value: '1', label: '1m' },
  { value: '5', label: '5m' },
  { value: '15', label: '15m' },
  { value: '30', label: '30m' },
  { value: '60', label: '1h' },
  { value: '240', label: '4h' },
  { value: 'D', label: '1D' },
  { value: 'W', label: '1W' },
  { value: 'M', label: '1M' },
];

const AVAILABLE_INDICATORS = [
  { id: 'RSI@tv-basicstudies', label: 'RSI' },
  { id: 'MACD@tv-basicstudies', label: 'MACD' },
  { id: 'MAExp@tv-basicstudies', label: 'EMA' },
  { id: 'MASimple@tv-basicstudies', label: 'SMA' },
  { id: 'BB@tv-basicstudies', label: 'Bollinger Bands' },
  { id: 'VWAP@tv-basicstudies', label: 'VWAP' },
  { id: 'StochasticRSI@tv-basicstudies', label: 'Stoch RSI' },
];

export const VirtualTradingPage: React.FC = () => {
  const [portfolio, setPortfolio] = useState<any | null>(null);
  const [instruments, setInstruments] = useState<any[]>([]);
  const [leaderboard, setLeaderboard] = useState<any[]>([]);
  const [marketCategory, setMarketCategory] = useState('ALL');
  const [query, setQuery] = useState('');
  const [selectedSymbol, setSelectedSymbol] = useState('RELIANCE');
  const [selectedQuote, setSelectedQuote] = useState<any | null>(null);
  const [quoteError, setQuoteError] = useState<string | null>(null);

  // TradingView Chart state
  const [chartInterval, setChartInterval] = useState('D');
  const [chartStyle, setChartStyle] = useState<'1' | '2' | '3'>('1');
  const [selectedIndicators, setSelectedIndicators] = useState<string[]>([
    'RSI@tv-basicstudies',
    'MASimple@tv-basicstudies',
  ]);

  // Order Ticket state
  const [orderSide, setOrderSide] = useState<'BUY' | 'SELL'>('BUY');
  const [orderKind, setOrderKind] = useState<'MARKET' | 'LIMIT' | 'STOP_LOSS'>('MARKET');
  const [quantity, setQuantity] = useState(5);
  const [limitPrice, setLimitPrice] = useState('');
  const [stopLossPrice, setStopLossPrice] = useState('');
  const [targetPrice, setTargetPrice] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const loadAll = async () => {
    try {
      const [pRes, iRes, lRes] = await Promise.all([
        tradingApi.getPortfolio(),
        tradingApi.searchInstruments(query, marketCategory),
        tradingApi.getLeaderboard(),
      ]);
      setPortfolio(pRes.data);
      setInstruments(iRes.data || []);
      setLeaderboard(lRes.data || []);
    } catch {}
  };

  const loadQuote = async (symbol: string) => {
    setQuoteError(null);
    try {
      const res = await tradingApi.getQuote(symbol);
      setSelectedQuote(res.data);
    } catch (err: any) {
      setSelectedQuote(null);
      setQuoteError(err.response?.data?.message || `Symbol ${symbol} is not available.`);
    }
  };

  useEffect(() => {
    loadAll();
    loadQuote(selectedSymbol);
  }, []);

  const handleSearch = async (q: string, cat = marketCategory) => {
    setQuery(q);
    try {
      const res = await tradingApi.searchInstruments(q, cat);
      setInstruments(res.data || []);
    } catch {}
  };

  const handleSelectSymbol = (sym: string) => {
    const clean = sym.trim().toUpperCase();
    if (!clean) return;
    setSelectedSymbol(clean);
    setError(null);
    setNotice(null);
    loadQuote(clean);
  };

  const toggleIndicator = (id: string) => {
    setSelectedIndicators((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id]
    );
  };

  const handleOrder = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setNotice(null);
    setSubmitting(true);
    try {
      const payload: any = {
        symbol: selectedSymbol,
        orderType: orderSide,
        orderKind,
        quantity: Number(quantity),
      };
      if (orderKind === 'LIMIT' && limitPrice) payload.limitPrice = Number(limitPrice);
      if (orderKind === 'STOP_LOSS' && stopLossPrice) payload.stopLossPrice = Number(stopLossPrice);
      if (targetPrice) payload.targetPrice = Number(targetPrice);

      const res = await tradingApi.placeOrder(payload);
      setPortfolio(res.data);
      setNotice(`Simulated ${orderKind} ${orderSide} order submitted for ${quantity} ${selectedSymbol}.`);
      const lRes = await tradingApi.getLeaderboard();
      setLeaderboard(lRes.data || []);
    } catch (err: any) {
      setError(err.response?.data?.message || 'Simulated order failed.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleCancelOrder = async (orderId: number) => {
    try {
      const res = await tradingApi.cancelOrder(orderId);
      setPortfolio(res.data);
      setNotice(`Open order #${orderId} cancelled.`);
    } catch (err: any) {
      setError(err.response?.data?.message || 'Could not cancel order.');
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
    const bareSym = symbol.includes(':') ? symbol.split(':')[1] : symbol;
    const exists = portfolio?.watchlist?.some((w: any) => w.symbol === bareSym || w.tradingViewSymbol === symbol);
    try {
      const res = exists ? await tradingApi.removeWatchlist(bareSym) : await tradingApi.addWatchlist(symbol);
      setPortfolio((prev: any) => (prev ? { ...prev, watchlist: res.data } : prev));
    } catch (err: any) {
      setError(err.response?.data?.message || 'Unable to update watchlist.');
    }
  };

  const selectedCatalogItem = instruments.find((i) => i.symbol === selectedSymbol || i.tradingViewSymbol === selectedSymbol);
  const tvSymbol =
    selectedQuote?.tradingViewSymbol ||
    selectedCatalogItem?.tradingViewSymbol ||
    (selectedSymbol.includes(':') ? selectedSymbol : `NSE:${selectedSymbol}`);
  const liveQuotePrice = selectedQuote?.livePrice ?? null;
  const executionAllowed = Boolean(selectedQuote?.executionAllowed && liveQuotePrice != null);
  const estimatedOrderValue = liveQuotePrice != null ? (Number(liveQuotePrice) * Number(quantity)).toFixed(2) : null;

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      {/* Header */}
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
            Module B • TradingView Charting + Simulated Paper Engine
          </span>
          <h1 className="text-2xl font-extrabold text-finova-text mt-2">Virtual Trading Simulator</h1>
          <p className="text-xs text-finova-muted mt-1 max-w-2xl">
            Study NSE, BSE, NASDAQ, indices, forex &amp; commodities on interactive TradingView charts and practice risk-free ₹1,00,000 paper trading. Quotes are never fabricated when live market feeds are unavailable.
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

      {/* Market Data & Execution Status Panel (Task 6) */}
      <div className="bg-white rounded-3xl p-5 border border-finova-border shadow-sm space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="text-xs font-extrabold uppercase tracking-wider text-finova-text flex items-center gap-1.5">
            <Radio className={`w-4 h-4 ${executionAllowed ? 'text-finova-success' : 'text-amber-600'}`} />
            Market Data &amp; Execution Readiness ({tvSymbol})
          </h2>
          <span className={`text-[10px] font-bold px-2.5 py-0.5 rounded-full ${
            executionAllowed
              ? 'bg-sage-100 text-sage-700'
              : 'bg-amber-100 text-amber-800'
          }`}>
            {executionAllowed ? 'Paper Execution Active' : 'Paper Execution Paused'}
          </span>
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-3 text-xs">
          <div className="p-3 rounded-2xl bg-secondary-bg border border-finova-border">
            <p className="text-[10px] text-finova-muted">Provider</p>
            <p className="font-bold text-finova-text mt-0.5 truncate">
              {selectedQuote?.dataSource || portfolio?.configuredProviderName || 'Not Configured'}
            </p>
          </div>
          <div className="p-3 rounded-2xl bg-secondary-bg border border-finova-border">
            <p className="text-[10px] text-finova-muted">Market Session</p>
            <p className="font-bold text-finova-text mt-0.5">
              {selectedQuote ? (selectedQuote.marketOpen ? 'Market Open' : 'Market Closed') : '--'}
            </p>
          </div>
          <div className="p-3 rounded-2xl bg-secondary-bg border border-finova-border">
            <p className="text-[10px] text-finova-muted">Data Timeliness</p>
            <p className="font-bold text-finova-text mt-0.5">
              {liveQuotePrice != null ? (selectedQuote?.delayed ? 'Delayed / Settled' : 'Real-Time') : 'No Feed'}
            </p>
          </div>
          <div className="p-3 rounded-2xl bg-secondary-bg border border-finova-border">
            <p className="text-[10px] text-finova-muted">Quote Status</p>
            <p className="font-bold text-finova-text mt-0.5 truncate">
              {selectedQuote?.quoteStatus || 'UNAVAILABLE'}
            </p>
          </div>
          <div className="p-3 rounded-2xl bg-secondary-bg border border-finova-border">
            <p className="text-[10px] text-finova-muted">Last Updated</p>
            <p className="font-bold text-finova-text mt-0.5 truncate">
              {selectedQuote?.quoteTimestamp ? new Date(selectedQuote.quoteTimestamp).toLocaleTimeString() : 'N/A'}
            </p>
          </div>
          <div className="p-3 rounded-2xl bg-secondary-bg border border-finova-border">
            <p className="text-[10px] text-finova-muted">Provider Symbol</p>
            <p className="font-bold text-primary mt-0.5 truncate">
              {selectedQuote?.providerSymbol || '--'}
            </p>
          </div>
        </div>

        <p className="text-[11px] text-finova-muted">
          {selectedQuote?.marketStatusNote || portfolio?.marketDataStatusMessage}
        </p>
      </div>

      {/* Portfolio KPI Cards */}
      {portfolio && (
        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-3">
          <div className="bg-white rounded-2xl p-4 border border-finova-border shadow-sm">
            <p className="text-[11px] text-finova-muted">Available Virtual Cash</p>
            <p className="text-lg font-extrabold text-primary mt-1">{formatCurrency(portfolio.cashBalance)}</p>
          </div>
          <div className="bg-white rounded-2xl p-4 border border-finova-border shadow-sm">
            <p className="text-[11px] text-finova-muted">Invested Amount</p>
            <p className="text-lg font-extrabold text-finova-text mt-1">{formatCurrency(portfolio.investedAmount)}</p>
          </div>
          <div className="bg-white rounded-2xl p-4 border border-finova-border shadow-sm">
            <p className="text-[11px] text-finova-muted">Total Portfolio Value</p>
            <p className="text-lg font-extrabold text-finova-text mt-1">{formatCurrency(portfolio.totalPortfolioValue)}</p>
          </div>
          <div className="bg-white rounded-2xl p-4 border border-finova-border shadow-sm">
            <p className="text-[11px] text-finova-muted">Unrealized P&amp;L</p>
            <p className={`text-lg font-extrabold mt-1 ${portfolio.unrealizedPnl >= 0 ? 'text-finova-success' : 'text-finova-danger'}`}>
              {portfolio.unrealizedPnl >= 0 ? '+' : ''}{formatCurrency(portfolio.unrealizedPnl)}
            </p>
          </div>
          <div className="bg-white rounded-2xl p-4 border border-finova-border shadow-sm">
            <p className="text-[11px] text-finova-muted">Realized P&amp;L</p>
            <p className={`text-lg font-extrabold mt-1 ${portfolio.realizedPnl >= 0 ? 'text-finova-success' : 'text-finova-danger'}`}>
              {portfolio.realizedPnl >= 0 ? '+' : ''}{formatCurrency(portfolio.realizedPnl)}
            </p>
          </div>
          <div className="bg-white rounded-2xl p-4 border border-finova-border shadow-sm">
            <p className="text-[11px] text-finova-muted">Overall Return</p>
            <p className={`text-lg font-extrabold mt-1 ${portfolio.totalReturnPct >= 0 ? 'text-finova-success' : 'text-finova-danger'}`}>
              {portfolio.totalReturnPct >= 0 ? '+' : ''}{portfolio.totalReturnPct}%
            </p>
          </div>
        </div>
      )}

      {/* TradingView Controls Toolbar */}
      <div className="bg-white rounded-3xl p-4 sm:p-5 border border-finova-border shadow-sm space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-1.5">
            {MARKET_CATEGORIES.map((c) => (
              <button
                key={c.key}
                type="button"
                onClick={() => {
                  setMarketCategory(c.key);
                  handleSearch(query, c.key);
                }}
                className={`px-3 py-1 rounded-xl text-[11px] font-bold border ${
                  marketCategory === c.key
                    ? 'bg-primary text-white border-primary'
                    : 'bg-secondary-bg text-finova-muted border-finova-border hover:text-finova-text'
                }`}
              >
                {c.label}
              </button>
            ))}
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {/* Chart Style */}
            <div className="flex items-center gap-1 bg-secondary-bg p-1 rounded-xl border border-finova-border">
              {[
                { val: '1', label: 'Candles' },
                { val: '2', label: 'Line' },
                { val: '3', label: 'Area' },
              ].map((st) => (
                <button
                  key={st.val}
                  type="button"
                  onClick={() => setChartStyle(st.val as '1' | '2' | '3')}
                  className={`px-2.5 py-1 rounded-lg text-[11px] font-bold ${
                    chartStyle === st.val ? 'bg-white text-primary shadow-xs' : 'text-finova-muted'
                  }`}
                >
                  {st.label}
                </button>
              ))}
            </div>

            {/* Supported Timeframes */}
            <div className="flex items-center gap-1 bg-secondary-bg p-1 rounded-xl border border-finova-border">
              {TIMEFRAMES.map((tf) => (
                <button
                  key={tf.value}
                  type="button"
                  onClick={() => setChartInterval(tf.value)}
                  className={`px-2 py-1 rounded-lg text-[11px] font-bold ${
                    chartInterval === tf.value ? 'bg-primary text-white' : 'text-finova-muted hover:text-finova-text'
                  }`}
                >
                  {tf.label}
                </button>
              ))}
            </div>
          </div>
        </div>

        {/* Indicator Pills */}
        <div className="flex flex-wrap items-center gap-1.5 pt-2 border-t border-finova-border/70">
          <span className="text-[11px] font-bold text-finova-muted mr-1 inline-flex items-center gap-1">
            <CandlestickChart className="w-3.5 h-3.5 text-primary" /> Indicators:
          </span>
          {AVAILABLE_INDICATORS.map((ind) => {
            const active = selectedIndicators.includes(ind.id);
            return (
              <button
                key={ind.id}
                type="button"
                onClick={() => toggleIndicator(ind.id)}
                className={`px-2.5 py-1 rounded-lg text-[10px] font-bold border ${
                  active
                    ? 'bg-lavender-100 text-primary border-primary'
                    : 'bg-white text-finova-muted border-finova-border'
                }`}
              >
                {ind.label}
              </button>
            );
          })}
        </div>
      </div>

      {/* Main Chart + Order Execution Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left: Symbol Search & Order Ticket */}
        <div className="lg:col-span-4 space-y-5">
          <div className="bg-white rounded-3xl p-5 border border-finova-border shadow-sm space-y-4">
            <h2 className="text-sm font-bold text-finova-text flex items-center gap-2">
              <Search className="w-4 h-4 text-primary" /> Symbol Search &amp; Order Ticket
            </h2>

            <div className="flex gap-2">
              <input
                type="text"
                value={query}
                onChange={(e) => handleSearch(e.target.value)}
                placeholder="Search or enter NSE:WIPRO, AAPL..."
                className="flex-1 rounded-2xl border border-finova-border bg-secondary-bg px-3.5 py-2.5 text-xs"
              />
              {query.trim() && (
                <button
                  type="button"
                  onClick={() => handleSelectSymbol(query.trim())}
                  className="px-3 py-2 rounded-2xl bg-lavender-100 text-primary text-xs font-bold inline-flex items-center gap-1 hover:bg-lavender-200"
                  title="Load Symbol"
                >
                  <ArrowRight className="w-3.5 h-3.5" />
                </button>
              )}
            </div>

            {instruments.length === 0 ? (
              <div className="p-3 rounded-xl bg-lavender-50 border border-lavender-200 text-[11px] text-finova-text space-y-2">
                <p>No exact catalog preset matched "{query}".</p>
                {query.trim() && (
                  <button
                    type="button"
                    onClick={() => handleSelectSymbol(query.trim())}
                    className="px-3 py-1.5 rounded-lg bg-primary text-white text-[11px] font-bold"
                  >
                    Load Chart &amp; Map "{query.trim().toUpperCase()}"
                  </button>
                )}
              </div>
            ) : (
              <div className="max-h-52 overflow-y-auto space-y-1.5 pr-1">
                {instruments.map((i) => {
                  const watched = portfolio?.watchlist?.some((w: any) => w.symbol === i.symbol);
                  return (
                    <div
                      key={i.symbol}
                      onClick={() => handleSelectSymbol(i.symbol)}
                      className={`p-2.5 rounded-2xl border cursor-pointer flex items-center justify-between gap-2 ${
                        selectedSymbol === i.symbol ? 'bg-lavender-50 border-primary' : 'border-finova-border hover:bg-secondary-bg'
                      }`}
                    >
                      <div className="min-w-0">
                        <p className="text-xs font-bold text-finova-text">{i.tradingViewSymbol}</p>
                        <p className="text-[10px] text-finova-muted truncate">{i.name}</p>
                      </div>
                      <div className="flex items-center gap-2 flex-shrink-0">
                        <span className="text-[10px] font-semibold px-1.5 py-0.5 rounded bg-secondary-bg text-finova-muted">
                          {i.assetType}
                        </span>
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
            )}

            {/* Order Ticket */}
            <form onSubmit={handleOrder} className="pt-3 border-t border-finova-border space-y-3">
              {error && <div className="p-2.5 rounded-xl bg-red-50 text-xs text-finova-danger">{error}</div>}
              {notice && <div className="p-2.5 rounded-xl bg-sage-50 text-xs text-sage-700">{notice}</div>}
              {quoteError && (
                <div className="p-2.5 rounded-xl bg-red-50 text-xs text-finova-danger">{quoteError}</div>
              )}

              <div className="flex items-center justify-between text-xs">
                <span className="font-bold text-finova-text">{tvSymbol}</span>
                <span className="text-finova-muted font-semibold">
                  {liveQuotePrice != null ? `${selectedQuote.currency} ${liveQuotePrice}` : 'Quote Unavailable'}
                </span>
              </div>

              {selectedQuote?.quoteTimestamp && (
                <p className="text-[10px] text-finova-muted flex items-center gap-1">
                  <Clock className="w-3 h-3" /> {new Date(selectedQuote.quoteTimestamp).toLocaleString()} ({selectedQuote.dataSource})
                </p>
              )}

              {!executionAllowed ? (
                <div className="p-3.5 rounded-2xl bg-amber-50 border border-amber-200 space-y-1.5 text-xs text-amber-900">
                  <div className="flex items-center gap-1.5 font-bold">
                    <ShieldAlert className="w-4 h-4 text-amber-700 flex-shrink-0" />
                    <span>Virtual BUY / SELL Unavailable ({selectedQuote?.quoteStatus || 'NO FEED'})</span>
                  </div>
                  <p className="text-[11px] leading-relaxed">
                    {selectedQuote?.marketStatusNote ||
                      'Live market-data provider not configured (set TWELVE_DATA_API_KEY or MARKET_DATA_API_KEY in backend env). FINOVA will not fabricate quotes.'}
                  </p>
                </div>
              ) : (
                <>
                  <div className="grid grid-cols-2 gap-2">
                    {(['BUY', 'SELL'] as const).map((side) => (
                      <button
                        key={side}
                        type="button"
                        onClick={() => setOrderSide(side)}
                        className={`py-2 rounded-xl text-xs font-bold border ${
                          orderSide === side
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

                  <div className="grid grid-cols-3 gap-1.5">
                    {(['MARKET', 'LIMIT', 'STOP_LOSS'] as const).map((k) => (
                      <button
                        key={k}
                        type="button"
                        onClick={() => setOrderKind(k)}
                        className={`py-1.5 rounded-lg text-[10px] font-bold border ${
                          orderKind === k
                            ? 'bg-lavender-100 text-primary border-primary'
                            : 'bg-white text-finova-muted border-finova-border'
                        }`}
                      >
                        {k.replace('_', ' ')}
                      </button>
                    ))}
                  </div>

                  <div className="grid grid-cols-2 gap-2">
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
                    {orderKind === 'LIMIT' && (
                      <div>
                        <label className="block text-[11px] font-semibold text-finova-muted mb-1">Limit Price</label>
                        <input
                          type="number"
                          step="0.01"
                          required
                          value={limitPrice}
                          onChange={(e) => setLimitPrice(e.target.value)}
                          placeholder="Target trigger"
                          className="w-full rounded-xl border border-finova-border bg-secondary-bg px-3 py-2 text-xs"
                        />
                      </div>
                    )}
                    {orderKind === 'STOP_LOSS' && (
                      <div>
                        <label className="block text-[11px] font-semibold text-finova-muted mb-1">Stop-Loss Trigger</label>
                        <input
                          type="number"
                          step="0.01"
                          required
                          value={stopLossPrice}
                          onChange={(e) => setStopLossPrice(e.target.value)}
                          placeholder="SL trigger"
                          className="w-full rounded-xl border border-finova-border bg-secondary-bg px-3 py-2 text-xs"
                        />
                      </div>
                    )}
                  </div>

                  <div>
                    <label className="block text-[10px] font-semibold text-finova-muted mb-1">Optional Target Price</label>
                    <input
                      type="number"
                      step="0.01"
                      value={targetPrice}
                      onChange={(e) => setTargetPrice(e.target.value)}
                      placeholder="Optional reference target"
                      className="w-full rounded-xl border border-finova-border bg-secondary-bg px-3 py-1.5 text-xs"
                    />
                  </div>

                  {estimatedOrderValue && (
                    <div className="flex items-center justify-between text-[11px] bg-secondary-bg p-2.5 rounded-xl border border-finova-border">
                      <span className="text-finova-muted">Estimated Order Value</span>
                      <span className="font-bold text-finova-text">{selectedQuote.currency} {estimatedOrderValue}</span>
                    </div>
                  )}

                  <button
                    type="submit"
                    disabled={submitting}
                    className="w-full py-2.5 rounded-2xl text-xs font-bold shadow-sm bg-primary hover:bg-primary-dark text-white inline-flex items-center justify-center gap-1.5"
                  >
                    <CheckCircle2 className="w-3.5 h-3.5" />
                    <span>{submitting ? 'Executing...' : `Place Simulated ${orderKind} ${orderSide}`}</span>
                  </button>
                </>
              )}
            </form>
          </div>

          {/* Saved MySQL Watchlist */}
          <div className="bg-white rounded-3xl p-5 border border-finova-border shadow-sm space-y-3">
            <h3 className="text-sm font-bold text-finova-text flex items-center gap-1.5">
              <Star className="w-4 h-4 text-amber-500" /> My Saved Watchlist ({portfolio?.watchlist?.length || 0})
            </h3>
            {!portfolio?.watchlist?.length ? (
              <p className="text-xs text-finova-muted">Click the star next to any symbol above to persist it to your MySQL watchlist.</p>
            ) : (
              <div className="space-y-2 max-h-48 overflow-y-auto">
                {portfolio.watchlist.map((w: any) => (
                  <div
                    key={w.symbol}
                    onClick={() => handleSelectSymbol(w.symbol)}
                    className="p-2.5 rounded-xl bg-secondary-bg border border-finova-border hover:border-primary cursor-pointer flex items-center justify-between gap-2 text-xs"
                  >
                    <div className="min-w-0 flex-1">
                      <p className="font-bold text-finova-text truncate">{w.tradingViewSymbol || w.symbol}</p>
                      <p className="text-[10px] text-finova-muted truncate">{w.assetName}</p>
                    </div>
                    <div className="flex items-center gap-1.5 flex-shrink-0">
                      <span className="text-[10px] font-semibold px-1.5 py-0.5 rounded bg-white border border-finova-border text-finova-muted">
                        {w.currentPrice != null ? `₹${w.currentPrice}` : (w.quoteStatus === 'PROVIDER_UNCONFIGURED' ? 'NO FEED' : w.quoteStatus)}
                      </span>
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          toggleWatchlist(w.symbol);
                        }}
                        className="text-finova-danger hover:opacity-80"
                        title="Remove from watchlist"
                      >
                        <XCircle className="w-4 h-4" />
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>

        {/* Right: Interactive TradingView Chart + Holdings + Orders + Trade History */}
        <div className="lg:col-span-8 space-y-6">
          <TradingViewChart
            symbol={tvSymbol}
            interval={chartInterval}
            style={chartStyle}
            studies={selectedIndicators}
            exchangeLabel={selectedQuote?.exchange || selectedCatalogItem?.exchange}
          />

          {/* Open Limit / Stop-Loss Orders */}
          {(portfolio?.openOrders?.length ?? 0) > 0 && (
            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm space-y-3">
              <h3 className="text-sm font-bold text-finova-text">Open Limit / Stop-Loss Orders ({portfolio.openOrders.length})</h3>
              <div className="space-y-2">
                {portfolio.openOrders.map((o: any) => (
                  <div key={o.id} className="p-3 rounded-xl bg-lavender-50/50 border border-lavender-200 flex flex-wrap items-center justify-between gap-2 text-xs">
                    <div>
                      <span className="font-bold text-primary">{o.orderKind} {o.side}</span>{' '}
                      <span className="font-bold text-finova-text">{o.quantity} {o.symbol}</span>{' '}
                      <span>Trigger: {o.limitPrice || o.stopLossPrice}</span>
                      <p className="text-[10px] text-finova-muted">{o.executionNote}</p>
                    </div>
                    <button
                      onClick={() => handleCancelOrder(o.id)}
                      className="px-3 py-1 rounded-lg border border-red-200 text-finova-danger bg-white text-[11px] font-bold"
                    >
                      Cancel
                    </button>
                  </div>
                ))}
              </div>
            </div>
          )}

          {/* Holdings Table */}
          <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm">
            <h3 className="text-sm font-bold text-finova-text mb-3">Virtual Holdings ({portfolio?.holdings?.length || 0})</h3>
            {!portfolio?.holdings?.length ? (
              <p className="text-xs text-finova-muted">No open holdings yet. Execute a simulated BUY order when a live quote feed is active.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-xs text-left">
                  <thead>
                    <tr className="text-finova-muted border-b border-finova-border">
                      <th className="py-2 pr-3">Symbol</th>
                      <th className="py-2 pr-3">Qty</th>
                      <th className="py-2 pr-3">Avg Price</th>
                      <th className="py-2 pr-3">Quote</th>
                      <th className="py-2 pr-3">Invested</th>
                      <th className="py-2 pr-3">Value</th>
                      <th className="py-2">Unrealized P&amp;L</th>
                    </tr>
                  </thead>
                  <tbody>
                    {portfolio.holdings.map((h: any) => (
                      <tr
                        key={h.symbol}
                        onClick={() => handleSelectSymbol(h.symbol)}
                        className="border-b border-finova-border/50 cursor-pointer hover:bg-secondary-bg/40"
                      >
                        <td className="py-2.5 pr-3 font-bold text-finova-text">{h.symbol}</td>
                        <td className="py-2.5 pr-3">{h.quantity}</td>
                        <td className="py-2.5 pr-3">₹{h.averageBuyPrice}</td>
                        <td className="py-2.5 pr-3">{h.currentPrice != null ? `₹${h.currentPrice}` : h.quoteStatus}</td>
                        <td className="py-2.5 pr-3">₹{h.investedValue}</td>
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

          {portfolio?.performanceSeries && (
            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm">
              <h3 className="text-sm font-bold text-finova-text mb-3 flex items-center gap-2">
                <TrendingUp className="w-4 h-4 text-primary" /> Portfolio Performance Curve
              </h3>
              <div className="h-52 w-full">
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

          <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
            <div className="bg-white rounded-3xl p-6 border border-finova-border shadow-sm">
              <h3 className="text-sm font-bold text-finova-text mb-3">Persisted Trade History</h3>
              <div className="space-y-2 max-h-52 overflow-y-auto">
                {(portfolio?.transactions || []).map((tx: any) => (
                  <div key={tx.id} className="p-2.5 rounded-xl bg-secondary-bg border border-finova-border flex items-center justify-between text-[11px]">
                    <div>
                      <span className={`font-bold ${tx.orderType === 'BUY' ? 'text-sage-700' : 'text-finova-danger'}`}>
                        {tx.orderKind} {tx.orderType}
                      </span>{' '}
                      <span className="font-semibold text-finova-text">{tx.quantity} {tx.symbol}</span> @ ₹{tx.price}
                      <p className="text-[10px] text-finova-muted">{tx.dataSource}</p>
                    </div>
                    <div className="text-right">
                      <span className="font-bold text-finova-text block">₹{tx.totalValue}</span>
                      {tx.realizedPnl !== 0 && tx.orderType === 'SELL' && (
                        <span className={`text-[10px] font-bold ${tx.realizedPnl >= 0 ? 'text-finova-success' : 'text-finova-danger'}`}>
                          P&amp;L: {tx.realizedPnl >= 0 ? '+' : ''}₹{tx.realizedPnl}
                        </span>
                      )}
                    </div>
                  </div>
                ))}
                {!portfolio?.transactions?.length && <p className="text-xs text-finova-muted">No simulated executions recorded yet.</p>}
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
