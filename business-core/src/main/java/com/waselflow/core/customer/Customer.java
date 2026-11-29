package com.waselflow.core.customer;

import com.waselflow.common.event.core.CoreEvents;
import com.waselflow.common.tenant.Actor;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "customer")
public class Customer {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CustomerType type;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 15)
    private String ice;

    @Column(length = 254)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(length = 100)
    private String city;

    @Column(length = 500)
    private String address;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_by", nullable = false, updatable = false, length = 100)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected Customer() {
    }

    public static Customer create(Actor actor, CustomerDetails details, Instant now) {
        Customer customer = new Customer();
        customer.id = UUID.randomUUID();
        customer.tenantId = actor.tenantId();
        customer.createdBy = actor.userId();
        customer.createdAt = now;
        customer.active = true;
        customer.apply(details, now);
        return customer;
    }

    public void update(CustomerDetails details, boolean active, Instant now) {
        this.active = active;
        apply(details, now);
    }

    private void apply(CustomerDetails details, Instant now) {
        this.type = details.type();
        this.name = details.name();
        this.ice = details.ice();
        this.email = details.email();
        this.phone = details.phone();
        this.city = details.city();
        this.address = details.address();
        this.updatedAt = now;
    }

    public CoreEvents.CustomerChanged toEvent() {
        return new CoreEvents.CustomerChanged(id, type.name(), name, ice, email, phone, city, address, active);
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public CustomerType getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public String getIce() {
        return ice;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getCity() {
        return city;
    }

    public String getAddress() {
        return address;
    }

    public boolean isActive() {
        return active;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }
}
