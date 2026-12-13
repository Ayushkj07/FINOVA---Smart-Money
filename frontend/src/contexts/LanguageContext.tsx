import React, { createContext, useContext, useState, useEffect } from 'react';
import { preferencesApi } from '../services/api';

export type SupportedLang = 'en' | 'hi' | 'mr';

interface LanguageContextType {
  language: SupportedLang;
  setLanguage: (lang: SupportedLang) => Promise<void>;
  t: (key: string, fallback?: string) => string;
}

const TRANSLATIONS: Record<SupportedLang, Record<string, string>> = {
  en: {
    'nav.dashboard': 'Dashboard',
    'nav.myFinances': 'My Finances',
    'nav.income': 'Income & Earnings',
    'nav.expenses': 'Expenses & Outflows',
    'nav.budgets': 'Smart Budgets',
    'nav.savings': 'Savings Goals',
    'nav.debts': 'Debts & Loans',
    'nav.subscriptions': 'Subscriptions',
    'nav.aiAssistant': 'AI Financial Assistant',
    'nav.investorProtection': 'Investor Protection',
    'nav.scamDetector': 'Scam Detector',
    'nav.misinformation': 'Misinformation Checker',
    'nav.finfluencer': 'Finfluencer Checker',
    'nav.riskAnalyzer': 'Investment Risk Analyzer',
    'nav.reportScam': 'Report Scam / Feedback',
    'nav.learningHub': 'Learning Hub',
    'nav.virtualTrading': 'Virtual Trading',
    'nav.financialHealth': 'Financial Health',
    'nav.goalPlanner': 'Goal Planner',
    'nav.assessment': 'Knowledge Assessment',
    'nav.reports': 'Financial Reports',
    'nav.awareness': 'Investor Awareness',
    'nav.notifications': 'Notifications',
    'nav.settings': 'Settings & Profile',
    'nav.connectedApps': 'Connected Apps',
    'nav.admin': 'Admin Portal',
    'nav.signOut': 'Sign Out',
    'nav.advanced': 'Splits, Journal & Challenges',
    'nav.analytics': 'Analytics & Exports',
    'nav.askAi': 'Ask FINOVA AI',
    'common.welcome': 'Welcome back',
    'common.loading': 'Loading...',
    'common.retry': 'Retry',
    'common.educationalOnly': 'Educational & Evidence-Based Assessment — Does not constitute regulated financial or legal advice.',
  },
  hi: {
    'nav.dashboard': 'डैशबोर्ड',
    'nav.myFinances': 'मेरा वित्त',
    'nav.income': 'आय और कमाई',
    'nav.expenses': 'खर्च और निकासी',
    'nav.budgets': 'स्मार्ट बजट',
    'nav.savings': 'बचत लक्ष्य',
    'nav.debts': 'कर्ज और उधार',
    'nav.subscriptions': 'सब्सक्रिप्शन',
    'nav.aiAssistant': 'AI वित्तीय सहायक',
    'nav.investorProtection': 'निवेशक सुरक्षा',
    'nav.scamDetector': 'स्कैम डिटेक्टर',
    'nav.misinformation': 'तथ्य जांच (Misinformation)',
    'nav.finfluencer': 'फिनफ्लुएंसर जांच',
    'nav.riskAnalyzer': 'जोखिम विश्लेषक',
    'nav.reportScam': 'स्कैम / प्रतिक्रिया रिपोर्ट',
    'nav.learningHub': 'लर्निंग हब',
    'nav.virtualTrading': 'वर्चुअल ट्रेडिंग',
    'nav.financialHealth': 'वित्तीय स्वास्थ्य स्कोर',
    'nav.goalPlanner': 'स्मार्ट लक्ष्य योजना',
    'nav.assessment': 'निवेश ज्ञान परीक्षा',
    'nav.reports': 'वित्तीय रिपोर्ट',
    'nav.awareness': 'SEBI निवेशक जागरूकता',
    'nav.notifications': 'सूचनाएं और अलर्ट',
    'nav.settings': 'सेटिंग्स और प्रोफ़ाइल',
    'nav.connectedApps': 'कनेक्टेड ऐप्स',
    'nav.admin': 'एडमिन पोर्टल',
    'nav.signOut': 'साइन आउट',
    'nav.advanced': 'स्प्लिट्स, जर्नल और चैलेंज',
    'nav.analytics': 'एनालिटिक्स और एक्सपोर्ट',
    'nav.askAi': 'FINOVA AI से पूछें',
    'common.welcome': 'वापसी पर स्वागत है',
    'common.loading': 'लोड हो रहा है...',
    'common.retry': 'पुनः प्रयास करें',
    'common.educationalOnly': 'शैक्षिक एवं साक्ष्य-आधारित आकलन — यह प्रमाणित वित्तीय या कानूनी सलाह नहीं है।',
  },
  mr: {
    'nav.dashboard': 'डॅशबोर्ड',
    'nav.myFinances': 'माझे वित्त',
    'nav.income': 'उत्पन्न आणि कमाई',
    'nav.expenses': 'खर्च आणि व्यवहार',
    'nav.budgets': 'स्मार्ट बजेट',
    'nav.savings': 'बचत उद्दिष्टे',
    'nav.debts': 'कर्ज आणि देणी',
    'nav.subscriptions': 'सबस्क्रिप्शन्स',
    'nav.aiAssistant': 'AI आर्थिक सहाय्यक',
    'nav.investorProtection': 'गुंतवणूकदार संरक्षण',
    'nav.scamDetector': 'स्कॅम डिटेक्टर',
    'nav.misinformation': 'माहिती पडताळणी',
    'nav.finfluencer': 'फिनफ्लुएन्सर तपासणी',
    'nav.riskAnalyzer': 'जोखीम विश्लेषक',
    'nav.reportScam': 'तक्रार / अभिप्राय नोंदवा',
    'nav.learningHub': 'लर्निंग हब',
    'nav.virtualTrading': 'व्हर्च्युअल ट्रेडिंग',
    'nav.financialHealth': 'आर्थिक आरोग्य स्कोर',
    'nav.goalPlanner': 'स्मार्ट ध्येय नियोजक',
    'nav.assessment': 'गुंतवणूक ज्ञान चाचणी',
    'nav.reports': 'आर्थिक अहवाल',
    'nav.awareness': 'SEBI गुंतवणूकदार जागृती',
    'nav.notifications': 'सूचना आणि अलर्ट',
    'nav.settings': 'सेटिंग्ज आणि प्रोफाइल',
    'nav.connectedApps': 'कनेक्टेड अ‍ॅप्स',
    'nav.admin': 'अ‍ॅडमिन पोर्टल',
    'nav.signOut': 'साइन आउट',
    'nav.advanced': 'स्प्लिट्स आणि जर्नल',
    'nav.analytics': 'अ‍ॅनालिटिक्स व एक्सपोर्ट',
    'nav.askAi': 'FINOVA AI ला विचारा',
    'common.welcome': 'पुन्हा स्वागत आहे',
    'common.loading': 'लोड होत आहे...',
    'common.retry': 'पुन्हा प्रयत्न करा',
    'common.educationalOnly': 'शैक्षणिक व पुराव्यावर आधारित मूल्यमापन — हा अधिकृत आर्थिक किंवा कायदेशीर सल्ला नाही.',
  },
};

