// Rota /auditoria (só admin; o menu esconde dos outros e a API responde 403).

import { AuditPage } from "@/features/audit/components/audit-page";

export default function Page() {
  return <AuditPage />;
}
