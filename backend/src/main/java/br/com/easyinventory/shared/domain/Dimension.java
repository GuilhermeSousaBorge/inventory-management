package br.com.easyinventory.shared.domain;

/**
 * Grandeza física de uma medida. Só se converte entre medidas da mesma grandeza:
 * kg vira g, mas kg nunca vira L (para isso seria preciso a densidade de cada produto).
 */
public enum Dimension {
    MASS,
    VOLUME,
    COUNT
}