const LanguageContext = createContext<LanguageContextType | undefined>(undefined);

export const LanguageProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [language, setLangState] = useState<SupportedLang>(() => {
    const saved = localStorage.getItem('finova_language');
    return saved === 'hi' || saved === 'mr' ? saved : 'en';
  });

  useEffect(() => {
    const token = localStorage.getItem('finova_token');
    if (!token) return;
    preferencesApi.get()
      .then((res) => {
        const l = res.data?.language;
        if (l === 'en' || l === 'hi' || l === 'mr') {
          setLangState(l);
          localStorage.setItem('finova_language', l);
        }
      })
      .catch(() => {});
  }, []);

  const setLanguage = async (lang: SupportedLang) => {
    setLangState(lang);
    localStorage.setItem('finova_language', lang);
    const token = localStorage.getItem('finova_token');
    if (token) {
      try {
        const current = await preferencesApi.get();
        await preferencesApi.update({ ...current.data, language: lang });
      } catch {
        // Keep local preference if offline
      }
    }
  };

  const t = (key: string, fallback?: string): string => {
    return TRANSLATIONS[language]?.[key] || TRANSLATIONS.en[key] || fallback || key;
  };

  return (
    <LanguageContext.Provider value={{ language, setLanguage, t }}>
      {children}
    </LanguageContext.Provider>
  );
};

export const useLanguage = () => {
  const ctx = useContext(LanguageContext);
  if (!ctx) {
    throw new Error('useLanguage must be used within LanguageProvider');
  }
  return ctx;
};
