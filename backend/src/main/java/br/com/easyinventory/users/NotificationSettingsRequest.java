package br.com.easyinventory.users;

import jakarta.validation.constraints.NotNull;

/**
 * Avisos que a pessoa quer receber ("Minha conta").
 *
 * Boolean, e não boolean: com o tipo primitivo, um corpo sem o campo viraria false e
 * desligaria o aviso sem ninguém pedir. Assim vira erro 400.
 */
public record NotificationSettingsRequest(@NotNull Boolean stockSummaryEnabled) {
}
