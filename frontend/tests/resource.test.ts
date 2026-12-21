// Fábrica de chamadas CRUD e montagem da query string.

import { beforeEach, describe, expect, it, vi } from "vitest";
import { resourceApi, toQueryString } from "@/lib/api/resource";

describe("toQueryString", () => {
  it("omite valores vazios e indefinidos", () => {
    expect(
      toQueryString({ search: "", active: undefined, page: 0, size: 20 }),
    ).toBe("?page=0&size=20");
  });

  it("codifica texto da busca", () => {
    expect(toQueryString({ search: "pão & cia" })).toBe(
      "?search=p%C3%A3o+%26+cia",
    );
  });

  it("sem parâmetros devolve vazio", () => {
    expect(toQueryString({})).toBe("");
  });
});

describe("resourceApi", () => {
  const fetchMock = vi.fn();

  beforeEach(() => {
    fetchMock.mockReset();
    fetchMock.mockImplementation(
      async () => new Response("{}", { status: 200 }),
    );
    vi.stubGlobal("fetch", fetchMock);
    // biome-ignore lint/suspicious/noDocumentCookie: o client.ts lê o XSRF-TOKEN de document.cookie
    document.cookie = "XSRF-TOKEN=abc";
  });

  it("monta as rotas do contrato de cadastro", async () => {
    const units = resourceApi<unknown, { name: string }, unknown>("/units");

    await units.list({ active: true, page: 1 });
    await units.update("42", { name: "Centro" });
    await units.deactivate("42");

    expect(
      fetchMock.mock.calls.map(([url, init]) => [url, init.method]),
    ).toEqual([
      ["/api/units?active=true&page=1", "GET"],
      ["/api/units/42", "PUT"],
      ["/api/units/42/deactivate", "POST"],
    ]);
  });
});
