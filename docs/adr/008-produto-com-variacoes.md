# 008. Produto do cardápio com variações

- **Data:** 2026-12-21
- **Status:** aceita

## Contexto
No legado, "Margherita P", "Margherita M" e "Margherita G" eram três produtos (`UNIQUE(name, size)`), cada um com a ficha técnica copiada. Bebidas e bordas não têm tamanho, mas precisavam de um.

## Decisão
Um produto (ex.: Margherita) tem uma ou mais variações (ex.: P, M, G, ou "única" para uma bebida). Preço e ficha técnica ficam na variação. O pedido registra a variação vendida.

## Consequências
- Cardápio sem duplicação; mudar o nome muda em todos os tamanhos.
- A baixa automática lê a ficha técnica da variação.
- Uma tabela a mais (`product_variants`) em relação ao legado.
