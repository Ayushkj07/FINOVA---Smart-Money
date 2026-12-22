import React, { useEffect, useRef, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { CheckCircle2, AlertCircle, RefreshCw, ArrowRight, ShieldCheck } from 'lucide-react';
import { googleApi } from '../services/api';
import { useAuth } from '../contexts/AuthContext';

const PROD_FRONTEND_ORIGIN = 'https://finova-smart-money.vercel.app';

const CALLBACK_TIMEOUT_MS = 25000;
const SUCCESS_REDIRECT_DELAY_MS = 2000;

interface ParsedState {
  isValidFormat: boolean;
  isGuest: boolean;
  service: string;
}

const parseOAuthState = (state: string | null, fallbackService: string): ParsedState => {
  if (!state || !state.trim()) {
    return { isValidFormat: false, isGuest: false, service: fallbackService };
  }
  const parts = state.trim().split('_');
  if (parts.length < 3 || !parts[0] || !parts[1] || !parts[parts.length - 1]) {
    return { isValidFormat: false, isGuest: false, service: fallbackService };
  }
  return {
    isValidFormat: true,
    isGuest: parts[1] === 'guest',
    service: parts[parts.length - 1].toUpperCase(),
  };
};

const formatGoogleQueryError = (errorCode: string): string => {
  switch (errorCode.trim().toLowerCase()) {
    case 'access_denied':
      return 'Permission was denied or Google authorization was cancelled. No Google data was accessed.';
    case 'invalid_scope':
      return 'Requested Google permissions could not be verified. Please retry connecting your account.';
    case 'server_error':
    case 'temporarily_unavailable':
      return 'Google authorization is temporarily unavailable. Please try again in a moment.';
    default:
      return 'Google authorization failed. Please try again.';
  }
};

const extractReadableBackendError = (err: any): { message: string; sessionExpired: boolean } => {
  if (err?.name === 'CanceledError' || err?.name === 'AbortError' || err?.code === 'ECONNABORTED') {
    return {
      message: 'Connection timed out while completing Google authorization. Please retry.',
      sessionExpired: false,
    };
  }

  const statusCode = err?.response?.status;
  if (statusCode === 401) {
    return {
      message: 'Your FINOVA session has expired. Please sign in again and retry connecting Google.',
      sessionExpired: true,
    };
  }

  const rawMessage = err?.response?.data?.message;
  if (typeof rawMessage === 'string' && rawMessage.trim().length > 0) {
    return {
      message: rawMessage.trim(),
      sessionExpired: rawMessage.toLowerCase().includes('session has expired'),
    };
  }

  if (!err?.response) {
    return {
      message: 'Unable to reach FINOVA backend services. Please check your connection and retry.',
      sessionExpired: false,
    };
  }

  return {
    message: 'Failed to exchange authorization credentials with Google services. Please retry.',
    sessionExpired: false,
  };
};

export const GoogleCallbackPage: React.FC = () => {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const { syncFromStorage } = useAuth();

  const [status, setStatus] = useState<'processing' | 'success' | 'error'>('processing');
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successSubtitle, setSuccessSubtitle] = useState<string>('Redirecting to Connected Apps...');
  const [targetRedirectPath, setTargetRedirectPath] = useState<string>('/settings/connected-apps');
  const [isGuestFlow, setIsGuestFlow] = useState<boolean>(false);
  const [isSessionExpired, setIsSessionExpired] = useState<boolean>(false);
  const [targetService, setTargetService] = useState<string>(() => {
    return sessionStorage.getItem('finova_oauth_service') || 'ALL';
  });
  const [retrying, setRetrying] = useState<boolean>(false);

  const hasStartedRef = useRef<boolean>(false);
  const isMountedRef = useRef<boolean>(true);
  const redirectTimerRef = useRef<number | null>(null);

  useEffect(() => {
    isMountedRef.current = true;
    return () => {
      isMountedRef.current = false;
      if (redirectTimerRef.current !== null) {
        window.clearTimeout(redirectTimerRef.current);
      }
    };
  }, []);

  useEffect(() => {
    if (hasStartedRef.current) {
      return;
    }
    hasStartedRef.current = true;

    const code = searchParams.get('code');
    const state = searchParams.get('state');
    const oauthError = searchParams.get('error');

    // Immediately scrub sensitive OAuth query parameters from the URL bar and browser history
    if (typeof window !== 'undefined' && window.location.search) {
      window.history.replaceState({}, document.title, window.location.pathname);
    }

    const storedFlow = sessionStorage.getItem('finova_oauth_flow');
    const storedService = sessionStorage.getItem('finova_oauth_service') || 'ALL';
    const parsedState = parseOAuthState(state, storedService);
    const effectiveGuest = parsedState.isGuest || (storedFlow === 'LOGIN' && !localStorage.getItem('finova_token'));

    setIsGuestFlow(effectiveGuest);
    setTargetService(parsedState.service);

    const redirectToFrontendRoute = (path: string) => {
      if (typeof window !== 'undefined' && window.location.hostname.includes('onrender.com')) {
        window.location.href = `${PROD_FRONTEND_ORIGIN}${path}`;
        return;
      }
      navigate(path, { replace: true });
    };

    const scheduleRedirect = (path: string) => {
      if (redirectTimerRef.current !== null) {
        window.clearTimeout(redirectTimerRef.current);
      }
      redirectTimerRef.current = window.setTimeout(() => {
        if (!isMountedRef.current) return;
        redirectToFrontendRoute(path);
      }, SUCCESS_REDIRECT_DELAY_MS);
    };

    const failCallback = (message: string, sessionExpired = false) => {
      if (!isMountedRef.current) return;
      setIsSessionExpired(sessionExpired);
      setErrorMessage(message);
      setStatus('error');
    };

    const handleCallback = async () => {
      if (oauthError) {
        failCallback(formatGoogleQueryError(oauthError));
        return;
      }

      if (!code || !code.trim()) {
        failCallback('No authorization code was found in the Google callback. Please retry connecting.');
        return;
      }

      if (!parsedState.isValidFormat || !state) {
        failCallback('Invalid or missing OAuth security state. Please retry connecting your Google account.');
        return;
      }

      if (!effectiveGuest) {
        const token = localStorage.getItem('finova_token');
        const refreshToken = localStorage.getItem('finova_refresh_token');
        if (!token && !refreshToken) {
          failCallback(
            'Your FINOVA session has expired or is not active. Please sign in again and retry connecting Google.',
            true
          );
          return;
        }
      }

      const controller = new AbortController();
      let timedOut = false;
      const timeoutId = window.setTimeout(() => {
        timedOut = true;
        controller.abort();
      }, CALLBACK_TIMEOUT_MS);

      const callbackRedirectUri = `${window.location.origin}${window.location.pathname}`;

      try {
        if (effectiveGuest) {
          const res = await googleApi.googleAuth(
            {
              code: code.trim(),
              state: state.trim(),
              redirectUri: callbackRedirectUri,
            },
            { signal: controller.signal, timeout: CALLBACK_TIMEOUT_MS }
          );

          if (!res?.data || typeof res.data !== 'object') {
            throw new Error('Invalid server response during Google authentication.');
          }

          if (res.data.challengeRequired && res.data.challengeId) {
            sessionStorage.removeItem('finova_oauth_flow');
            sessionStorage.removeItem('finova_oauth_service');
            const otpPath = `/verify-otp?challengeId=${encodeURIComponent(res.data.challengeId)}&maskedEmail=${encodeURIComponent(res.data.maskedEmail || '')}`;
            if (!isMountedRef.current) return;
            setTargetRedirectPath(otpPath);
            setSuccessSubtitle('Redirecting to email verification...');
            setStatus('success');
            scheduleRedirect(otpPath);
            return;
          }

          if (res.data.token) {
            localStorage.setItem('finova_token', res.data.token);
            if (res.data.refreshToken) {
              localStorage.setItem('finova_refresh_token', res.data.refreshToken);
            }
            const userObj = {
              id: res.data.id || 0,
              email: res.data.email || '',
              fullName: res.data.fullName || '',
              roles: res.data.roles || [],
              currency: res.data.currency || 'INR',
              collegeName: res.data.collegeName,
              avatarUrl: res.data.profilePictureUrl,
            };
            localStorage.setItem('finova_user', JSON.stringify(userObj));
            sessionStorage.removeItem('finova_oauth_flow');
            sessionStorage.removeItem('finova_oauth_service');
            syncFromStorage();

            if (!isMountedRef.current) return;
            setTargetRedirectPath('/dashboard');
            setSuccessSubtitle('Redirecting to your dashboard...');
            setStatus('success');
            scheduleRedirect('/dashboard');
            return;
          }

          failCallback('Google sign-in did not return a valid session. Please retry.');
          return;
        }

        // Authenticated Connected Apps flow (Calendar, Sheets, Drive, Gmail, ALL, AUTH)
        const res = await googleApi.callback(
          {
            code: code.trim(),
            state: state.trim(),
            service: parsedState.service,
            redirectUri: callbackRedirectUri,
          },
          { signal: controller.signal, timeout: CALLBACK_TIMEOUT_MS }
        );

        if (!res?.data || typeof res.data !== 'object') {
          throw new Error('Unexpected response received from FINOVA backend.');
        }

        sessionStorage.removeItem('finova_oauth_flow');
        sessionStorage.removeItem('finova_oauth_service');

        if (!isMountedRef.current) return;
        setTargetRedirectPath('/settings/connected-apps');
        setSuccessSubtitle('Redirecting to Connected Apps...');
        setStatus('success');
        scheduleRedirect('/settings/connected-apps');
      } catch (err: any) {
        if (timedOut) {
          failCallback('Connection timed out while verifying your Google authorization. Please retry.');
          return;
        }
        const parsed = extractReadableBackendError(err);
        failCallback(parsed.message, parsed.sessionExpired);
      } finally {
        window.clearTimeout(timeoutId);
      }
    };

    handleCallback();
  }, [searchParams, navigate]);

  const handleRetry = async () => {
    if (isSessionExpired) {
      navigate('/login', { replace: true });
      return;
    }

    setRetrying(true);
    try {
      const redirectUri = `${window.location.origin}/settings/connected-apps/callback`;
      const serviceToConnect = isGuestFlow ? 'AUTH' : targetService || 'ALL';
      const res = await googleApi.getConnectUrl(serviceToConnect, redirectUri);
      const authUrl = res.data?.authUrl;
      if (authUrl && authUrl.startsWith('http')) {
        sessionStorage.setItem('finova_oauth_flow', isGuestFlow ? 'LOGIN' : 'CONNECT');
        sessionStorage.setItem('finova_oauth_service', serviceToConnect);
        window.location.href = authUrl;
        return;
      }
      setErrorMessage('Google OAuth is currently unavailable. Please return to Connected Apps and try again.');
    } catch (err: any) {
      const parsed = extractReadableBackendError(err);
      setIsSessionExpired(parsed.sessionExpired);
      setErrorMessage(parsed.message);
    } finally {
      if (isMountedRef.current) {
        setRetrying(false);
      }
    }
  };

  return (
    <div className="min-h-screen bg-secondary-bg flex items-center justify-center p-6">
      <div className="bg-white rounded-3xl p-8 border border-finova-border shadow-md max-w-md w-full text-center space-y-5">
        <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-lavender-50 border border-lavender-200 text-primary text-[11px] font-semibold">
          <ShieldCheck className="w-3.5 h-3.5" />
          <span>FINOVA Google OAuth</span>
        </div>

        {status === 'processing' && (
          <div className="space-y-4">
            <div className="w-14 h-14 rounded-2xl bg-lavender-100 text-primary mx-auto flex items-center justify-center">
              <RefreshCw className="w-7 h-7 animate-spin" />
            </div>
            <h2 className="text-base font-bold text-finova-text">Connecting Google Services...</h2>
            <p className="text-xs text-finova-muted leading-relaxed">
              Securely verifying your authorization state and encrypting your OAuth tokens at rest.
            </p>
          </div>
        )}

        {status === 'success' && (
          <div className="space-y-4">
            <div className="w-14 h-14 rounded-2xl bg-sage-100 text-sage-700 mx-auto flex items-center justify-center">
              <CheckCircle2 className="w-8 h-8 text-finova-success" />
            </div>
            <h2 className="text-base font-bold text-finova-text">Google account connected successfully.</h2>
            <p className="text-xs text-finova-muted">{successSubtitle}</p>
            <div className="pt-1">
              <button
                onClick={() => {
                  if (redirectTimerRef.current !== null) {
                    window.clearTimeout(redirectTimerRef.current);
                  }
                  if (typeof window !== 'undefined' && window.location.hostname.includes('onrender.com')) {
                    window.location.href = `${PROD_FRONTEND_ORIGIN}${targetRedirectPath}`;
                  } else {
                    navigate(targetRedirectPath, { replace: true });
                  }
                }}
                className="inline-flex items-center gap-1.5 px-5 py-2.5 rounded-2xl bg-primary hover:bg-primary-dark text-white text-xs font-semibold shadow-sm transition-all"
              >
                <span>Continue Now</span>
                <ArrowRight className="w-3.5 h-3.5" />
              </button>
            </div>
          </div>
        )}

        {status === 'error' && (
          <div className="space-y-4">
            <div className="w-14 h-14 rounded-2xl bg-red-100 text-finova-danger mx-auto flex items-center justify-center">
              <AlertCircle className="w-8 h-8" />
            </div>
            <h2 className="text-base font-bold text-finova-text">Google Connection Failed</h2>
            <p className="text-xs text-finova-danger bg-red-50 border border-red-100 rounded-2xl p-3 leading-relaxed">
              {errorMessage}
            </p>
            <div className="pt-2 flex flex-wrap justify-center gap-3">
              <button
                onClick={handleRetry}
                disabled={retrying}
                className="inline-flex items-center gap-1.5 px-5 py-2.5 rounded-2xl bg-primary hover:bg-primary-dark text-white text-xs font-semibold shadow-sm transition-all disabled:opacity-60"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${retrying ? 'animate-spin' : ''}`} />
                <span>{isSessionExpired ? 'Sign In & Retry' : retrying ? 'Retrying...' : 'Retry'}</span>
              </button>

              {!isGuestFlow && !isSessionExpired ? (
                <button
                  onClick={() => navigate('/settings/connected-apps', { replace: true })}
                  className="px-5 py-2.5 rounded-2xl border border-finova-border bg-secondary-bg hover:bg-slate-100 text-finova-text text-xs font-semibold transition-all"
                >
                  Back to Connected Apps
                </button>
              ) : (
                <button
                  onClick={() => navigate('/login', { replace: true })}
                  className="px-5 py-2.5 rounded-2xl border border-finova-border bg-secondary-bg hover:bg-slate-100 text-finova-text text-xs font-semibold transition-all"
                >
                  Return to Login
                </button>
              )}
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
