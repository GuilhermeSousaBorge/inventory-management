// Roda antes de cada arquivo de teste: liga os matchers do jest-dom (toBeInTheDocument...),
// limpa o DOM entre testes e preenche APIs do navegador que o jsdom não tem.

import "@testing-library/jest-dom/vitest";
import { cleanup } from "@testing-library/react";
import { afterEach } from "vitest";

if (typeof Element.prototype.hasPointerCapture !== "function") {
  Element.prototype.hasPointerCapture = () => false;
}

if (typeof Element.prototype.scrollIntoView !== "function") {
  Element.prototype.scrollIntoView = () => {};
}

afterEach(() => {
  cleanup();
});
