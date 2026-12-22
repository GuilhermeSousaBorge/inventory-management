// Rota /minha-conta: avisos por e-mail (admin e gerente) e troca da própria senha
// (qualquer perfil).

import { PageHeader } from "@/components/resource/page-header";
import { ChangePasswordForm } from "@/features/account/components/change-password-form";
import { NotificationSettings } from "@/features/account/components/notification-settings";

export default function Page() {
  return (
    <section className="space-y-8">
      <PageHeader title="Minha conta" description="Os seus avisos e a senha." />
      <NotificationSettings />
      <section aria-labelledby="password" className="space-y-4">
        <h2 id="password" className="text-lg font-semibold">
          Trocar a senha
        </h2>
        <ChangePasswordForm />
      </section>
    </section>
  );
}
