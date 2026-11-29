import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from './auth/AuthProvider';
import { LanguageSwitcher } from './components/LanguageSwitcher';
import { CustomersPage } from './pages/CustomersPage';

type View = 'home' | 'customers';

export function App() {
  const { t } = useTranslation();
  const auth = useAuth();
  const [view, setView] = useState<View>('home');
  const signedIn = auth.user !== null;

  return (
    <div className="min-h-screen">
      <header className="flex flex-wrap items-center gap-4 border-b bg-white px-6 py-3">
        <span className="text-lg font-bold text-emerald-700">{t('app.name')}</span>
        {signedIn && (
          <nav className="flex gap-2">
            {(['home', 'customers'] as const).map((v) => (
              <button
                key={v}
                className={`rounded px-3 py-1 ${view === v ? 'bg-emerald-100 text-emerald-800' : 'hover:bg-slate-100'}`}
                onClick={() => setView(v)}
              >
                {t(`nav.${v}`)}
              </button>
            ))}
          </nav>
        )}
        <div className="ms-auto flex items-center gap-3">
          <LanguageSwitcher />
          {signedIn && (
            <>
              <span className="text-sm text-slate-600">
                {t('auth.signedInAs', { name: auth.user?.profile.preferred_username ?? '' })}
              </span>
              <button className="rounded border px-3 py-1" onClick={() => void auth.logout()}>
                {t('auth.logout')}
              </button>
            </>
          )}
        </div>
      </header>

      <main className="mx-auto max-w-5xl p-6">
        {!auth.configured && <p className="rounded bg-amber-50 p-4 text-amber-800">{t('auth.notConfigured')}</p>}
        {auth.configured && auth.loading && <p>{t('common.loading')}</p>}
        {auth.configured && !auth.loading && !signedIn && (
          <div className="space-y-4 text-center">
            <h1 className="text-3xl font-semibold">{t('home.welcome')}</h1>
            <p className="text-slate-600">{t('app.tagline')}</p>
            <button className="rounded bg-emerald-700 px-5 py-2 text-white" onClick={() => void auth.login()}>
              {t('auth.login')}
            </button>
          </div>
        )}
        {signedIn && view === 'home' && (
          <div className="space-y-2">
            <h1 className="text-2xl font-semibold">{t('home.welcome')}</h1>
            <p className="text-slate-600">{t('home.intro')}</p>
          </div>
        )}
        {signedIn && view === 'customers' && <CustomersPage />}
      </main>
    </div>
  );
}
