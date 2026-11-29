import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { UserManager, WebStorageStateStore, type User } from 'oidc-client-ts';
import { getConfig, isAuthConfigured } from '../config';

interface AuthState {
  configured: boolean;
  loading: boolean;
  user: User | null;
  login: () => Promise<void>;
  logout: () => Promise<void>;
  getToken: () => Promise<string | null>;
}

const AuthContext = createContext<AuthState | null>(null);

function createUserManager(): UserManager | null {
  const config = getConfig();
  if (!isAuthConfigured(config)) return null;
  return new UserManager({
    authority: config.oidcAuthority,
    client_id: config.oidcClientId,
    redirect_uri: `${window.location.origin}/`,
    post_logout_redirect_uri: `${window.location.origin}/`,
    response_type: 'code',
    scope: 'openid profile',
    automaticSilentRenew: true,
    userStore: new WebStorageStateStore({ store: window.sessionStorage }),
  });
}

/** Authorization Code + PKCE against Keycloak (public client, see docs/MANUAL_SETUP.md). */
export function AuthProvider({ children }: { children: ReactNode }) {
  const manager = useMemo(() => createUserManager(), []);
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(manager !== null);

  useEffect(() => {
    if (!manager) return;
    let cancelled = false;
    (async () => {
      try {
        const params = new URLSearchParams(window.location.search);
        if (params.has('code') && params.has('state')) {
          await manager.signinRedirectCallback();
          window.history.replaceState({}, document.title, window.location.pathname);
        }
        const current = await manager.getUser();
        if (!cancelled) setUser(current && !current.expired ? current : null);
      } catch (error) {
        console.error('OIDC sign-in failed', error);
      } finally {
        if (!cancelled) setLoading(false);
      }
    })();
    const onLoaded = (u: User) => setUser(u);
    const onUnloaded = () => setUser(null);
    manager.events.addUserLoaded(onLoaded);
    manager.events.addUserUnloaded(onUnloaded);
    return () => {
      cancelled = true;
      manager.events.removeUserLoaded(onLoaded);
      manager.events.removeUserUnloaded(onUnloaded);
    };
  }, [manager]);

  const value = useMemo<AuthState>(
    () => ({
      configured: manager !== null,
      loading,
      user,
      login: async () => {
        await manager?.signinRedirect();
      },
      logout: async () => {
        await manager?.signoutRedirect();
      },
      getToken: async () => {
        const current = await manager?.getUser();
        return current && !current.expired ? current.access_token : null;
      },
    }),
    [manager, loading, user],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used inside <AuthProvider>');
  return context;
}
