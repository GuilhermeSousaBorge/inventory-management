# Previsão de compras e avisos

Como o Easy Inventory sugere o que comprar e como manda o resumo diário do estoque por e-mail. Módulos `forecast` e `notifications` (F5). As regras estão em [`dominio.md`](../dominio.md#previsão-de-compras-e-avisos-f5); a decisão técnica, no [ADR 015](../adr/015-previsao-calculada-e-resumo-por-email.md).

## Previsão de compras

```text
GET /api/units/{unitId}/purchase-forecast?days=7
```

Só admin e gerente. Fica embaixo da unidade porque a conta parte do saldo, que é sempre de uma loja.

### A conta

```text
sugestão = média por dia × dias a cobrir + mínimo − saldo − compras pendentes
           4 kg          × 7             + 5 kg   − 10 kg − 8 kg              = 15 kg
```

A fórmula mora em `PurchaseSuggestion`, um `record` sem banco e sem Spring. O `ForecastService` só busca os números e entrega a ela. Separar a conta da busca deixa a regra legível num lugar só e testável em milissegundos (`PurchaseSuggestionTest`).

| Número | De onde vem |
| --- | --- |
| Uso | `StockService.totals`: `ORDER_CONSUMPTION` + `ORDER_REVERSAL` + `WASTE` |
| Dias de histórico | `StockService.firstUses`: a data do primeiro uso |
| Saldo e mínimo | `StockService.levels` |
| Compras pendentes | `PurchaseService.pendingQuantities` |
| Custo estimado | `PurchaseService.averageCosts`, o mesmo dos relatórios |

### Detalhes que mudam o resultado

- **28 dias, e não 30.** São 4 semanas completas: cada dia da semana aparece 4 vezes. Em 30 dias, dois dias da semana apareceriam 5 vezes; se fossem sexta e sábado, a média subiria sem motivo.
- **O histórico termina ontem.** Às 9h da manhã quase nada foi vendido; contar hoje como um dia inteiro puxaria a média para baixo.
- **Ingrediente novo divide só pelos dias que tem.** Usado pela primeira vez há 10 dias, divide por 10. Com menos de 7 dias, a sugestão vem `null` e a tela mostra "Histórico insuficiente".
- **Descarte por validade não conta como uso.** Se vencer entrasse na média, comprar demais faria o sistema sugerir comprar mais ainda.
- **Saldo negativo conta como zero.** A prateleira não tem "menos 2 kg": é um erro de contagem. Somar esse erro à compra faria comprar demais. O item vem com `needsAdjustment: true`.
- **Arredonda para cima, no fim.** Não existe meia caixa de pizza, e faltar é pior que sobrar 1 g. A conta usa o uso total e os dias, e não a média já arredondada que aparece na tela.

### Índice parcial

"Quando foi o primeiro uso?" olha todo o histórico, que só cresce. O índice `stock_movements_usage_idx` (V6) guarda só os movimentos de uso, em ordem de (unidade, ingrediente, data). Para o Postgres usar um índice parcial, a consulta precisa ter a **mesma condição** do índice; por isso os tipos estão escritos na consulta `firstUses`, e não passados como parâmetro.

### Na tela

`/previsao` (`features/forecast/`). A API devolve tudo; a tela separa em "o que comprar" (por fornecedor padrão), "Histórico insuficiente" e "Já cobertos".

- **"Criar compra"** abre o mesmo `PurchaseFormDialog` da tela de Compras, com a propriedade `draft`. Nada é gravado até salvar. Depois de salvar, a compra fica pendente, entra na conta, e o grupo some da lista.
- **Sem custo médio, o valor abre vazio**, e não "0,00": a pessoa precisa digitar o preço, em vez de aceitar um zero sem perceber.
- **Fornecedor desativado** não aparece como padrão, porque a compra com ele seria recusada. O item vai para "Sem fornecedor padrão".
- **Trocar de loja não mostra os números da anterior** enquanto carrega (`placeholderData` em `hooks.ts`). Seria fácil comprar para a loja errada.

## Resumo diário do estoque

```text
StockSummarySchedule   relógio: 8h às 11h45, a cada 15 min, no fuso da pizzaria
  └─ StockSummaryService.sendToday()
       ├─ UserService.stockSummaryRecipients()   admins e gerentes ativos com o aviso ligado
       └─ para cada pessoa:
            ├─ claim    reserva o dia no banco; se outro já reservou, para aqui
            ├─ AlertService.stockAlerts(pessoa)   o mesmo do painel do Início
            ├─ NotificationChannel.send           EmailChannel → SMTP
            └─ finish   SENT, EMPTY ou FAILED
```

O alcance vem do próprio `AlertService`: o e-mail nunca mostra uma unidade que a pessoa não veria na tela.

### Um por dia, mesmo com falha

O problema: o servidor pode reiniciar às 8h01, o SMTP pode cair, e um dia pode haver dois servidores rodando. "Consulta se já enviou; se não, envia" falha quando dois consultam ao mesmo tempo.

A solução é **reservar antes de enviar**, com um comando atômico:

```sql
insert into stock_summary_deliveries (...) values (..., 'SENDING')
on conflict (user_id, summary_date) do update set status = 'SENDING', ...
    where stock_summary_deliveries.status = 'FAILED'
```

O índice único (pessoa, dia) deixa só um passar. Quem recebe "1 linha" envia; quem recebe "0 linhas" para.

| Status | Quer dizer | Tenta de novo hoje? |
| --- | --- | --- |
| `SENDING` | Reservado, enviando | Não |
| `SENT` | Enviado | Não |
| `EMPTY` | Não havia alerta na hora do resumo | Não, mesmo que um item caia depois |
| `FAILED` | O envio falhou | Sim, na próxima rodada |

**O envio fica fora de transação.** `claim` e `finish` fazem commit cada um por si. Se tudo fosse uma transação só, um SMTP lento prenderia uma conexão do banco, e um rollback apagaria a reserva de um e-mail que já saiu.

**O erro de uma pessoa não para as outras.** O `deliver` captura a exceção, grava `FAILED` e segue. A mensagem do log identifica a pessoa só pelo id.

### Por que uma interface aqui

O projeto evita interface com uma implementação só, menos nas **bordas externas**. O `NotificationChannel` é uma borda: o WhatsApp entraria como outra classe, e nos testes o `RecordingChannel` toma o lugar do e-mail e só anota.

### Ligar e desligar

- **No servidor:** `NOTIFICATIONS_ENABLED`. Com `false` (o padrão), a classe do agendamento nem existe (`@ConditionalOnProperty`).
- **Cada pessoa:** "Minha conta", `PUT /api/me/notifications`. O campo é `Boolean`, e não `boolean`: com o tipo primitivo, um corpo vazio viraria `false` e desligaria o aviso sem ninguém pedir.

## Testar o e-mail em dev

1. `docker compose up -d` sobe também o Mailpit, um servidor de e-mail falso: recebe tudo e não entrega nada.
2. No `.env`, `NOTIFICATIONS_ENABLED=true` e `STOCK_SUMMARY_CRON=0 * * * * *` (todo minuto).
3. Suba o backend e deixe um ingrediente abaixo do mínimo.
4. Veja a mensagem em `http://localhost:8025`.

Para receber de novo no mesmo dia, apague a reserva: `delete from stock_summary_deliveries;`.

## Enviar de verdade (Gmail)

```properties
SMTP_HOST=smtp.gmail.com
SMTP_PORT=587
SMTP_AUTH=true
SMTP_STARTTLS=true
SMTP_USERNAME=conta@gmail.com
SMTP_PASSWORD=senha-de-app
MAIL_FROM=Easy Inventory <conta@gmail.com>
```

A senha é uma **senha de app** (exige verificação em duas etapas na conta Google), nunca a senha da conta. Fica só no ambiente do servidor.

Dois cuidados no `application.yaml`:

- **Limites de tempo** (`mail.smtp.*timeout`): o padrão do JavaMail é esperar para sempre.
- **`management.health.mail.enabled: false`**: o Spring inclui o SMTP no `/actuator/health` sozinho. Sem isso, o e-mail fora do ar marcaria a API inteira como fora do ar.

## Testes

- `PurchaseSuggestionTest`: a fórmula, com o exemplo acima, arredondamento e saldo negativo.
- `ForecastControllerTest`: o que conta como uso, histórico curto, compras pendentes, custo, acesso. Como não há lançamento retroativo, o teste cria o movimento pela API e muda a data dele no banco.
- `StockSummaryServiceTest`: quem recebe, um por dia, nova tentativa depois de falha, aviso desligado.
- `EmailChannelTest`: o texto do e-mail, com o servidor simulado.
- `forecast-page.test.tsx`, `notification-settings.test.tsx`: a tela, a compra preenchida e a opção em "Minha conta".
