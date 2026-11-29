package com.waselflow.core.product;

import static com.waselflow.common.tenant.TenantSpecifications.containsPattern;
import static com.waselflow.common.tenant.TenantSpecifications.ofTenant;

import com.waselflow.common.error.ConflictException;
import com.waselflow.common.error.NotFoundException;
import com.waselflow.common.tenant.Actor;
import java.time.Clock;
import java.util.UUID;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private final ProductRepository products;
    private final Clock clock;

    public ProductService(ProductRepository products, Clock clock) {
        this.products = products;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<Product> search(UUID tenantId, String query, Boolean active, Pageable pageable) {
        Specification<Product> spec = ofTenant(tenantId);
        if (query != null && !query.isBlank()) {
            String pattern = containsPattern(query);
            spec = spec.and((root, q, cb) -> cb.or(
                    cb.like(cb.lower(root.get("name")), pattern, '\\'),
                    cb.like(cb.lower(root.get("sku")), pattern, '\\')));
        }
        if (active != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("active"), active));
        }
        return products.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public Product get(UUID tenantId, UUID id) {
        return products.findByIdAndTenantId(id, tenantId).orElseThrow(() -> new NotFoundException("Product", id));
    }

    @Transactional
    public Product create(Actor actor, ProductDetails details) {
        if (products.skuExists(actor.tenantId(), details.sku())) {
            throw skuTaken();
        }
        return products.save(Product.create(actor, details, clock.instant()));
    }

    @Transactional
    public Product update(Actor actor, UUID id, ProductDetails details, boolean active, Long expectedVersion) {
        Product product = get(actor.tenantId(), id);
        if (expectedVersion != null && !expectedVersion.equals(product.getVersion())) {
            throw new OptimisticLockingFailureException("Product version mismatch");
        }
        if (products.skuExistsOnOther(actor.tenantId(), details.sku(), id)) {
            throw skuTaken();
        }
        product.update(details, active, clock.instant());
        products.flush();
        return product;
    }

    private static ConflictException skuTaken() {
        return new ConflictException("sku_already_exists", "Another product already uses this SKU");
    }
}
