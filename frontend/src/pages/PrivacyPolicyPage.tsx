import React from 'react';
import { Link } from 'react-router-dom';
import { ShieldCheck, Mail } from 'lucide-react';
import { PublicLegalLayout } from '../components/common/PublicLegalLayout';

export const PrivacyPolicyPage: React.FC = () => {
  return (
    <PublicLegalLayout
      badge="Legal & Privacy"
      title="FINOVA Privacy Policy"
      subtitle="How FINOVA collects, uses, stores, and protects your account and personal finance information."
      lastUpdated="December 8, 2026"
    >
      <section className="space-y-3">
        <h2 className="text-lg font-extrabold text-finova-text">1. Overview & What FINOVA Does</h2>
        <p className="text-finova-muted">
          FINOVA (&ldquo;FINOVA&rdquo;, &ldquo;we&rdquo;, &ldquo;our&rdquo;) is a personal finance management web
          application built for students and individuals. FINOVA helps you record income and expenses, set monthly
          budgets, track savings goals and peer debts, monitor recurring subscriptions, split shared expenses, keep a
          financial journal, and generate analytics or educational AI budgeting insights.
        </p>
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-extrabold text-finova-text">2. Information We Collect</h2>
        <p className="text-finova-muted">
          We collect only the information needed to create your account and provide the personal finance features you
          choose to use:
        </p>
        <ul className="list-disc pl-5 space-y-2 text-finova-muted">
          <li>
            <strong className="text-finova-text">Account &amp; Profile Details:</strong> Full name, email address,
            password hash (for email/password accounts), college or university name, student status, preferred currency,
            monthly allowance, financial goal summary, timezone, notification preferences, optional phone number, and
            avatar URL.
          </li>
          <li>
            <strong className="text-finova-text">Financial &amp; Planning Records You Enter:</strong> Income entries,
            expense entries (titles, amounts, categories, dates, payment methods such as Cash, UPI, Card, or Bank
            Transfer, notes, recurrence settings, and optional receipt URLs/files), monthly budgets and category limits,
            savings goals and contribution history, peer debt records and repayments (including counterparty names and
            optional contact details), subscription reminders, roommate expense splits (participant names, emails, and
            owed/paid amounts), financial journal entries, and saved financial report summaries.
          </li>
          <li>
            <strong className="text-finova-text">Authentication, Verification &amp; Operational Records:</strong> Account
            verification status, hashed 6-digit email OTP verification challenges (with expiration timestamps and attempt
            counts), password reset tokens, refresh tokens, support tickets you submit, and security audit logs
            (recording actions, affected entity names/IDs, timestamps, and IP addresses).
          </li>
          <li>
            <strong className="text-finova-text">Browser Local Storage:</strong> When signed in, the FINOVA web client
            stores your authentication JWT token, refresh token, basic cached user profile, and optional &ldquo;Remember
            me&rdquo; email preference in browser <code className="text-xs bg-secondary-bg px-1.5 py-0.5 rounded border border-finova-border">localStorage</code>.
          </li>
        </ul>
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-extrabold text-finova-text">
          3. Google Sign-In &amp; Optional Google Workspace Integrations
        </h2>
        <p className="text-finova-muted">
          Signing in with Google or connecting Google services is completely optional.
        </p>
        <ul className="list-disc pl-5 space-y-2 text-finova-muted">
          <li>
            <strong className="text-finova-text">Google Sign-In (OpenID Connect):</strong> When you choose
            &ldquo;Continue with Google&rdquo;, FINOVA requests basic profile scopes (
            <code className="text-xs bg-secondary-bg px-1.5 py-0.5 rounded border border-finova-border">openid</code>,{' '}
            <code className="text-xs bg-secondary-bg px-1.5 py-0.5 rounded border border-finova-border">email</code>,{' '}
            <code className="text-xs bg-secondary-bg px-1.5 py-0.5 rounded border border-finova-border">profile</code>)
            to retrieve your Google account identifier (<code className="text-xs">sub</code>), email address, display
            name, profile picture URL, and email verification status.
          </li>
          <li>
            <strong className="text-finova-text">Connected Google Apps (Optional):</strong> Only if you explicitly
            connect services from <strong className="text-finova-text">Settings &rarr; Connected Apps</strong>, FINOVA
            requests incremental authorization for:
            <ul className="list-disc pl-5 mt-1.5 space-y-1">
              <li>
                <strong className="text-finova-text">Google Calendar</strong> (<code className="text-xs">calendar.events</code>):
                syncs subscription renewals or financial due dates to your calendar and stores event sync references.
              </li>
              <li>
                <strong className="text-finova-text">Google Sheets</strong> (<code className="text-xs">spreadsheets</code>):
                creates spreadsheets containing financial summaries when you trigger an export.
              </li>
              <li>
                <strong className="text-finova-text">Google Drive</strong> (<code className="text-xs">drive.file</code>):
                uploads PDF or report files that you explicitly choose to save to your Drive and stores file metadata
                (file ID, name, link).
              </li>
              <li>
                <strong className="text-finova-text">Gmail</strong> (<code className="text-xs">gmail.send</code>): sends
                user-initiated summary or notification emails through your connected Gmail account.
              </li>
            </ul>
          </li>
        </ul>

        <div className="p-4 rounded-2xl bg-lavender-50 border border-lavender-200 flex items-start gap-3 mt-2">
          <ShieldCheck className="w-5 h-5 text-primary flex-shrink-0 mt-0.5" />
          <div className="text-xs sm:text-sm text-finova-text leading-relaxed">
            <p className="font-bold">Google API Services User Data Policy (Limited Use Disclosure)</p>
            <p className="text-finova-muted mt-1">
              FINOVA&apos;s use and transfer to any other app of information received from Google APIs will adhere to
              the{' '}
              <a
                href="https://developers.google.com/terms/api-data-user-data-policy"
                target="_blank"
                rel="noopener noreferrer"
                className="text-primary font-semibold hover:underline"
              >
                Google API Services User Data Policy
              </a>
              , including the Limited Use requirements. FINOVA uses Google user data strictly to provide or improve the
              user-facing features you explicitly initiate inside FINOVA, does not sell Google user data, and does not
              use Google Workspace data for advertising or to train generalized AI models.
            </p>
          </div>
        </div>
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-extrabold text-finova-text">
          4. How AI Features Process Financial Information
        </h2>
        <p className="text-finova-muted">
          FINOVA includes an optional AI Financial Assistant. When you submit a question in the AI Assistant and the
          Google Gemini API is enabled on the backend, FINOVA transmits your message together with a financial summary
          of your account (your name, preferred currency, monthly income total, monthly expense total, monthly budget
          limit and remaining amount, total savings, total borrowed debt, and category-level spending totals) to{' '}
          <strong className="text-finova-text">Google Gemini</strong> to generate contextual budgeting responses.
        </p>
        <p className="text-finova-muted">
          If the Gemini API is not configured or unavailable, FINOVA falls back to its built-in rule-based calculation
          engine without sending data externally. AI insights and projections are educational estimates only and do not
          constitute professional financial advice.
        </p>
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-extrabold text-finova-text">
          5. How Information Is Stored, Protected, Used &amp; Shared
        </h2>
        <ul className="list-disc pl-5 space-y-2 text-finova-muted">
          <li>
            <strong className="text-finova-text">Storage &amp; Technical Safeguards:</strong> Account and financial
            records are stored in FINOVA&apos;s relational database (MySQL in production deployments). Passwords and email
            OTP verification codes are stored as BCrypt hashes, Google OAuth access and refresh tokens stored on the
            server are encrypted at rest using AES-256-GCM (<code className="text-xs">AES/GCM/NoPadding</code>), API
            access uses signed JWT tokens with authenticated user-ID scoping on financial endpoints, and verification
            emails and API requests use HTTPS transport. While we apply these safeguards, no internet system or hosting
            environment can guarantee absolute security.
          </li>
          <li>
            <strong className="text-finova-text">How We Use Your Data:</strong> To authenticate your account, deliver
            OTP verification and password-reset emails, display your dashboards, budgets, goals, debts, and reports,
            run user-initiated exports or Google Workspace syncs, and respond to support requests.
          </li>
          <li>
            <strong className="text-finova-text">Sharing with Service Providers:</strong> FINOVA does{' '}
            <strong className="text-finova-text">not</strong> sell or rent your personal or financial information to
            advertisers or data brokers. Data is processed only by infrastructure and API providers necessary to run the
            features you use: cloud web/database hosting providers (such as Vercel, Render, and managed MySQL hosting),{' '}
            <strong className="text-finova-text">Resend</strong> (to deliver email OTP verification and password-reset
            messages over HTTPS), <strong className="text-finova-text">Google</strong> (for Google Sign-In and optional
            Connected Apps), and <strong className="text-finova-text">Google Gemini</strong> (when you send prompts to
            the AI Assistant). We may also disclose information if required by applicable law.
          </li>
        </ul>
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-extrabold text-finova-text">
          6. Data Retention, Account Deletion &amp; Your Privacy Rights
        </h2>
        <p className="text-finova-muted">
          FINOVA retains your account profile and financial records for as long as your account remains active or as
          needed to provide the service. Depending on your location, you may have rights to access, correct, export, or
          request deletion of your personal data:
        </p>
        <ul className="list-disc pl-5 space-y-2 text-finova-muted">
          <li>
            <strong className="text-finova-text">Manage or Remove Records:</strong> You can update your profile under{' '}
            <strong className="text-finova-text">Profile</strong>, export your financial records from{' '}
            <strong className="text-finova-text">Analytics</strong>, and edit or delete individual income, expense,
            budget, savings, debt, subscription, split, and journal items directly inside the app.
          </li>
          <li>
            <strong className="text-finova-text">Revoke Google Access:</strong> You can disconnect individual Google
            services, revoke all stored Google OAuth tokens, or unlink your Google account at any time from{' '}
            <strong className="text-finova-text">Settings &rarr; Connected Apps</strong> or via your Google Account
            security settings.
          </li>
          <li>
            <strong className="text-finova-text">Account Deletion Requests:</strong> Self-service full-account
            deletion is not currently automated in the user interface. To request permanent deletion of your FINOVA
            account and associated data, or to exercise any data access or correction rights, contact us using the email
            below.
          </li>
        </ul>
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-extrabold text-finova-text">7. Changes &amp; Contact Information</h2>
        <p className="text-finova-muted">
          We may update this Privacy Policy as FINOVA evolves and will update the &ldquo;Last Updated&rdquo; date above
          when changes take effect. You can also review our{' '}
          <Link to="/terms" className="text-primary font-semibold hover:underline">
            Terms of Service
          </Link>
          .
        </p>

        <div className="p-5 rounded-2xl bg-secondary-bg border border-finova-border flex items-start gap-3 mt-3">
          <Mail className="w-5 h-5 text-primary flex-shrink-0 mt-0.5" />
          <div className="text-xs sm:text-sm">
            <p className="font-bold text-finova-text">Privacy &amp; Support Contact</p>
            <p className="text-finova-muted mt-1">
              For privacy questions, Google data inquiries, or account deletion requests, contact:{' '}
              <span className="font-semibold text-primary">[support@yourdomain.com]</span>{' '}
              <span className="text-xs text-finova-muted">(replace with your real support email)</span>
            </p>
          </div>
        </div>
      </section>
    </PublicLegalLayout>
  );
};
