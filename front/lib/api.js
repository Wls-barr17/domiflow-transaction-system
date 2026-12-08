// HTTP client. The same endpoints work in mock mode and against the real API.
// Demo mode is used only when explicitly enabled: a missing .env must never
// make the app look connected while it is reading browser-local data.
const USE_MOCK = import.meta.env.VITE_USE_MOCK === 'true';
const BASE = (import.meta.env.VITE_API_URL || '/api').replace(/\/+$/, '');
const TIMEOUT_MS = 15000;
const TOKEN_KEY = 'token';

// Reads the `exp` claim without trusting it for anything but UX: the server
// validates the signature on every request.
function tokenExpiry(token) {
  try {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
    return typeof payload.exp === 'number' ? payload.exp * 1000 : null;
  } catch {
    return null;
  }
}

export const tokenStore = {
  get: () => {
    const token = localStorage.getItem(TOKEN_KEY);
    if (!token) return null;
    const exp = USE_MOCK ? null : tokenExpiry(token);
    if (exp && exp <= Date.now()) {
      localStorage.removeItem(TOKEN_KEY);
      return null;
    }
    return token;
  },
  set: (t) => localStorage.setItem(TOKEN_KEY, t),
  clear: () => localStorage.removeItem(TOKEN_KEY),
};

const isAuthCall = (path) => path.startsWith('/auth/login') || path.startsWith('/auth/register');

function httpError(status, data, fallback) {
  const err = new Error(data?.message || fallback);
  err.status = status;
  err.data = data;
  return err;
}

async function realRequest(method, path, body) {
  const token = tokenStore.get();
  const headers = { Accept: 'application/json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (token) headers.Authorization = `Bearer ${token}`;

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), TIMEOUT_MS);
  let res;
  try {
    res = await fetch(BASE + path, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
      credentials: 'omit', // bearer tokens only: no ambient cookies, no CSRF surface
      cache: 'no-store',
      signal: controller.signal,
    });
  } catch (e) {
    throw httpError(0, null, e.name === 'AbortError'
      ? 'El servidor tardó demasiado en responder. Intenta de nuevo.'
      : 'No responde el backend. Verifica que la API esté disponible.');
  } finally {
    clearTimeout(timer);
  }

  const data = res.status === 204 ? null : await res.json().catch(() => null);
  if (res.ok) return data;
  if (res.status === 429) {
    const wait = Number(res.headers.get('Retry-After'));
    throw httpError(429, data, wait ? `Demasiados intentos. Espera ${Math.ceil(wait / 60)} min e intenta de nuevo.` : 'Demasiados intentos. Intenta más tarde.');
  }
  throw httpError(res.status, data, 'Ocurrió un error en el servidor');
}

export async function request(method, path, body) {
  try {
    if (USE_MOCK) {
      const { mockRequest } = await import('./mockDb.js');
      return await mockRequest(method, path, body, tokenStore.get());
    }
    return await realRequest(method, path, body);
  } catch (err) {
    if (err.status === 401 && !isAuthCall(path)) {
      tokenStore.clear();
      window.dispatchEvent(new Event('auth-expired'));
    }
    throw err;
  }
}

export const api = {
  get: (p) => request('GET', p),
  post: (p, b) => request('POST', p, b ?? {}),
  put: (p, b) => request('PUT', p, b ?? {}),
  patch: (p, b) => request('PATCH', p, b ?? {}),
  del: (p) => request('DELETE', p),
};
