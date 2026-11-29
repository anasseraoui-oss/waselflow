package com.waselflow.core.order;

import com.waselflow.common.error.BusinessRuleException;
import com.waselflow.common.event.core.CoreEvents;
import com.waselflow.common.money.Money;
import com.waselflow.common.tenant.Actor;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Sales order aggregate: owns its lines and enforces the lifecycle in {@link OrderStatus}. */
@Entity
@Table(name = "sales_order")
public class SalesOrder {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(nullable = false, updatable = false, length = 30)
    private String number;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(length = 2000)
    private String notes;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "tax_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal taxTotal;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal total;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "fulfilled_at")
    private Instant fulfilledAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancel_reason", length = 500)
    private String cancelReason;

    @Column(name = "created_by", nullable = false, updatable = false, length = 100)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<OrderLine> lines = new ArrayList<>();

    protected SalesOrder() {
    }

    public static SalesOrder draft(Actor actor, String number, UUID customerId, String notes, Instant now) {
        SalesOrder order = new SalesOrder();
        order.id = UUID.randomUUID();
        order.tenantId = actor.tenantId();
        order.number = number;
        order.customerId = customerId;
        order.status = OrderStatus.DRAFT;
        order.currency = Money.DEFAULT_CURRENCY;
        order.notes = notes;
        order.subtotal = Money.zero();
        order.taxTotal = Money.zero();
        order.total = Money.zero();
        order.createdBy = actor.userId();
        order.createdAt = now;
        order.updatedAt = now;
        return order;
    }

    /** Replaces customer, notes and all lines. Only allowed while DRAFT. */
    public void edit(UUID customerId, String notes, List<PricedLine> pricedLines, Instant now) {
        requireStatus(OrderStatus.DRAFT, "order_not_editable", "Only draft orders can be edited");
        if (pricedLines.size() > OrderPricing.MAX_LINES) {
            throw new BusinessRuleException("too_many_lines", "An order can have at most "
                    + OrderPricing.MAX_LINES + " lines");
        }
        OrderPricing.Totals totals = OrderPricing.sum(pricedLines.stream().map(PricedLine::amounts).toList());
        this.customerId = customerId;
        this.notes = notes;
        this.lines.clear();
        for (int i = 0; i < pricedLines.size(); i++) {
            this.lines.add(new OrderLine(this, i + 1, pricedLines.get(i)));
        }
        this.subtotal = totals.subtotal();
        this.taxTotal = totals.taxTotal();
        this.total = totals.total();
        this.updatedAt = now;
    }

    public void confirm(Instant now) {
        requireStatus(OrderStatus.DRAFT, "order_not_draft", "Only draft orders can be confirmed");
        if (lines.isEmpty()) {
            throw new BusinessRuleException("order_has_no_lines", "An order needs at least one line to be confirmed");
        }
        this.status = OrderStatus.CONFIRMED;
        this.confirmedAt = now;
        this.updatedAt = now;
    }

    /** @return true if the order had been confirmed (downstream services must be told) */
    public boolean cancel(String reason, Instant now) {
        if (status != OrderStatus.DRAFT && status != OrderStatus.CONFIRMED) {
            throw new BusinessRuleException("order_not_cancellable",
                    "Only draft or confirmed orders can be cancelled");
        }
        boolean wasConfirmed = status == OrderStatus.CONFIRMED;
        if (wasConfirmed && (reason == null || reason.isBlank())) {
            throw new BusinessRuleException("cancel_reason_required", "A reason is required to cancel a confirmed order");
        }
        this.status = OrderStatus.CANCELLED;
        this.cancelReason = reason == null || reason.isBlank() ? null : reason.trim();
        this.cancelledAt = now;
        this.updatedAt = now;
        return wasConfirmed;
    }

    public void fulfill(Instant now) {
        requireStatus(OrderStatus.CONFIRMED, "order_not_confirmed", "Only confirmed orders can be fulfilled");
        this.status = OrderStatus.FULFILLED;
        this.fulfilledAt = now;
        this.updatedAt = now;
    }

    public CoreEvents.OrderConfirmed toConfirmedEvent(CoreEvents.CustomerChanged customer) {
        return new CoreEvents.OrderConfirmed(id, number, customer, currency, subtotal, taxTotal, total, confirmedAt,
                lines.stream().map(OrderLine::toEvent).toList());
    }

    private void requireStatus(OrderStatus expected, String code, String message) {
        if (status != expected) {
            throw new BusinessRuleException(code, message);
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public String getNumber() {
        return number;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getCurrency() {
        return currency;
    }

    public String getNotes() {
        return notes;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getTaxTotal() {
        return taxTotal;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    public Instant getFulfilledAt() {
        return fulfilledAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public String getCancelReason() {
        return cancelReason;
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

    public List<OrderLine> getLines() {
        return Collections.unmodifiableList(lines);
    }
}
