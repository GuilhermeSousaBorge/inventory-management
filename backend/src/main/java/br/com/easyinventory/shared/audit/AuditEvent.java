package br.com.easyinventory.shared.audit;

import java.util.UUID;

/**
 * Pedido de registro na auditoria, publicado pelos services com o
 * ApplicationEventPublisher do Spring. Quem grava é o módulo audit (AuditListener).
 *
 * Por que um evento, e não uma chamada direta ao AuditService: se cada módulo chamasse o
 * audit, o audit precisaria ser visto por todos e qualquer mudança nele mexeria em todos.
 * Com o evento em shared, os módulos só dizem "aconteceu isto"; quem escuta decide o que
 * fazer. É a mesma técnica que users já usa para avisar o auth (UserAccessRevokedEvent).
 *
 * O ouvinte é síncrono (@EventListener comum): roda na mesma thread e na mesma transação
 * de quem publicou. Se a operação falhar e der rollback, o registro da auditoria some
 * junto, e nunca fica "editou o preço" de uma edição que não aconteceu.
 *
 * before e after são os DTOs de resposta antes e depois da mudança (UnitResponse,
 * IngredientResponse...). O módulo audit os transforma em JSON e guarda só os campos que
 * mudaram. Por usar o DTO de resposta, nada que não sai na API (hash de senha) vai para
 * a auditoria.
 *
 * @param actorId quem fez; null usa a pessoa logada na requisição (o caso comum). O login
 *                informa direto, porque nessa hora ainda não há ninguém logado
 * @param unitId  unidade envolvida, quando a ação é de uma unidade (compra, mínimo)
 * @param label   nome legível do registro no momento da ação ("Mussarela"), para a tela
 *                da auditoria não depender do registro existir ou ter o mesmo nome hoje
 * @param before  estado antes; null numa criação ou numa ação sem detalhes
 * @param after   estado depois; null numa ação sem detalhes
 */
public record AuditEvent(UUID actorId, AuditAction action, AuditEntity entity, UUID entityId, UUID unitId,
        String label, Object before, Object after) {

    /** Registro novo: todos os campos aparecem como "antes: nada, depois: valor". */
    public static AuditEvent created(AuditEntity entity, UUID id, String label, Object after) {
        return new AuditEvent(null, AuditAction.CREATED, entity, id, null, label, null, after);
    }

    /** Edição: a auditoria guarda só o que mudou entre before e after. */
    public static AuditEvent updated(AuditEntity entity, UUID id, String label, Object before, Object after) {
        return new AuditEvent(null, AuditAction.UPDATED, entity, id, null, label, before, after);
    }

    /** Ação que se explica sozinha (desativar, receber compra, redefinir senha). */
    public static AuditEvent of(AuditAction action, AuditEntity entity, UUID id, String label) {
        return new AuditEvent(null, action, entity, id, null, label, null, null);
    }

    /** O mesmo evento, marcando a unidade envolvida (para o filtro por unidade da tela). */
    public AuditEvent inUnit(UUID unit) {
        return new AuditEvent(actorId, action, entity, entityId, unit, label, before, after);
    }

    /** Login certo: quem entrou é o próprio usuário. */
    public static AuditEvent loginSucceeded(UUID userId, String email) {
        return new AuditEvent(userId, AuditAction.LOGIN_SUCCEEDED, AuditEntity.SESSION, userId, null, email, null,
                null);
    }

    /**
     * Login recusado: guarda só o e-mail digitado (nunca a senha). Não diz se o e-mail
     * existe, do mesmo jeito que a resposta do login não diz.
     */
    public static AuditEvent loginFailed(String email) {
        return new AuditEvent(null, AuditAction.LOGIN_FAILED, AuditEntity.SESSION, null, null, email, null, null);
    }
}
