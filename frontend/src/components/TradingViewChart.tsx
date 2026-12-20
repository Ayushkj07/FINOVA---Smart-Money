import React, { useEffect, useId, useRef, useState } from 'react';
import {
  Maximize2,
  Minimize2,
  AlertTriangle,
  Info,
  ExternalLink,
  RefreshCw,
  Loader2,
} from 'lucide-react';

declare global {
  interface Window {
    TradingView?: {
      widget: new (config: Record<string, any>) => {
        ready?: (cb: () => void) => void;
        remove?: () => void;
      };
    };
  }
}

let tvScriptLoadPromise: Promise<void> | null = null;

function loadTradingViewScript(): Promise<void> {
  if (typeof window === 'undefined') {
    return Promise.reject(new Error('Window unavailable'));
  }
  if (window.TradingView?.widget) {
    return Promise.resolve();
  }
  if (tvScriptLoadPromise) {
    return tvScriptLoadPromise;
  }

  tvScriptLoadPromise = new Promise<void>((resolve, reject) => {
    const existing = document.querySelector<HTMLScriptElement>('script[src="https://s3.tradingview.com/tv.js"]');
    if (existing) {
      if (window.TradingView?.widget) {
        resolve();
        return;
      }
      existing.addEventListener('load', () => resolve(), { once: true });
      existing.addEventListener('error', () => {
        tvScriptLoadPromise = null;
        reject(new Error('Failed to load TradingView tv.js script'));
      }, { once: true });
      return;
    }

    const script = document.createElement('script');
    script.src = 'https://s3.tradingview.com/tv.js';
    script.type = 'text/javascript';
    script.async = true;
    script.onload = () => {
      if (window.TradingView?.widget) {
        resolve();
      } else {
        tvScriptLoadPromise = null;
        reject(new Error('TradingView global missing after script load'));
      }
    };
    script.onerror = () => {
      tvScriptLoadPromise = null;
      reject(new Error('Network/CSP blocked https://s3.tradingview.com/tv.js'));
    };
    document.head.appendChild(script);
  });

  return tvScriptLoadPromise;
}

export interface TradingViewChartProps {
  symbol: string;
  interval: string;
  style: '1' | '2' | '3';
  studies: string[];
  exchangeLabel?: string;
}

type ChartStatus = 'LOADING' | 'READY' | 'TIMEOUT' | 'ERROR';

