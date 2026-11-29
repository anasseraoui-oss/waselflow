import { useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { ApiError, createApiClient, type PageResponse } from '../api/client';
import { useAuth } from '../auth/AuthProvider';

interface Customer {
  id: string;
  type: 'COMPANY' | 'INDIVIDUAL';
  name: string;
  city: string | null;
  active: boolean;
}

export function CustomersPage() {
  const { t } = useTranslation();
  const { getToken } = useAuth();
  const api = useMemo(() => createApiClient(getToken), [getToken]);
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const [data, setData] = useState<PageResponse<Customer> | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    const params = new URLSearchParams({ page: String(page), size: '20' });
    if (query.trim()) params.set('q', query.trim());
    api
      .get<PageResponse<Customer>>(`/core/customers?${params}`)
      .then((result) => {
        if (!cancelled) {
          setData(result);
          setError(null);
        }
      })
      .catch((e: unknown) => {
        if (cancelled) return;
        const code = e instanceof ApiError ? e.problem.code : 'generic';
        setError(t(`errors.${code}`, { defaultValue: t('errors.generic') }));
      });
    return () => {
      cancelled = true;
    };
  }, [api, page, query, t]);

  return (
    <section className="space-y-4">
      <h1 className="text-2xl font-semibold">{t('customers.title')}</h1>
      <input
        type="search"
        className="w-full max-w-md rounded border border-slate-300 px-3 py-2"
        placeholder={t('customers.search')}
        value={query}
        onChange={(e) => {
          setPage(0);
          setQuery(e.target.value);
        }}
      />
      {error && <p className="rounded bg-red-50 p-3 text-red-700">{error}</p>}
      {!data && !error && <p>{t('common.loading')}</p>}
      {data && data.content.length === 0 && <p className="text-slate-500">{t('customers.empty')}</p>}
      {data && data.content.length > 0 && (
        <>
          <table className="w-full border-collapse bg-white text-start shadow-sm">
            <thead>
              <tr className="border-b text-sm text-slate-500">
                <th className="p-3 text-start">{t('customers.name')}</th>
                <th className="p-3 text-start">{t('customers.type')}</th>
                <th className="p-3 text-start">{t('customers.city')}</th>
                <th className="p-3 text-start">{t('customers.status')}</th>
              </tr>
            </thead>
            <tbody>
              {data.content.map((c) => (
                <tr key={c.id} className="border-b last:border-0">
                  <td className="p-3">{c.name}</td>
                  <td className="p-3">{t(`customers.${c.type}`)}</td>
                  <td className="p-3">{c.city ?? '—'}</td>
                  <td className="p-3">{c.active ? t('customers.active') : t('customers.inactive')}</td>
                </tr>
              ))}
            </tbody>
          </table>
          <div className="flex items-center gap-3">
            <button
              className="rounded border px-3 py-1 disabled:opacity-40"
              disabled={page === 0}
              onClick={() => setPage((p) => p - 1)}
            >
              {t('customers.previous')}
            </button>
            <span className="text-sm">{t('customers.page', { page: page + 1, total: Math.max(data.totalPages, 1) })}</span>
            <button
              className="rounded border px-3 py-1 disabled:opacity-40"
              disabled={page + 1 >= data.totalPages}
              onClick={() => setPage((p) => p + 1)}
            >
              {t('customers.next')}
            </button>
          </div>
        </>
      )}
    </section>
  );
}
