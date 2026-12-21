// Chamadas CRUD repetidas por todo cadastro (unidades, categorias, fornecedores...).
// Todo cadastro do backend segue o mesmo contrato (docs/guias/respostas-e-erros.md):
//   GET    /api/x?search=&active=&page=&size=   lista paginada (PageResponse)
//   GET    /api/x/{id}                          um item
//   POST   /api/x                               cria
//   PUT    /api/x/{id}                          edita
//   POST   /api/x/{id}/deactivate | /activate   desativa e reativa (nada é apagado)
// Então uma fábrica gera as funções, e cada feature só informa o caminho e os tipos
// gerados do OpenAPI. Nenhum tipo é escrito à mão aqui: tudo vem por parâmetro.

import { api } from "./client";

/** Valores aceitos na query string; undefined e "" são omitidos. */
export type QueryParams = Record<string, string | number | boolean | undefined>;

export function toQueryString(params: QueryParams): string {
  const query = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value === undefined || value === "") {
      continue;
    }
    query.set(key, String(value));
  }
  const text = query.toString();
  return text ? `?${text}` : "";
}

export function resourceApi<TResponse, TRequest, TPage>(basePath: string) {
  return {
    list: (params: QueryParams) =>
      api<TPage>(`${basePath}${toQueryString(params)}`),
    get: (id: string) => api<TResponse>(`${basePath}/${id}`),
    create: (input: TRequest) =>
      api<TResponse>(basePath, { method: "POST", body: JSON.stringify(input) }),
    update: (id: string, input: TRequest) =>
      api<TResponse>(`${basePath}/${id}`, {
        method: "PUT",
        body: JSON.stringify(input),
      }),
    deactivate: (id: string) =>
      api<TResponse>(`${basePath}/${id}/deactivate`, { method: "POST" }),
    activate: (id: string) =>
      api<TResponse>(`${basePath}/${id}/activate`, { method: "POST" }),
  };
}

export type ResourceApi<TResponse, TRequest, TPage> = ReturnType<
  typeof resourceApi<TResponse, TRequest, TPage>
>;
