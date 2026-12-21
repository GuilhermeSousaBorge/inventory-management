# 003. Monolito em camadas simples, com SOLID e Object Calisthenics

- **Data:** 2026-12-21
- **Status:** aceita

## Contexto
O legado já organizava por domínio, mas cada entidade tinha setters públicos e as regras ficavam espalhadas nos services. Alternativas avaliadas: Spring Modulith e arquitetura hexagonal.

## Decisão
`Controller → Service → Repository`, um pacote por módulo (`br.com.easyinventory.<modulo>`), como no GymApp. Por cima disso:

- **SOLID onde paga:** uma responsabilidade por camada; interface só nas bordas externas (e-mail, WhatsApp, arquivos); aberto/fechado só onde há variação real.
- **Object Calisthenics (3 regras):** primitivos com significado viram tipos (`Email`, `Quantity`, `Money`); sem `else`, com cláusulas de guarda; entidades sem setters, com o estado mudando por métodos de regra.

## Consequências
- Poucos arquivos por funcionalidade; fácil de seguir e depurar.
- `Quantity` (valor + unidade de medida) impede somar kg com g sem conversão explícita.
- Um módulo só chama outro pelo Service público dele; nada impede isso em tempo de compilação, então a revisão de código precisa cuidar.
- Trocar framework ou banco seria trabalhoso; aceitamos.
