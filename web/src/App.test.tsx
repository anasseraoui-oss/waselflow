import { describe, expect, it } from 'vitest';
import { act, render, screen } from '@testing-library/react';
import i18n, { directionOf } from './i18n';
import { App } from './App';
import { AuthProvider } from './auth/AuthProvider';

describe('App shell', () => {
  it('shows the configuration hint when OIDC is not configured', async () => {
    await act(() => i18n.changeLanguage('fr'));
    render(
      <AuthProvider>
        <App />
      </AuthProvider>,
    );
    expect(screen.getByText(/L'authentification n'est pas encore configurée/)).toBeInTheDocument();
    expect(document.documentElement.dir).toBe('ltr');
  });

  it('switches to Arabic and right-to-left layout', async () => {
    render(
      <AuthProvider>
        <App />
      </AuthProvider>,
    );
    await act(() => i18n.changeLanguage('ar'));
    expect(document.documentElement.dir).toBe('rtl');
    expect(document.documentElement.lang).toBe('ar');
    expect(screen.getByText('واصل فلو')).toBeInTheDocument();
    await act(() => i18n.changeLanguage('fr'));
  });

  it('derives direction from the language', () => {
    expect(directionOf('ar')).toBe('rtl');
    expect(directionOf('fr')).toBe('ltr');
  });
});
