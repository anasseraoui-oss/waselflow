package com.waselflow.core.customer;

import static com.waselflow.common.tenant.TenantSpecifications.containsPattern;
import static com.waselflow.common.tenant.TenantSpecifications.ofTenant;

import com.waselflow.common.error.ConflictException;
import com.waselflow.common.error.NotFoundException;
import com.waselflow.common.event.core.CoreEvents;
import com.waselflow.common.outbox.OutboxService;
import com.waselflow.common.tenant.Actor;
import com.waselflow.core.config.CoreTopics;
import java.time.Clock;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerRepository customers;
    private final OutboxService outbox;
    private final CoreTopics topics;
    private final Clock clock;

    public CustomerService(CustomerRepository customers, OutboxService outbox, CoreTopics topics, Clock clock) {
        this.customers = customers;
        this.outbox = outbox;
        this.topics = topics;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<Customer> search(UUID tenantId, String query, Boolean active, Pageable pageable) {
        Specification<Customer> spec = ofTenant(tenantId);
        if (query != null && !query.isBlank()) {
            String pattern = containsPattern(query);
            spec = spec.and((root, q, cb) -> cb.or(
                    cb.like(cb.lower(root.get("name")), pattern, '\\'),
                    cb.like(cb.lower(root.get("email")), pattern, '\\'),
                    cb.like(root.get("ice"), pattern, '\\'),
                    cb.like(root.get("phone"), pattern, '\\')));
        }
        if (active != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("active"), active));
        }
        return customers.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public Customer get(UUID tenantId, UUID id) {
        return customers.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new NotFoundException("Customer", id));
    }

    @Transactional
    public Customer create(Actor actor, CustomerDetails details) {
        if (details.ice() != null && customers.existsByTenantIdAndIce(actor.tenantId(), details.ice())) {
            throw iceTaken();
        }
        Customer customer = customers.save(Customer.create(actor, details, clock.instant()));
        publish(customer, CoreEvents.CUSTOMER_CREATED);
        return customer;
    }

    @Transactional
    public Customer update(Actor actor, UUID id, CustomerDetails details, boolean active, Long expectedVersion) {
        Customer customer = get(actor.tenantId(), id);
        checkVersion(customer, expectedVersion);
        if (details.ice() != null
                && customers.existsByTenantIdAndIceAndIdNot(actor.tenantId(), details.ice(), id)) {
            throw iceTaken();
        }
        customer.update(details, active, clock.instant());
        customers.flush();
        publish(customer, CoreEvents.CUSTOMER_UPDATED);
        return customer;
    }

    private void publish(Customer customer, String eventType) {
        outbox.append(customer.getTenantId(), topics.customers(), CoreEvents.AGGREGATE_CUSTOMER, customer.getId(),
                eventType, customer.toEvent());
    }

    static void checkVersion(Customer customer, Long expectedVersion) {
        if (expectedVersion != null && !expectedVersion.equals(customer.getVersion())) {
            throw new org.springframework.dao.OptimisticLockingFailureException("Customer version mismatch");
        }
    }

    private static ConflictException iceTaken() {
        return new ConflictException("ice_already_exists", "Another customer already uses this ICE");
    }
}
