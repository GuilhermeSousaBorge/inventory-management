package br.com.easyinventory.catalog;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.catalog.Supplier.SupplierData;
import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.api.SearchPattern;
import br.com.easyinventory.shared.audit.AuditAction;
import br.com.easyinventory.shared.audit.AuditEntity;
import br.com.easyinventory.shared.audit.AuditEvent;
import br.com.easyinventory.shared.domain.Cnpj;
import br.com.easyinventory.shared.domain.Email;
import br.com.easyinventory.shared.error.ConflictException;
import br.com.easyinventory.shared.error.InvalidDataException;
import br.com.easyinventory.shared.error.NotFoundException;

/**
 * Regras de fornecedores. O nome pode repetir (duas filiais do mesmo atacadista), mas o
 * CNPJ, quando informado, é único.
 */
@Service
public class SupplierService {

    private final SupplierRepository supplierRepository;
    private final ApplicationEventPublisher events;

    public SupplierService(SupplierRepository supplierRepository, ApplicationEventPublisher events) {
        this.supplierRepository = supplierRepository;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public PageResponse<SupplierResponse> list(String search, Boolean active, Pageable pageable) {
        return PageResponse.from(supplierRepository.search(SearchPattern.contains(search), active, pageable),
                SupplierResponse::from);
    }

    @Transactional(readOnly = true)
    public SupplierResponse get(UUID id) {
        return SupplierResponse.from(findById(id));
    }

    @Transactional
    public SupplierResponse create(SupplierRequest request) {
        SupplierData data = toData(request);
        if (data.cnpj() != null && supplierRepository.existsByCnpj(data.cnpj())) {
            throw cnpjTaken();
        }
        SupplierResponse created = SupplierResponse.from(supplierRepository.save(Supplier.create(data)));
        events.publishEvent(AuditEvent.created(AuditEntity.SUPPLIER, created.id(), created.name(), created));
        return created;
    }

    @Transactional
    public SupplierResponse update(UUID id, SupplierRequest request) {
        Supplier supplier = findById(id);
        SupplierResponse before = SupplierResponse.from(supplier);
        SupplierData data = toData(request);
        if (data.cnpj() != null && supplierRepository.existsByCnpjAndIdNot(data.cnpj(), id)) {
            throw cnpjTaken();
        }
        supplier.update(data);
        SupplierResponse after = SupplierResponse.from(supplier);
        events.publishEvent(AuditEvent.updated(AuditEntity.SUPPLIER, id, after.name(), before, after));
        return after;
    }

    @Transactional
    public SupplierResponse deactivate(UUID id) {
        Supplier supplier = findById(id);
        supplier.deactivate();
        SupplierResponse response = SupplierResponse.from(supplier);
        events.publishEvent(AuditEvent.of(AuditAction.DEACTIVATED, AuditEntity.SUPPLIER, id, response.name()));
        return response;
    }

    @Transactional
    public SupplierResponse activate(UUID id) {
        Supplier supplier = findById(id);
        supplier.activate();
        SupplierResponse response = SupplierResponse.from(supplier);
        events.publishEvent(AuditEvent.of(AuditAction.ACTIVATED, AuditEntity.SUPPLIER, id, response.name()));
        return response;
    }

    /** Fornecedor escolhido numa compra (módulo purchases): precisa existir e estar ativo. */
    @Transactional(readOnly = true)
    public CatalogRef requireActiveRef(UUID id) {
        Supplier supplier = requireActive(id);
        return new CatalogRef(supplier.getId(), supplier.getName());
    }

    /** Nomes de vários fornecedores numa consulta só (lista de compras). */
    @Transactional(readOnly = true)
    public Map<UUID, CatalogRef> refs(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return supplierRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Supplier::getId, supplier -> new CatalogRef(supplier.getId(),
                        supplier.getName())));
    }

    /** Usado pelo IngredientService: fornecedor padrão precisa existir e estar ativo. */
    @Transactional(readOnly = true)
    Supplier requireActive(UUID id) {
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new InvalidDataException("Fornecedor não encontrado", "INVALID_SUPPLIER"));
        if (supplier.isActive()) {
            return supplier;
        }
        throw new InvalidDataException("O fornecedor está desativado", "INVALID_SUPPLIER");
    }

    /** Texto da requisição vira tipo; um CNPJ ou e-mail inválido para aqui com 400. */
    private static SupplierData toData(SupplierRequest request) {
        return new SupplierData(request.name(), toCnpj(request.cnpj()), request.contactName(), request.phone(),
                toEmail(request.email()));
    }

    private static Cnpj toCnpj(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return new Cnpj(value);
    }

    private static Email toEmail(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return new Email(value);
    }

    private Supplier findById(UUID id) {
        return supplierRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Fornecedor não encontrado", "SUPPLIER_NOT_FOUND"));
    }

    private static ConflictException cnpjTaken() {
        return new ConflictException("Já existe um fornecedor com este CNPJ", "SUPPLIER_CNPJ_TAKEN");
    }
}
