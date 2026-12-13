import React, { useState } from 'react';
import { NavLink, useNavigate } from 'react-router-dom';
import {
  LayoutDashboard,
  ArrowDownLeft,
  ArrowUpRight,
  PieChart,
  PiggyBank,
  HandCoins,
  Repeat,
  Sparkles,
  BarChart3,
  Layers,
  Shield,
  User,
  LogOut,
  Blocks,
  ShieldAlert,
  SearchCheck,
  UserCheck,
  Activity,
  GraduationCap,
  TrendingUp,
  HeartPulse,
  Target,
  Award,
  FileBarChart,
  Landmark,
  Bell,
  Flag,
  ChevronDown,
  ChevronRight,
  X,
} from 'lucide-react';
import { useAuth } from '../../contexts/AuthContext';
import { useLanguage } from '../../contexts/LanguageContext';

interface SidebarProps {
  isOpen?: boolean;
  onClose?: () => void;
}

export const Sidebar: React.FC<SidebarProps> = ({ isOpen = false, onClose }) => {
  const { logout, isAdmin } = useAuth();
  const { t } = useLanguage();
  const navigate = useNavigate();
  const [financesOpen, setFinancesOpen] = useState(true);
  const [protectionOpen, setProtectionOpen] = useState(true);

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  const navItemClass = ({ isActive }: { isActive: boolean }) =>
    `flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-semibold transition-all duration-150 ${
      isActive
        ? 'bg-lavender-100 text-primary-dark shadow-xs border border-lavender-200'
        : 'text-finova-muted hover:text-finova-text hover:bg-secondary-bg'
    }`;

  const handleNavClick = () => {
    if (onClose) onClose();
  };

  return (
    <>
      {isOpen && (
        <div
          className="fixed inset-0 z-40 bg-black/30 lg:hidden"
          onClick={onClose}
        />
      )}
      <aside
        className={`fixed lg:sticky top-0 left-0 z-50 lg:z-auto w-68 lg:w-64 flex-shrink-0 bg-white border-r border-finova-border flex flex-col justify-between h-screen overflow-y-auto p-4 select-none transition-transform duration-200 ${
          isOpen ? 'translate-x-0' : '-translate-x-full lg:translate-x-0'
        }`}
      >
        <div className="space-y-4">
          <div className="flex items-center justify-between px-2 pt-1">
            <div className="flex items-center gap-2.5 cursor-pointer" onClick={() => { navigate('/dashboard'); handleNavClick(); }}>
              <div className="w-9 h-9 rounded-2xl bg-primary flex items-center justify-center shadow-sm">
                <span className="text-white font-extrabold text-base tracking-wider">F</span>
              </div>
              <div>
                <div className="flex items-center gap-1.5">
                  <span className="font-extrabold text-sm tracking-tight text-finova-text">FINOVA</span>
                  <span className="text-[10px] font-bold px-1.5 py-0.5 rounded-md bg-sage-100 text-sage-700">2.0</span>
                </div>
                <p className="text-[10px] text-finova-muted font-medium">Investor Intelligence</p>
              </div>
            </div>
            {onClose && (
              <button onClick={onClose} className="lg:hidden p-1.5 rounded-lg text-finova-muted hover:bg-secondary-bg">
                <X className="w-4 h-4" />
              </button>
            )}
          </div>

          <nav className="space-y-1">
            <NavLink to="/dashboard" onClick={handleNavClick} className={navItemClass}>
              <LayoutDashboard className="w-4 h-4" />
              <span>{t('nav.dashboard')}</span>
            </NavLink>

            <button
              type="button"
              onClick={() => setFinancesOpen((v) => !v)}
              className="w-full flex items-center justify-between px-3 py-2 text-[11px] font-bold uppercase tracking-wider text-finova-muted hover:text-finova-text"
            >
              <span>{t('nav.myFinances')}</span>
              {financesOpen ? <ChevronDown className="w-3.5 h-3.5" /> : <ChevronRight className="w-3.5 h-3.5" />}
            </button>
            {financesOpen && (
              <div className="pl-2 space-y-0.5">
                <NavLink to="/income" onClick={handleNavClick} className={navItemClass}>
                  <ArrowDownLeft className="w-3.5 h-3.5 text-finova-success" />
                  <span>{t('nav.income')}</span>
                </NavLink>
                <NavLink to="/expenses" onClick={handleNavClick} className={navItemClass}>
                  <ArrowUpRight className="w-3.5 h-3.5 text-finova-danger" />
                  <span>{t('nav.expenses')}</span>
                </NavLink>
                <NavLink to="/budgets" onClick={handleNavClick} className={navItemClass}>
                  <PieChart className="w-3.5 h-3.5" />
                  <span>{t('nav.budgets')}</span>
                </NavLink>
                <NavLink to="/savings" onClick={handleNavClick} className={navItemClass}>
                  <PiggyBank className="w-3.5 h-3.5" />
                  <span>{t('nav.savings')}</span>
                </NavLink>
                <NavLink to="/debts" onClick={handleNavClick} className={navItemClass}>
                  <HandCoins className="w-3.5 h-3.5" />
                  <span>{t('nav.debts')}</span>
                </NavLink>
                <NavLink to="/subscriptions" onClick={handleNavClick} className={navItemClass}>
                  <Repeat className="w-3.5 h-3.5" />
                  <span>{t('nav.subscriptions')}</span>
                </NavLink>
                <NavLink to="/advanced" onClick={handleNavClick} className={navItemClass}>
                  <Layers className="w-3.5 h-3.5" />
                  <span>{t('nav.advanced')}</span>
                </NavLink>
              </div>
            )}

            <NavLink to="/learning-assistant" onClick={handleNavClick} className={navItemClass}>
              <Sparkles className="w-4 h-4 text-primary" />
              <span className="flex-1">{t('nav.aiAssistant')}</span>
              <span className="text-[9px] font-bold px-1.5 py-0.5 rounded bg-primary text-white">AI</span>
            </NavLink>
            <NavLink to="/ai" onClick={handleNavClick} className={navItemClass}>
              <Sparkles className="w-3.5 h-3.5 text-finova-success" />
              <span>Personal Budget AI</span>
            </NavLink>

            <button
              type="button"
              onClick={() => setProtectionOpen((v) => !v)}
              className="w-full flex items-center justify-between px-3 pt-2 pb-1 text-[11px] font-bold uppercase tracking-wider text-finova-muted hover:text-finova-text"
            >
              <span>{t('nav.investorProtection')}</span>
              {protectionOpen ? <ChevronDown className="w-3.5 h-3.5" /> : <ChevronRight className="w-3.5 h-3.5" />}
            </button>
            {protectionOpen && (
              <div className="pl-2 space-y-0.5">
                <NavLink to="/investor-protection/scam-detector" onClick={handleNavClick} className={navItemClass}>
                  <ShieldAlert className="w-3.5 h-3.5 text-finova-danger" />
                  <span>{t('nav.scamDetector')}</span>
                </NavLink>
                <NavLink to="/investor-protection/misinformation" onClick={handleNavClick} className={navItemClass}>
                  <SearchCheck className="w-3.5 h-3.5 text-primary" />
                  <span>{t('nav.misinformation')}</span>
                </NavLink>
                <NavLink to="/investor-protection/finfluencer" onClick={handleNavClick} className={navItemClass}>
                  <UserCheck className="w-3.5 h-3.5 text-amber-600" />
                  <span>{t('nav.finfluencer')}</span>
                </NavLink>
                <NavLink to="/investor-protection/risk-analyzer" onClick={handleNavClick} className={navItemClass}>
                  <Activity className="w-3.5 h-3.5 text-primary" />
                  <span>{t('nav.riskAnalyzer')}</span>
                </NavLink>
                <NavLink to="/investor-protection/report" onClick={handleNavClick} className={navItemClass}>
                  <Flag className="w-3.5 h-3.5 text-finova-danger" />
                  <span>{t('nav.reportScam')}</span>
                </NavLink>
              </div>
            )}

            <div className="pt-2 space-y-0.5">
              <NavLink to="/learning-hub" onClick={handleNavClick} className={navItemClass}>
                <GraduationCap className="w-4 h-4 text-primary" />
                <span>{t('nav.learningHub')}</span>
              </NavLink>
              <NavLink to="/virtual-trading" onClick={handleNavClick} className={navItemClass}>
                <TrendingUp className="w-4 h-4 text-finova-success" />
                <span>{t('nav.virtualTrading')}</span>
              </NavLink>
              <NavLink to="/financial-health" onClick={handleNavClick} className={navItemClass}>
                <HeartPulse className="w-4 h-4 text-primary" />
                <span>{t('nav.financialHealth')}</span>
              </NavLink>
              <NavLink to="/goal-planner" onClick={handleNavClick} className={navItemClass}>
                <Target className="w-4 h-4 text-finova-success" />
                <span>{t('nav.goalPlanner')}</span>
              </NavLink>
              <NavLink to="/knowledge-assessment" onClick={handleNavClick} className={navItemClass}>
                <Award className="w-4 h-4 text-primary" />
                <span>{t('nav.assessment')}</span>
              </NavLink>
              <NavLink to="/financial-reports" onClick={handleNavClick} className={navItemClass}>
                <FileBarChart className="w-4 h-4 text-primary" />
                <span>{t('nav.reports')}</span>
              </NavLink>
              <NavLink to="/analytics" onClick={handleNavClick} className={navItemClass}>
                <BarChart3 className="w-4 h-4" />
                <span>{t('nav.analytics')}</span>
              </NavLink>
              <NavLink to="/investor-awareness" onClick={handleNavClick} className={navItemClass}>
                <Landmark className="w-4 h-4 text-sage-700" />
                <span>{t('nav.awareness')}</span>
              </NavLink>
              <NavLink to="/notifications" onClick={handleNavClick} className={navItemClass}>
                <Bell className="w-4 h-4 text-primary" />
                <span>{t('nav.notifications')}</span>
              </NavLink>
              <NavLink to="/settings/connected-apps" onClick={handleNavClick} className={navItemClass}>
                <Blocks className="w-4 h-4 text-primary" />
                <span>{t('nav.connectedApps')}</span>
              </NavLink>
            </div>

            {isAdmin && (
              <div className="pt-2">
                <NavLink to="/admin" onClick={handleNavClick} className={navItemClass}>
                  <Shield className="w-4 h-4 text-primary" />
                  <span>{t('nav.admin')}</span>
                </NavLink>
              </div>
            )}
          </nav>
        </div>

        <div className="pt-3 mt-4 border-t border-finova-border space-y-1">
          <NavLink to="/profile" onClick={handleNavClick} className={navItemClass}>
            <User className="w-4 h-4" />
            <span>{t('nav.settings')}</span>
          </NavLink>
          <button
            onClick={handleLogout}
            className="w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-semibold text-finova-danger hover:bg-red-50 transition-all"
          >
            <LogOut className="w-4 h-4" />
            <span>{t('nav.signOut')}</span>
          </button>
        </div>
      </aside>
    </>
  );
};
