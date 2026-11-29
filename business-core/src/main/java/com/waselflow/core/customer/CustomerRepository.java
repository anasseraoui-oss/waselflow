package com.waselflow.core.customer;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/** All lookups are tenant-scoped; there is deliberately no tenant-free finder in use. */
public interface CustomerRepository extends JpaRepository<Customer, UUID>, JpaSpecificationExecutor<Customer> {

    Optional<Customer> findByIdAndTenantId(UUID id, UUID tenantId);

    boolean existsByTenantIdAndIce(UUID tenantId, String ice);

    boolean existsByTenantIdAndIceAndIdNot(UUID tenantId, String ice, UUID id);
}
