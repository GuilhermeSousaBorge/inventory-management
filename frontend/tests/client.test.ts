// Cliente HTTP: CSRF, conversão de erro, refresh automático. O fetch é um mock.

import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { api, setSessionExpiredHandler } from "@/lib/api/client";
import { ApiError } from "@/lib/api/errors";

const fetchMock = vi.fn<typeof fetch>();

function json(status: number, body: unknown) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

beforeEach(() => {
  vi.stubGlobal("fetch", fetchMock);
  // biome-ignore lint/suspicious/noDocumentCookie: simula o cookie que o backend grava
  document.cookie = "XSRF-TOKEN=abc";
});

afterEach(() => {
  fetchMock.mockReset();
  vi.unstubAllGlobals();
});

describe("api", () => {
  it("chama /api no próprio domínio e devolve o JSON", async () => {
    fetchMock.mockResolvedValueOnce(json(200, { id: "1" }));

    await expect(api("/me")).resolves.toEqual({ id: "1" });
    expect(fetchMock).toHaveBeenCalledWith(
      "/api/me",
      expect.objectContaining({ credentials: "same-origin" }),
    );
  });

  it("manda o X-XSRF-TOKEN só em requisições que alteram dados", async () => {
    fetchMock.mockResolvedValue(new Response(null, { status: 204 }));

    await api("/me");
    await api("/auth/logout", { method: "POST" });

    const getHeaders = fetchMock.mock.calls[0][1]?.headers as Headers;
    const postHeaders = fetchMock.mock.calls[1][1]?.headers as Headers;
    expect(getHeaders.has("X-XSRF-TOKEN")).toBe(false);
    expect(postHeaders.get("X-XSRF-TOKEN")).toBe("abc");
  });

  it("transforma ProblemDetail em ApiError com code e erros por campo", async () => {
    fetchMock.mockResolvedValueOnce(
      json(400, {
        detail: "Dados inválidos",
        code: "VALIDATION_ERROR",
        errors: [{ field: "email", message: "obrigatório" }],
      }),
    );

    const error = await api<void>("/auth/login", {
      method: "POST",
      body: "{}",
    }).then(
      () => {
        throw new Error("deveria ter falhado");
      },
      (e: unknown) => e as ApiError,
    );

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({
      status: 400,
      code: "VALIDATION_ERROR",
      message: "Dados inválidos",
    });
    expect(error.fieldErrors).toEqual([
      { field: "email", message: "obrigatório" },
    ]);
  });

  it("em 401 renova a sessão uma vez e repete a requisição", async () => {
    fetchMock
      .mockResolvedValueOnce(json(401, { code: "UNAUTHORIZED" }))
      .mockResolvedValueOnce(new Response(null, { status: 204 }))
      .mockResolvedValueOnce(json(200, { id: "1" }));

    await expect(api("/me")).resolves.toEqual({ id: "1" });
    expect(fetchMock.mock.calls.map((call) => call[0])).toEqual([
      "/api/me",
      "/api/auth/refresh",
      "/api/me",
    ]);
  });

  it("se o refresh falha, avisa que a sessão acabou", async () => {
    const expired = vi.fn();
    setSessionExpiredHandler(expired);
    fetchMock
      .mockResolvedValueOnce(json(401, { code: "UNAUTHORIZED" }))
      .mockResolvedValueOnce(json(401, { code: "INVALID_REFRESH_TOKEN" }));

    await expect(api("/me")).rejects.toBeInstanceOf(ApiError);
    expect(expired).toHaveBeenCalledOnce();
  });

  it("login errado não tenta refresh", async () => {
    fetchMock.mockResolvedValueOnce(
      json(401, {
        code: "INVALID_CREDENTIALS",
        detail: "E-mail ou senha inválidos",
      }),
    );

    await expect(
      api("/auth/login", { method: "POST", body: "{}" }),
    ).rejects.toMatchObject({
      code: "INVALID_CREDENTIALS",
    });
    expect(fetchMock).toHaveBeenCalledOnce();
  });
});
