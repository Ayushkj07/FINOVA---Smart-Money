import React, { useEffect, useState } from 'react';
import { ShieldCheck, ExternalLink, AlertTriangle, Scale, PhoneCall } from 'lucide-react';
import { educationApi, getApiErrorMessage } from '../services/api';

export const AwarenessCentrePage: React.FC = () => {
  const [category, setCategory] = useState('ALL');
  const [resources, setResources] = useState<any[]>([]);
  const [error, setError] = useState<string | null>(null);

  const load = async (cat: string) => {
    setError(null);
    try {
      const res = await educationApi.getAwareness(cat);
      setResources(res.data || []);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Unable to load investor awareness resources.'));
    }
  };

  useEffect(() => {
    load('ALL');
  }, []);

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      <div className="bg-white rounded-3xl p-6 sm:p-8 border border-finova-border shadow-sm">
        <span className="text-[11px] font-bold px-2.5 py-1 rounded-lg bg-lavender-100 text-primary uppercase tracking-wider">
          Module B • Feature 8
        </span>
        <h1 className="text-2xl font-extrabold text-finova-text mt-2">SEBI & RBI Investor Awareness Centre</h1>
        <p className="text-xs text-finova-muted mt-1 max-w-3xl">
          Verified Indian regulatory awareness covering investor rights, responsibilities, fraud red flags, unregistered advisory warnings, SEBI SCORES 2.0, SMART ODR, and RBI Kehta Hai portals.
        </p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div className="bg-white rounded-3xl p-5 border border-finova-border shadow-sm space-y-2">
          <Scale className="w-6 h-6 text-primary" />
          <h3 className="text-sm font-bold text-finova-text">Your Investor Rights</h3>
          <p className="text-xs text-finova-muted leading-relaxed">
            Right to transparent fee disclosures, timely contract notes, asset segregation by brokers, and redressal on SEBI SCORES & SMART ODR.
          </p>
        </div>
        <div className="bg-white rounded-3xl p-5 border border-finova-border shadow-sm space-y-2">
          <AlertTriangle className="w-6 h-6 text-amber-600" />
          <h3 className="text-sm font-bold text-finova-text">Unregistered Advisory Warning</h3>
          <p className="text-xs text-finova-muted leading-relaxed">
            Verify IA/RA registration numbers independently on SEBI’s portal before paying fees or acting on Telegram/WhatsApp tips.
          </p>
        </div>
        <div className="bg-white rounded-3xl p-5 border border-finova-border shadow-sm space-y-2">
          <PhoneCall className="w-6 h-6 text-finova-danger" />
          <h3 className="text-sm font-bold text-finova-text">Emergency Fraud Helpline: 1930</h3>
          <p className="text-xs text-finova-muted leading-relaxed">
            In case of UPI, bank, or cloned-trading-app fraud, call 1930 immediately or file at cybercrime.gov.in to freeze suspect accounts.
          </p>
        </div>
      </div>

      <div className="flex flex-wrap gap-2">
        {['ALL', 'SEBI_RIGHTS', 'UNREGISTERED_ADVISORY', 'SCORES_GUIDANCE', 'SEBI_FRAUD', 'RBI_AWARENESS'].map((c) => (
          <button
            key={c}
            onClick={() => {
              setCategory(c);
              load(c);
            }}
            className={`px-3.5 py-1.5 rounded-xl text-xs font-semibold border ${
              category === c
                ? 'bg-primary text-white border-primary'
                : 'bg-white text-finova-muted border-finova-border hover:text-finova-text'
            }`}
          >
            {c.replace(/_/g, ' ')}
          </button>
        ))}
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {error && (
          <div className="md:col-span-2 p-3.5 rounded-2xl bg-red-50 border border-red-200 text-xs text-finova-danger font-medium">
            {error}
          </div>
        )}
        {resources.map((r) => (
          <a
            key={r.id}
            href={r.officialUrl}
            target="_blank"
            rel="noreferrer"
            className="bg-white rounded-3xl p-6 border border-finova-border hover:border-primary shadow-sm transition-all flex flex-col justify-between gap-4"
          >
            <div className="space-y-2">
              <div className="flex items-center justify-between gap-2">
                <span className="text-[10px] font-bold px-2.5 py-0.5 rounded-lg bg-lavender-50 text-primary">
                  {r.officialSource}
                </span>
                <ExternalLink className="w-4 h-4 text-primary" />
              </div>
              <h3 className="text-sm font-bold text-finova-text">{r.title}</h3>
              <p className="text-xs text-finova-muted leading-relaxed">{r.summary}</p>
            </div>
            <div className="flex items-center gap-1.5 text-[11px] font-semibold text-sage-700">
              <ShieldCheck className="w-4 h-4" />
              <span>{r.officialUrl}</span>
            </div>
          </a>
        ))}
      </div>
    </div>
  );
};
