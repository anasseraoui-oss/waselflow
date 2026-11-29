/** RFC 7807 problem returned by every WaselFlow service and the gateway. */
export interface Problem {
  type?: string;
  title?: string;
  status: number;
  detail?: string;
  code: string;
  errors?: { field: string; message: string }[];
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export class ApiError extends Error {
  constructor(readonly problem: Problem) {
    super(problem.detail ?? problem.title ?? problem.code);
  }
}

export async function toProblem(response: Response): Promise<Problem> {
  try {
    const body = await response.json();
    if (body && typeof body === 'object' && typeof body.code === 'string') {
      return { ...body, status: body.status ?? response.status } as Problem;
    }
  } catch {
    // not JSON
  }
  return { status: response.status, code: response.status === 401 ? 'unauthorized' : 'error' };
}

export type TokenProvider = () => Promise<string | null>;

/** fetch wrapper: adds the bearer token, parses JSON, turns non-2xx into ApiError. */
export function createApiClient(getToken: TokenProvider, baseUrl = '/api') {
  async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
    const token = await getToken();
    const headers: Record<string, string> = { Accept: 'application/json' };
    if (token) headers.Authorization = `Bearer ${token}`;
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    const response = await fetch(`${baseUrl}${path}`, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    });
    if (!response.ok) throw new ApiError(await toProblem(response));
    if (response.status === 204) return undefined as T;
    return (await response.json()) as T;
  }

  return {
    get: <T>(path: string) => request<T>('GET', path),
    post: <T>(path: string, body?: unknown) => request<T>('POST', path, body),
    put: <T>(path: string, body?: unknown) => request<T>('PUT', path, body),
  };
}

export type ApiClient = ReturnType<typeof createApiClient>;
