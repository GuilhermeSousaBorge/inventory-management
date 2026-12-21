package br.com.easyinventory.notifications;

/**
 * Falha ao enviar um aviso, qualquer que seja o canal. Quem envia não precisa conhecer os
 * erros próprios de cada tecnologia (MailException, no e-mail). Nunca chega à API: o envio
 * roda agendado, sem ninguém esperando a resposta.
 */
public class NotificationException extends RuntimeException {

    public NotificationException(String message, Throwable cause) {
        super(message, cause);
    }
}
