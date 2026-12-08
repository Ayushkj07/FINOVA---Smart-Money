import React from 'react';
import { Link } from 'react-router-dom';
import { AlertCircle, Mail } from 'lucide-react';
import { PublicLegalLayout } from '../components/common/PublicLegalLayout';

export const TermsOfServicePage: React.FC = () => {
  return (
    <PublicLegalLayout
      badge="Terms & Conditions"
      title="FINOVA Terms of Service"
      subtitle="The terms governing your access to and use of the FINOVA personal finance platform."
      lastUpdated="December 8, 2026"
    >
      <section className="space-y-3">
        <h2 className="text-lg font-extrabold text-finova-text">1. Acceptance of Terms</h2>
        <p className="text-finova-muted">
          By accessing or using FINOVA, creating an account, or signing in with Google, you agree to be bound by these
          Terms of Service and acknowledge our{' '}
          <Link to="/privacy-policy" className="text-primary font-semibold hover:underline">
            Privacy Policy
          </Link>
          . If you do not agree to these Terms, please do not use FINOVA.
        </p>
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-extrabold text-finova-text">2. Description of Service</h2>
        <p className="text-finova-muted">
          FINOVA provides personal finance management tools for students and individuals, including income and expense
          tracking, category budgets, savings goals, peer debt and bill-split tracking, subscription reminders, report
          exports, optional Google Workspace integrations (Calendar, Sheets, Drive, Gmail), and an educational AI
          financial assistant.
        </p>
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-extrabold text-finova-text">3. Account Responsibilities &amp; Security</h2>
        <ul className="list-disc pl-5 space-y-2 text-finova-muted">
          <li>
            You agree to provide accurate account information during registration and keep your email address current so
            verification codes and security notices can be delivered.
          </li>
          <li>
            You are responsible for maintaining the confidentiality of your password, OTP verification codes, and device
            sessions, and for all activity conducted under your account.
          </li>
          <li>
            You agree to notify us promptly using the contact information below if you suspect unauthorized access to
            your account.
          </li>
        </ul>
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-extrabold text-finova-text">4. Acceptable Use</h2>
        <p className="text-finova-muted">You may use FINOVA only for lawful personal financial tracking. You agree not to:</p>
        <ul className="list-disc pl-5 space-y-2 text-finova-muted">
          <li>Attempt to access accounts, APIs, or data belonging to other users, or bypass authentication controls.</li>
          <li>
            Abuse email verification, OTP, AI assistant, or Google integration endpoints through automated scraping,
            spamming, or excessive traffic.
          </li>
          <li>Upload malicious code, harmful payloads, or unlawful, fraudulent, or infringing content.</li>
          <li>Reverse engineer, disrupt, or overload FINOVA servers or third-party connected services.</li>
        </ul>
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-extrabold text-finova-text">
          5. Educational &amp; Informational Purpose Only (Not Financial Advice)
        </h2>
        <div className="p-4 rounded-2xl bg-amber-50/70 border border-amber-200 flex items-start gap-3">
          <AlertCircle className="w-5 h-5 text-finova-warning flex-shrink-0 mt-0.5" />
          <p className="text-xs sm:text-sm text-finova-text leading-relaxed">
            FINOVA calculators, Financial Health Scores, budget alerts, charts, and AI Assistant responses provide
            estimates and financial habit guidance for <strong>educational and informational purposes only</strong>.
            FINOVA is not a bank, broker, registered investment advisor, tax professional, or licensed financial
            fiduciary. Nothing in FINOVA constitutes professional financial, investment, tax, or legal advice, and
            projections do not guarantee any financial outcome.
          </p>
        </div>
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-extrabold text-finova-text">6. Service Availability, Changes &amp; Limitations</h2>
        <ul className="list-disc pl-5 space-y-2 text-finova-muted">
          <li>
            FINOVA is provided on a best-effort basis without any uptime SLA or guarantee of uninterrupted availability.
            Features rely on third-party infrastructure and APIs (including cloud hosting, managed databases, Resend,
            Google APIs, and Google Gemini) that may experience downtime or rate limits.
          </li>
          <li>
            Because FINOVA records financial entries you manually enter rather than connecting directly to bank accounts,
            accuracy of dashboards and calculations depends on the completeness and accuracy of the entries you provide.
          </li>
          <li>
            We may modify, update, suspend, or discontinue any feature at any time. You are encouraged to keep your own
            backups of important records (for example, by exporting reports from the Analytics page).
          </li>
        </ul>
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-extrabold text-finova-text">7. Account Termination</h2>
        <p className="text-finova-muted">
          You may stop using FINOVA at any time and disconnect Google integrations from Settings. We reserve the right
          to suspend, restrict, or terminate accounts that violate these Terms, abuse platform resources, or pose a
          security risk. You can request account deletion through the support contact below.
        </p>
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-extrabold text-finova-text">
          8. Intellectual Property &amp; Liability Limitations
        </h2>
        <ul className="list-disc pl-5 space-y-2 text-finova-muted">
          <li>
            <strong className="text-finova-text">Intellectual Property:</strong> All FINOVA branding, software code,
            user-interface designs, and visual components are protected by applicable intellectual property laws. You
            retain ownership of the personal financial entries and content you submit to FINOVA, and you grant us a
            limited license to process and display that content solely to operate the service for you.
          </li>
          <li>
            <strong className="text-finova-text">Disclaimer of Warranties:</strong> To the maximum extent permitted by
            law, FINOVA is provided &ldquo;AS IS&rdquo; and &ldquo;AS AVAILABLE&rdquo; without warranties of any kind,
            whether express or implied.
          </li>
          <li>
            <strong className="text-finova-text">Limitation of Liability:</strong> To the maximum extent permitted by
            applicable law, FINOVA and its operators shall not be liable for any indirect, incidental, consequential, or
            special damages, or for financial decisions, missed payments, or loss of data arising out of your use of or
            inability to use the service.
          </li>
        </ul>
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-extrabold text-finova-text">9. Governing Law &amp; Contact Information</h2>
        <p className="text-finova-muted">
          These Terms shall be governed by and construed in accordance with the laws of{' '}
          <strong className="text-finova-text">[Your Jurisdiction / State and Country]</strong>, without regard to
          conflict-of-law principles. We may revise these Terms periodically by updating the &ldquo;Last Updated&rdquo;
          date above.
        </p>

        <div className="p-5 rounded-2xl bg-secondary-bg border border-finova-border flex items-start gap-3 mt-3">
          <Mail className="w-5 h-5 text-primary flex-shrink-0 mt-0.5" />
          <div className="text-xs sm:text-sm">
            <p className="font-bold text-finova-text">Legal &amp; Support Contact</p>
            <p className="text-finova-muted mt-1">
              Questions about these Terms of Service or account termination can be sent to:{' '}
              <span className="font-semibold text-primary">[support@yourdomain.com]</span>{' '}
              <span className="text-xs text-finova-muted">(replace with your real support email)</span>
            </p>
          </div>
        </div>
      </section>
    </PublicLegalLayout>
  );
};
