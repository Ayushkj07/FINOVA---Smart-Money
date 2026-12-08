import React from 'react';
import { Link, useLocation } from 'react-router-dom';
import { ArrowLeft, ArrowRight } from 'lucide-react';
import { PublicFooter } from './PublicFooter';

interface PublicLegalLayoutProps {
  badge: string;
  title: string;
  subtitle: string;
  lastUpdated: string;
  children: React.ReactNode;
}

export const PublicLegalLayout: React.FC<PublicLegalLayoutProps> = ({
  badge,
  title,
  subtitle,
  lastUpdated,
  children,
}) => {
  const location = useLocation();
  const isPrivacy = location.pathname === '/privacy-policy';
  const isTerms = location.pathname === '/terms';

  return (
    <div className="min-h-screen flex flex-col bg-secondary-bg text-finova-text selection:bg-lavender-100 selection:text-primary">
      <header className="sticky top-0 z-50 bg-white/95 backdrop-blur-sm border-b border-finova-border">
        <div className="max-w-7xl mx-auto px-6 h-20 flex items-center justify-between gap-4">
          <Link to="/" className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-2xl bg-primary flex items-center justify-center shadow-sm">
              <span className="text-white font-extrabold text-xl tracking-wider">F</span>
            </div>
            <div>
              <span className="font-extrabold text-xl tracking-tight text-finova-text">FINOVA</span>
              <span className="block text-[10px] text-finova-muted font-medium -mt-1">
                Smart Money. Smarter Future.
              </span>
            </div>
          </Link>

          <nav className="hidden sm:flex items-center gap-6 text-sm font-semibold">
            <Link
              to="/privacy-policy"
              className={`transition-colors ${
                isPrivacy ? 'text-primary font-bold' : 'text-finova-muted hover:text-primary'
              }`}
            >
              Privacy Policy
            </Link>
            <Link
              to="/terms"
              className={`transition-colors ${
                isTerms ? 'text-primary font-bold' : 'text-finova-muted hover:text-primary'
              }`}
            >
              Terms of Service
            </Link>
          </nav>

          <div className="flex items-center gap-3">
            <Link
              to="/login"
              className="text-sm font-bold text-finova-text hover:text-primary px-3 py-2 transition-colors"
            >
              Sign In
            </Link>
            <Link
              to="/register"
              className="inline-flex items-center gap-1.5 bg-primary hover:bg-primary-dark text-white text-sm font-bold px-4 py-2.5 rounded-xl transition-all shadow-sm shadow-primary/20"
            >
              <span className="hidden sm:inline">Get Started</span>
              <span className="sm:hidden">Join</span>
              <ArrowRight className="w-4 h-4" />
            </Link>
          </div>
        </div>
      </header>

      <main className="flex-1 py-12 px-4 sm:px-6">
        <div className="max-w-4xl mx-auto">
          <div className="mb-6">
            <Link
              to="/"
              className="inline-flex items-center gap-1.5 text-xs font-semibold text-finova-muted hover:text-primary transition-colors"
            >
              <ArrowLeft className="w-3.5 h-3.5" />
              <span>Back to FINOVA Home</span>
            </Link>
          </div>

          <article className="bg-white rounded-3xl border border-finova-border shadow-card p-6 sm:p-10 md:p-12">
            <header className="pb-8 border-b border-finova-border">
              <span className="inline-flex items-center px-3 py-1 rounded-full bg-lavender-100 text-primary-dark text-xs font-bold border border-lavender-200">
                {badge}
              </span>
              <h1 className="text-3xl sm:text-4xl font-extrabold text-finova-text tracking-tight mt-4">
                {title}
              </h1>
              <p className="text-sm sm:text-base text-finova-muted leading-relaxed mt-3 max-w-2xl">
                {subtitle}
              </p>
              <p className="text-xs text-finova-muted font-medium mt-4">
                Last Updated: <span className="text-finova-text font-semibold">{lastUpdated}</span>
              </p>
            </header>

            <div className="mt-8 space-y-8 text-sm text-finova-text leading-relaxed">{children}</div>
          </article>
        </div>
      </main>

      <PublicFooter />
    </div>
  );
};
