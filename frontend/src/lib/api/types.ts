import type { components } from "./schema";

/** Atalho para os DTOs gerados do OpenAPI. Ex.: Schema<"UserResponse">. */
export type Schema<Name extends keyof components["schemas"]> =
  components["schemas"][Name];
