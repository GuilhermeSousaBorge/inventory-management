// Rota /minha-conta: troca da própria senha, para qualquer perfil.

import { PageHeader } from "@/components/resource/page-header";
import { ChangePasswordForm } from "@/features/account/components/change-password-form";

export default function Page() {
  return (
    <section className="space-y-6">
      <PageHeader title="Minha conta" description="Troque a sua senha." />
      <ChangePasswordForm />
    </section>
  );
}
