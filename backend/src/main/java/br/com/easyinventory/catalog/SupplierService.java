package br.com.easyinventory.catalog;

import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.catalog.Supplier.SupplierData;
import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.api.SearchPattern;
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

    public SupplierService(SupplierRepository supplierRepository) {
        this.supplierRepository = supplierRepository;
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
        return SupplierResponse.from(supplierRepository.save(Supplier.create(data)));
    }

    @Transactional
    public SupplierResponse update(UUID id, SupplierRequest request) {
        Supplier supplier = findById(id);
        SupplierData data = toData(request);
        if (data.cnpj() != null && supplierRepository.existsByCnpjAndIdNot(data.cnpj(), id)) {
            throw cnpjTaken();
        }
        supplier.update(data);
        return SupplierResponse.from(supplier);
    }

    @Transactional
    public SupplierResponse deactivate(UUID id) {
        Supplier supplier = findById(id);
        supplier.deactivate();
        return SupplierResponse.from(supplier);
    }

    @Transactional
    public SupplierResponse activate(UUID id) {
        Supplier supplier = findById(id);
        supplier.activate();
        return SupplierResponse.from(supplier);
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
