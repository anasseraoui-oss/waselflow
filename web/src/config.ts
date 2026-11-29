export interface AppConfig {
  oidcAuthority: string;
  oidcClientId: string;
}

declare global {
  interface Window {
    __WASELFLOW_CONFIG__?: Partial<AppConfig>;
  }
}

/** Runtime config from /config.js, so one image works in every environment. */
export function getConfig(): AppConfig {
  const runtime = window.__WASELFLOW_CONFIG__ ?? {};
  return {
    oidcAuthority: runtime.oidcAuthority || import.meta.env.VITE_OIDC_AUTHORITY || '',
    oidcClientId: runtime.oidcClientId || import.meta.env.VITE_OIDC_CLIENT_ID || '',
  };
}

export function isAuthConfigured(config: AppConfig): boolean {
  return config.oidcAuthority.length > 0 && config.oidcClientId.length > 0;
}
