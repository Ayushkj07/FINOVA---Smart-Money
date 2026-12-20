import React, { useEffect, useRef, useState } from 'react';
import { Maximize2, Minimize2, AlertTriangle, Info } from 'lucide-react';

export interface TradingViewChartProps {
  symbol: string;
  interval: string;
  style: '1' | '2' | '3';
  studies: string[];
  exchangeLabel?: string;
  quoteStatus?: string;
  marketStatusNote?: string;
}

export const TradingViewChart: React.FC<TradingViewChartProps> = ({
  symbol,
  interval,
  style,
  studies,
  exchangeLabel,
  quoteStatus,
  marketStatusNote,
}) => {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const wrapperRef = useRef<HTMLDivElement | null>(null);
  const [scriptError, setScriptError] = useState(false);
  const [isFullscreen, setIsFullscreen] = useState(false);

  const toggleFullscreen = () => {
    if (!wrapperRef.current) return;
    if (!document.fullscreenElement) {
      wrapperRef.current.requestFullscreen?.().then(() => setIsFullscreen(true)).catch(() => {});
    } else {
      document.exitFullscreen?.().then(() => setIsFullscreen(false)).catch(() => {});
    }
  };

  useEffect(() => {
    const onFsChange = () => setIsFullscreen(Boolean(document.fullscreenElement));
    document.addEventListener('fullscreenchange', onFsChange);
    return () => document.removeEventListener('fullscreenchange', onFsChange);
  }, []);

  useEffect(() => {
    const container = containerRef.current;
    if (!container) return;

    setScriptError(false);
    container.innerHTML = '';

    const chartHeight = isFullscreen ? Math.max(540, window.innerHeight - 110) : 540;
    const widgetHost = document.createElement('div');
    widgetHost.className = 'tradingview-widget-container__widget';
    widgetHost.style.height = `${chartHeight}px`;
    widgetHost.style.width = '100%';
    container.appendChild(widgetHost);

    const script = document.createElement('script');
    script.src = 'https://s3.tradingview.com/external-embedding/embed-widget-advanced-chart.js';
    script.type = 'text/javascript';
    script.async = true;
    script.onerror = () => setScriptError(true);

    const timezone = symbol.startsWith('NSE:') || symbol.startsWith('BSE:') ? 'Asia/Kolkata' : 'Etc/UTC';

    script.innerHTML = JSON.stringify({
      width: '100%',
      height: chartHeight,
      symbol,
      interval,
      timezone,
      theme: 'light',
      style,
      locale: 'en',
      withdateranges: true,
      hide_side_toolbar: false,
      allow_symbol_change: true,
      details: true,
      calendar: false,
      support_host: 'https://www.tradingview.com',
      studies,
    });

    container.appendChild(script);

    return () => {
      if (container) container.innerHTML = '';
    };
  }, [symbol, interval, style, studies, isFullscreen]);

  return (
    <div ref={wrapperRef} className="bg-white rounded-3xl border border-finova-border shadow-sm overflow-hidden">
      <div className="px-5 py-3.5 border-b border-finova-border flex flex-wrap items-center justify-between gap-3 bg-secondary-bg/40">
        <div className="flex flex-wrap items-center gap-2 text-xs">
          <span className="font-extrabold text-finova-text">{symbol}</span>
          {exchangeLabel && (
            <span className="px-2 py-0.5 rounded-lg bg-lavender-100 text-primary font-bold text-[10px]">
              {exchangeLabel}
            </span>
          )}
          <span className="text-[11px] text-finova-muted inline-flex items-center gap-1">
            <Info className="w-3.5 h-3.5 text-primary" />
            Chart provided by TradingView Advanced Chart Widget (exchange data subject to TradingView feed rules).
          </span>
        </div>

        <button
          type="button"
          onClick={toggleFullscreen}
          className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border border-finova-border bg-white hover:bg-secondary-bg text-[11px] font-bold text-finova-text"
        >
          {isFullscreen ? <Minimize2 className="w-3.5 h-3.5" /> : <Maximize2 className="w-3.5 h-3.5" />}
          <span>{isFullscreen ? 'Exit Fullscreen' : 'Fullscreen'}</span>
        </button>
      </div>

      {marketStatusNote && (
        <div className={`px-5 py-2 border-b text-[11px] flex items-center gap-2 ${
          quoteStatus === 'LIVE_DELAYED'
            ? 'bg-sage-50 border-sage-200 text-sage-800'
            : 'bg-amber-50 border-amber-200 text-amber-800'
        }`}>
          <AlertTriangle className="w-3.5 h-3.5 flex-shrink-0" />
          <span><strong>Feed Status ({quoteStatus}):</strong> {marketStatusNote}</span>
        </div>
      )}

      {scriptError ? (
        <div className="h-[520px] flex flex-col items-center justify-center p-6 text-center space-y-2 bg-secondary-bg">
          <AlertTriangle className="w-8 h-8 text-amber-600" />
          <p className="text-sm font-bold text-finova-text">TradingView Chart Script Could Not Load</p>
          <p className="text-xs text-finova-muted max-w-md">
            Check browser network access or content-blocking extensions for s3.tradingview.com, or try switching to another supported symbol.
          </p>
        </div>
      ) : (
        <div
          ref={containerRef}
          className="tradingview-widget-container w-full"
          style={{ height: isFullscreen ? 'calc(100vh - 96px)' : '540px', minHeight: '540px' }}
        />
      )}
    </div>
  );
};
