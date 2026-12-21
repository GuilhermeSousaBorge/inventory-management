/** Erro por campo, como o backend devolve em "errors" no ProblemDetail. */
export type FieldError = { field: string; message: string };

/**
 * Todo erro da API vira um ApiError. O `code` é estável (ex.: INVALID_CREDENTIALS)
 * e é ele que a tela usa para decidir o que fazer; a mensagem é só para exibir.
 */
export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly fieldErrors: FieldError[];

  constructor(
    status: number,
    code: string,
    message: string,
    fieldErrors: FieldError[] = [],
  ) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

type ProblemDetail = {
  detail?: string;
  title?: string;
  code?: string;
  errors?: FieldError[];
};

export async function toApiError(response: Response): Promise<ApiError> {
  const body = (await response.json().catch(() => ({}))) as ProblemDetail;
  const message =
    body.detail ?? body.title ?? "Erro inesperado. Tente novamente.";
  return new ApiError(
    response.status,
    body.code ?? "UNKNOWN",
    message,
    body.errors ?? [],
  );
}