export const TradingViewChart: React.FC<TradingViewChartProps> = ({
  symbol,
  interval,
  style,
  studies,
  exchangeLabel,
}) => {
  const reactId = useId().replace(/:/g, '');
  const containerId = `finova_tv_${reactId}`;
  const wrapperRef = useRef<HTMLDivElement | null>(null);
  const hostRef = useRef<HTMLDivElement | null>(null);
  const [chartStatus, setChartStatus] = useState<ChartStatus>('LOADING');
  const [statusDetail, setStatusDetail] = useState<string>('');
  const [isFullscreen, setIsFullscreen] = useState(false);
  const [retryToken, setRetryToken] = useState(0);

  const studiesKey = studies.join('|');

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
    const host = hostRef.current;
    if (!host) return;

    let cancelled = false;
    let resizeObserver: ResizeObserver | null = null;
    let watchdogTimer: number | null = null;
    let frameLoadFallbackTimer: number | null = null;

    setChartStatus('LOADING');
    setStatusDetail('');
    host.innerHTML = '';

    const mountTarget = document.createElement('div');
    mountTarget.id = containerId;
    mountTarget.style.width = '100%';
    mountTarget.style.height = '100%';
    host.appendChild(mountTarget);

    const onWindowMessage = (evt: MessageEvent) => {
      if (cancelled) return;
      if (typeof evt.origin === 'string' && evt.origin.includes('tradingview')) {
        const raw = typeof evt.data === 'string' ? evt.data : JSON.stringify(evt.data || '');
        if (raw.includes('tv-widget-chart-ready') || raw.includes('widgetReady') || raw.includes('chart_ready')) {
          setChartStatus('READY');
          if (watchdogTimer) window.clearTimeout(watchdogTimer);
        }
      }
    };
    window.addEventListener('message', onWindowMessage);

    const initWidget = async () => {
      try {
        await loadTradingViewScript();
        if (cancelled || !hostRef.current) return;
        if (!window.TradingView?.widget) {
          setChartStatus('ERROR');
          setStatusDetail('TradingView widget constructor unavailable.');
          return;
        }

        const timezone = symbol.startsWith('NSE:') || symbol.startsWith('BSE:') ? 'Asia/Kolkata' : 'Etc/UTC';
        const widget = new window.TradingView.widget({
          autosize: true,
          symbol,
          interval,
          timezone,
          theme: 'light',
          style,
          locale: 'en',
          toolbar_bg: '#ffffff',
          enable_publishing: false,
          withdateranges: true,
          hide_side_toolbar: false,
          allow_symbol_change: true,
          details: true,
          calendar: false,
          studies: studiesKey ? studiesKey.split('|') : [],
          container_id: containerId,
        });

        widget.ready?.(() => {
          if (cancelled) return;
          setChartStatus('READY');
          if (watchdogTimer) window.clearTimeout(watchdogTimer);
        });

        // Fallback if tv.js iframe loads & paints cleanly even without ready postMessage
        const iframe = host.querySelector('iframe');
        if (iframe) {
          iframe.addEventListener('load', () => {
            frameLoadFallbackTimer = window.setTimeout(() => {
              if (!cancelled) setChartStatus((prev) => (prev === 'LOADING' ? 'READY' : prev));
            }, 3500);
          }, { once: true });
        }

        watchdogTimer = window.setTimeout(() => {
          if (cancelled) return;
          setChartStatus((prev) => {
            if (prev === 'LOADING') {
              setStatusDetail(
                `TradingView chart feed for ${symbol} did not finish streaming within 10s (this can happen when browser privacy blockers, firewalls, or exchange widget policies restrict third-party TradingView WebSocket feeds).`
              );
              return 'TIMEOUT';
            }
            return prev;
          });
        }, 10000);
      } catch (err: any) {
        if (!cancelled) {
          setChartStatus('ERROR');
          setStatusDetail(err?.message || 'Unable to load TradingView widget library.');
        }
      }
    };

    const startWhenMeasured = () => {
      if (cancelled) return;
      if (host.clientWidth > 0 && host.clientHeight > 0) {
        void initWidget();
      } else {
        resizeObserver = new ResizeObserver((entries) => {
          const rect = entries[0]?.contentRect;
          if (rect && rect.width > 0 && rect.height > 0) {
            resizeObserver?.disconnect();
            void initWidget();
          }
        });
        resizeObserver.observe(host);
      }
    };

    const raf = window.requestAnimationFrame(startWhenMeasured);

    return () => {
      cancelled = true;
      window.cancelAnimationFrame(raf);
      window.removeEventListener('message', onWindowMessage);
      resizeObserver?.disconnect();
      if (watchdogTimer) window.clearTimeout(watchdogTimer);
      if (frameLoadFallbackTimer) window.clearTimeout(frameLoadFallbackTimer);
      if (hostRef.current) hostRef.current.innerHTML = '';
    };
  }, [symbol, interval, style, studiesKey, containerId, retryToken]);

  const tvDirectUrl = `https://www.tradingview.com/chart/?symbol=${encodeURIComponent(symbol)}`;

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
            Interactive chart via official TradingView Widget.
          </span>
        </div>

        <div className="flex items-center gap-2">
          <a
            href={tvDirectUrl}
            target="_blank"
            rel="noreferrer"
            className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-xl border border-finova-border bg-white hover:bg-secondary-bg text-[11px] font-bold text-primary"
          >
            <span>TradingView</span>
            <ExternalLink className="w-3 h-3" />
          </a>
          <button
            type="button"
            onClick={() => setRetryToken((t) => t + 1)}
            className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-xl border border-finova-border bg-white hover:bg-secondary-bg text-[11px] font-bold text-finova-text"
            title="Reload Chart"
          >
            <RefreshCw className="w-3 h-3" />
            <span>Reload</span>
          </button>
          <button
            type="button"
            onClick={toggleFullscreen}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border border-finova-border bg-white hover:bg-secondary-bg text-[11px] font-bold text-finova-text"
          >
            {isFullscreen ? <Minimize2 className="w-3.5 h-3.5" /> : <Maximize2 className="w-3.5 h-3.5" />}
            <span>{isFullscreen ? 'Exit' : 'Fullscreen'}</span>
          </button>
        </div>
      </div>

      {(chartStatus === 'TIMEOUT' || chartStatus === 'ERROR') && (
        <div className="px-5 py-3 border-b border-amber-200 bg-amber-50 text-xs text-amber-900 flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-start gap-2 max-w-2xl">
            <AlertTriangle className="w-4 h-4 text-amber-700 flex-shrink-0 mt-0.5" />
            <span className="text-[11px]">
              <strong>Chart Connectivity Notice:</strong> {statusDetail}
            </span>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => setRetryToken((t) => t + 1)}
              className="px-3 py-1 rounded-lg bg-white border border-amber-300 text-[11px] font-bold text-amber-900 hover:bg-amber-100"
            >
              Retry Chart
            </button>
            <a
              href={tvDirectUrl}
              target="_blank"
              rel="noreferrer"
              className="px-3 py-1 rounded-lg bg-primary text-white text-[11px] font-bold inline-flex items-center gap-1"
            >
              Open Full Chart <ExternalLink className="w-3 h-3" />
            </a>
          </div>
        </div>
      )}

      <div
        className="relative w-full"
        style={{ height: isFullscreen ? 'calc(100vh - 96px)' : '540px', minHeight: '540px' }}
      >
        <div ref={hostRef} className="w-full h-full" />

        {chartStatus === 'LOADING' && (
          <div className="pointer-events-none absolute inset-x-0 top-3 flex justify-center z-10">
            <div className="px-4 py-2 rounded-full bg-white/95 border border-lavender-200 shadow-sm flex items-center gap-2 text-xs font-semibold text-finova-text">
              <Loader2 className="w-3.5 h-3.5 text-primary animate-spin" />
              <span>Loading TradingView chart for {symbol}...</span>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
