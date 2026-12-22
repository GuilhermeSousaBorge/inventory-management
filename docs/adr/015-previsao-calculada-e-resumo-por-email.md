# 015. Previsão de compras calculada pela média e resumo diário por e-mail

- **Data:** 2026-12-21
- **Status:** aceita

## Contexto
A F5 entrega a previsão de compras (RF08) e o aviso fora do sistema. Guilherme aprovou as cinco recomendações em 2026-12-21. Era preciso decidir:

1. como prever o consumo e quanto sugerir;
2. o que o sistema faz com a sugestão;
3. por qual canal avisar, quando e para quem;
4. como não mandar o mesmo aviso duas vezes.

Opções avaliadas para o canal:

| Opção | Prós | Contras |
| --- | --- | --- |
| **A. E-mail por SMTP** | Padrão aberto: troca de provedor sem mudar código; dá para testar sem conta nenhuma | Pode cair no spam; nem todo gerente abre e-mail |
| B. WhatsApp (API oficial da Meta) | Todo mundo lê | Exige conta na Meta e modelo de mensagem aprovado, e cobra por mensagem |

Opções avaliadas para o momento:

| Opção | Prós | Contras |
| --- | --- | --- |
| **A. Resumo diário** | Um e-mail por dia, na hora de decidir a compra | Quem acaba ao meio-dia só aparece no dia seguinte (mas já está no Início) |
| B. Na hora em que o item cai abaixo do mínimo | Mais rápido | Num sábado cheio viram dezenas de e-mails, e a pessoa passa a ignorar |

## Decisão
- **Uso previsto:** média diária dos últimos 28 dias completos (até ontem), por ingrediente e unidade. Conta a baixa dos pedidos menos os estornos, mais o desperdício. O descarte por validade fica de fora. Ingrediente usado há menos de 28 dias divide só pelos dias que tem; com menos de 7, não há sugestão.
- **Sugestão:** `média × dias a cobrir + mínimo − saldo − compras pendentes`, nunca negativa, arredondada para cima até 1 g, 1 ml ou 1 un. A pessoa escolhe os dias (1 a 60, padrão 7), já contando a entrega. Saldo negativo conta como zero e aparece marcado.
- **Nada é guardado nem comprado sozinho.** A previsão é calculada na hora, como os relatórios (ADR 014). A tela abre o formulário de compra preenchido, e a pessoa confere e salva.
- **Canal: e-mail por SMTP**, atrás da interface `NotificationChannel`. Em dev, o Mailpit no Docker Compose captura as mensagens. É uma exceção ao "só Postgres" do ADR 006, porque sem ele não dá para testar o envio.
- **Resumo diário às 8h**, no fuso da pizzaria, só quando há item negativo ou abaixo do mínimo. Vai para admins e gerentes ativos, cada um com as unidades que enxerga. Cada pessoa desliga em "Minha conta".
- **Um por dia:** a tabela `stock_summary_deliveries` tem índice único em (usuário, dia). O envio só acontece depois de reservar a linha com um `INSERT ... ON CONFLICT` atômico. O agendamento repete a cada 15 minutos até 11h45, e as repetições só retomam o que falhou ou o que o servidor perdeu por estar fora do ar.
- **Desligado por padrão** (`NOTIFICATIONS_ENABLED=false`): o backend sobe sem servidor de e-mail.

## Consequências
- A média não enxerga feriado, promoção nem tendência. Um caminho futuro é a média por dia da semana.
- A previsão usa o uso registrado: se a ficha técnica estiver errada, a sugestão também estará.
- Se o servidor cair no meio de um envio, a linha fica em `SENDING` e a pessoa pode ficar sem o resumo daquele dia. Entre "talvez faltar" e "talvez repetir", escolhemos faltar: os alertas continuam no Início.
- WhatsApp entra como outra implementação de `NotificationChannel`. Vai faltar guardar o telefone de cada pessoa e o canal preferido.
- `stock_summary_deliveries.user_id` tem chave estrangeira para `users`: teste que apague usuários depois de enviar resumos de verdade precisa apagar a tabela antes.
- Em produção é preciso configurar o SMTP e o endereço público do sistema (`APP_PUBLIC_URL`).
