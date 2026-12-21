import { toApiError } from "./errors";

/**
 * Cliente HTTP da aplicação. Regras (ADR 004):
 * - Só chama /api/* no próprio domínio; os cookies de sessão vão sozinhos.
 * - Nenhum token é lido ou guardado aqui (são HttpOnly).
 * - Requisições que alteram dados levam o header X-XSRF-TOKEN.
 * - Em 401, tenta POST /api/auth/refresh uma vez e repete a requisição.
 */

const XSRF_COOKIE = "XSRF-TOKEN";
const SAFE_METHODS = ["GET", "HEAD", "OPTIONS"];
const NO_REFRESH_PATHS = [
  "/auth/login",
  "/auth/refresh",
  "/auth/logout",
  "/auth/csrf",
];

let refreshing: Promise<boolean> | null = null;

/** Chamado quando a sessão acabou de vez (refresh falhou). */
let onSessionExpired = () => {
  window.location.assign("/login");
};

export function setSessionExpiredHandler(handler: () => void) {
  onSessionExpired = handler;
}

export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const response = await send(path, init);

  if (response.status === 401 && !NO_REFRESH_PATHS.includes(path)) {
    const renewed = await refreshSession();
    if (!renewed) {
      onSessionExpired();
      throw await toApiError(response);
    }
    return parse<T>(await send(path, init));
  }

  return parse<T>(response);
}

async function send(path: string, init: RequestInit): Promise<Response> {
  const method = (init.method ?? "GET").toUpperCase();
  const headers = new Headers(init.headers);
  if (init.body !== undefined && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  if (!SAFE_METHODS.includes(method)) {
    headers.set("X-XSRF-TOKEN", await xsrfToken());
  }
  return fetch(`/api${path}`, {
    ...init,
    method,
    headers,
    credentials: "same-origin",
  });
}

async function parse<T>(response: Response): Promise<T> {
  if (!response.ok) {
    throw await toApiError(response);
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

/** Vários 401 ao mesmo tempo disparam um único refresh. */
function refreshSession(): Promise<boolean> {
  refreshing ??= send("/auth/refresh", { method: "POST" })
    .then((response) => response.ok)
    .catch(() => false)
    .finally(() => {
      refreshing = null;
    });
  return refreshing;
}

/** Lê o XSRF-TOKEN; se ainda não existe, pede ao backend para gravar. */
async function xsrfToken(): Promise<string> {
  const current = readCookie(XSRF_COOKIE);
  if (current) {
    return current;
  }
  await fetch("/api/auth/csrf", { credentials: "same-origin" });
  return readCookie(XSRF_COOKIE) ?? "";
}

function readCookie(name: string): string | undefined {
  const entry = document.cookie
    .split("; ")
    .find((cookie) => cookie.startsWith(`${name}=`));
  return entry ? decodeURIComponent(entry.slice(name.length + 1)) : undefined;
}
