package com.waselflow.core.product;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {

    Optional<Product> findByIdAndTenantId(UUID id, UUID tenantId);

    List<Product> findByTenantIdAndIdIn(UUID tenantId, Collection<UUID> ids);

    @Query("select count(p) > 0 from Product p where p.tenantId = :tenantId and lower(p.sku) = lower(:sku)")
    boolean skuExists(@Param("tenantId") UUID tenantId, @Param("sku") String sku);

    @Query("select count(p) > 0 from Product p where p.tenantId = :tenantId and lower(p.sku) = lower(:sku) "
            + "and p.id <> :id")
    boolean skuExistsOnOther(@Param("tenantId") UUID tenantId, @Param("sku") String sku, @Param("id") UUID id);
}
