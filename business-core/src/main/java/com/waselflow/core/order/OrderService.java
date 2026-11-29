package com.waselflow.core.order;

import static com.waselflow.common.tenant.TenantSpecifications.ofTenant;

import com.waselflow.common.error.BusinessRuleException;
import com.waselflow.common.error.NotFoundException;
import com.waselflow.common.event.core.CoreEvents;
import com.waselflow.common.outbox.OutboxService;
import com.waselflow.common.tenant.Actor;
import com.waselflow.core.config.CoreTopics;
import com.waselflow.core.customer.Customer;
import com.waselflow.core.customer.CustomerRepository;
import com.waselflow.core.product.Product;
import com.waselflow.core.product.ProductRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    /** A requested line: which product, how many, optional discount percent. */
    public record LineRequest(UUID productId, int quantity, BigDecimal discountPercent) {
    }

    private final SalesOrderRepository orders;
    private final CustomerRepository customers;
    private final ProductRepository products;
    private final OrderNumberGenerator numbers;
    private final OutboxService outbox;
    private final CoreTopics topics;
    private final Clock clock;

    public OrderService(SalesOrderRepository orders, CustomerRepository customers, ProductRepository products,
                        OrderNumberGenerator numbers, OutboxService outbox, CoreTopics topics, Clock clock) {
        this.orders = orders;
        this.customers = customers;
        this.products = products;
        this.numbers = numbers;
        this.outbox = outbox;
        this.topics = topics;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<SalesOrder> search(UUID tenantId, OrderStatus status, UUID customerId, Pageable pageable) {
        Specification<SalesOrder> spec = ofTenant(tenantId);
        if (status != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("status"), status));
        }
        if (customerId != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("customerId"), customerId));
        }
        return orders.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public SalesOrder get(UUID tenantId, UUID id) {
        return orders.findByIdAndTenantId(id, tenantId).orElseThrow(() -> new NotFoundException("Order", id));
    }

    @Transactional
    public SalesOrder create(Actor actor, UUID customerId, String notes, List<LineRequest> lines) {
        Customer customer = activeCustomer(actor.tenantId(), customerId);
        List<PricedLine> priced = price(actor.tenantId(), lines);
        Instant now = clock.instant();
        SalesOrder order = SalesOrder.draft(actor, numbers.next(actor.tenantId()), customer.getId(), notes, now);
        order.edit(customer.getId(), notes, priced, now);
        return orders.save(order);
    }

    @Transactional
    public SalesOrder update(Actor actor, UUID id, UUID customerId, String notes, List<LineRequest> lines,
                             Long expectedVersion) {
        SalesOrder order = load(actor, id, expectedVersion);
        Customer customer = activeCustomer(actor.tenantId(), customerId);
        order.edit(customer.getId(), notes, price(actor.tenantId(), lines), clock.instant());
        orders.flush();
        return order;
    }

    @Transactional
    public SalesOrder confirm(Actor actor, UUID id, Long expectedVersion) {
        SalesOrder order = load(actor, id, expectedVersion);
        Customer customer = activeCustomer(actor.tenantId(), order.getCustomerId());
        Set<UUID> productIds = order.getLines().stream().map(OrderLine::getProductId).collect(Collectors.toSet());
        for (Product product : products.findByTenantIdAndIdIn(actor.tenantId(), productIds)) {
            if (!product.isActive()) {
                throw new BusinessRuleException("product_inactive",
                        "Product " + product.getSku() + " is no longer active; update the order first");
            }
        }
        order.confirm(clock.instant());
        orders.flush();
        outbox.append(actor.tenantId(), topics.orders(), CoreEvents.AGGREGATE_ORDER, order.getId(),
                CoreEvents.ORDER_CONFIRMED, order.toConfirmedEvent(customer.toEvent()));
        return order;
    }

    @Transactional
    public SalesOrder cancel(Actor actor, UUID id, String reason, Long expectedVersion) {
        SalesOrder order = load(actor, id, expectedVersion);
        boolean wasConfirmed = order.cancel(reason, clock.instant());
        orders.flush();
        if (wasConfirmed) {
            outbox.append(actor.tenantId(), topics.orders(), CoreEvents.AGGREGATE_ORDER, order.getId(),
                    CoreEvents.ORDER_CANCELLED, new CoreEvents.OrderCancelled(order.getId(), order.getNumber(),
                            order.getCancelReason(), order.getCancelledAt()));
        }
        return order;
    }

    @Transactional
    public SalesOrder fulfill(Actor actor, UUID id, Long expectedVersion) {
        SalesOrder order = load(actor, id, expectedVersion);
        order.fulfill(clock.instant());
        orders.flush();
        outbox.append(actor.tenantId(), topics.orders(), CoreEvents.AGGREGATE_ORDER, order.getId(),
                CoreEvents.ORDER_FULFILLED,
                new CoreEvents.OrderFulfilled(order.getId(), order.getNumber(), order.getFulfilledAt()));
        return order;
    }

    private SalesOrder load(Actor actor, UUID id, Long expectedVersion) {
        SalesOrder order = get(actor.tenantId(), id);
        if (expectedVersion != null && !expectedVersion.equals(order.getVersion())) {
            throw new OptimisticLockingFailureException("Order version mismatch");
        }
        return order;
    }

    private Customer activeCustomer(UUID tenantId, UUID customerId) {
        Customer customer = customers.findByIdAndTenantId(customerId, tenantId)
                .orElseThrow(() -> new NotFoundException("Customer", customerId));
        if (!customer.isActive()) {
            throw new BusinessRuleException("customer_inactive", "The customer is inactive");
        }
        return customer;
    }

    /** Prices lines from current product data of the tenant; unknown or inactive products are rejected. */
    private List<PricedLine> price(UUID tenantId, List<LineRequest> lines) {
        if (lines.size() > OrderPricing.MAX_LINES) {
            throw new BusinessRuleException("too_many_lines",
                    "An order can have at most " + OrderPricing.MAX_LINES + " lines");
        }
        Set<UUID> ids = new HashSet<>();
        lines.forEach(line -> ids.add(line.productId()));
        Map<UUID, Product> byId = products.findByTenantIdAndIdIn(tenantId, ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        return lines.stream().map(line -> {
            Product product = byId.get(line.productId());
            if (product == null) {
                throw new NotFoundException("Product", line.productId());
            }
            if (!product.isActive()) {
                throw new BusinessRuleException("product_inactive", "Product " + product.getSku() + " is inactive");
            }
            return PricedLine.of(product.getId(), product.getSku(), product.getName(), line.quantity(),
                    product.getUnitPrice(), line.discountPercent(), product.getVatRate());
        }).toList();
    }
}
