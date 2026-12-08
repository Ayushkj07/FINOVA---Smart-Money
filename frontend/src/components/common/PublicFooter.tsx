import React from 'react';
import { Link } from 'react-router-dom';

interface PublicFooterProps {
  compact?: boolean;
}

export const PublicFooter: React.FC<PublicFooterProps> = ({ compact = false }) => {
  if (compact) {
    return (
      <footer className="mt-8 pb-6 text-center text-xs text-finova-muted">
        <div className="flex flex-wrap items-center justify-center gap-x-5 gap-y-2">
          <span>© 2026 FINOVA</span>
          <Link to="/" className="hover:text-primary transition-colors font-medium">
            Home
          </Link>
          <Link to="/privacy-policy" className="hover:text-primary transition-colors font-medium">
            Privacy Policy
          </Link>
          <Link to="/terms" className="hover:text-primary transition-colors font-medium">
            Terms of Service
          </Link>
        </div>
      </footer>
    );
  }

  return (
    <footer className="bg-white border-t border-finova-border py-12">
      <div className="max-w-7xl mx-auto px-6 flex flex-col sm:flex-row items-center justify-between gap-6">
        <div className="flex flex-wrap items-center justify-center sm:justify-start gap-3">
          <Link to="/" className="flex items-center gap-2.5 group">
            <div className="w-8 h-8 rounded-xl bg-primary flex items-center justify-center">
              <span className="text-white font-black text-sm">F</span>
            </div>
            <span className="font-extrabold text-base text-finova-text group-hover:text-primary transition-colors">
              FINOVA
            </span>
          </Link>
          <span className="text-xs text-finova-muted">© 2026 FINOVA Platform. All rights reserved.</span>
        </div>

        <nav
          aria-label="Public footer navigation"
          className="flex flex-wrap items-center justify-center gap-6 text-xs text-finova-muted font-medium"
        >
          <span>Personal Finance Platform</span>
          <Link to="/privacy-policy" className="hover:text-primary transition-colors">
            Privacy Policy
          </Link>
          <Link to="/terms" className="hover:text-primary transition-colors">
            Terms of Service
          </Link>
          <Link to="/login" className="hover:text-primary transition-colors">
            Sign In
          </Link>
        </nav>
      </div>
    </footer>
  );
};
