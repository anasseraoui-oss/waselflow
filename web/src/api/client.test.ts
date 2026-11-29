import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError, createApiClient } from './client';

function jsonResponse(status: number, body: unknown, contentType = 'application/json') {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': contentType } });
}

describe('api client', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('sends the bearer token and parses JSON', async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse(200, { ok: true }));
    vi.stubGlobal('fetch', fetchMock);
    const api = createApiClient(async () => 'abc');

    await expect(api.get('/core/customers')).resolves.toEqual({ ok: true });
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe('/api/core/customers');
    expect(init.headers.Authorization).toBe('Bearer abc');
  });

  it('turns RFC 7807 problems into ApiError with the problem code', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      jsonResponse(422, { status: 422, code: 'order_has_no_lines', detail: 'needs lines' }, 'application/problem+json'),
    ));
    const api = createApiClient(async () => null);

    const error = await api.post('/core/orders/1/confirm').catch((e) => e);
    expect(error).toBeInstanceOf(ApiError);
    expect((error as ApiError).problem.code).toBe('order_has_no_lines');
    expect((error as ApiError).message).toBe('needs lines');
  });

  it('handles non-JSON errors', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('bad gateway', { status: 502 })));
    const error = await createApiClient(async () => null).get('/x').catch((e) => e);
    expect((error as ApiError).problem).toEqual({ status: 502, code: 'error' });
  });
});
