// Rota /previsao (só admin e gerente; o menu esconde e a API responde 403 aos demais).

import { ForecastPage } from "@/features/forecast/components/forecast-page";

export default function Page() {
  return <ForecastPage />;
}
