package com.waselflow.core.order;

import com.waselflow.common.event.core.CoreEvents;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

/** A priced line; product SKU, name, price and VAT are snapshots taken when the line was set. */
@Entity
@Table(name = "sales_order_line")
public class OrderLine {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, updatable = false)
    private SalesOrder order;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(nullable = false)
    private int position;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(nullable = false, length = 64)
    private String sku;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "discount_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal discountPercent;

    @Column(name = "vat_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal vatRate;

    @Column(name = "net_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal netAmount;

    @Column(name = "tax_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal taxAmount;

    @Column(name = "total_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount;

    protected OrderLine() {
    }

    OrderLine(SalesOrder order, int position, PricedLine priced) {
        this.id = UUID.randomUUID();
        this.order = order;
        this.tenantId = order.getTenantId();
        this.position = position;
        this.productId = priced.productId();
        this.sku = priced.sku();
        this.name = priced.name();
        this.quantity = priced.quantity();
        this.unitPrice = priced.unitPrice();
        this.discountPercent = priced.discountPercent();
        this.vatRate = priced.vatRate();
        this.netAmount = priced.amounts().net();
        this.taxAmount = priced.amounts().tax();
        this.totalAmount = priced.amounts().total();
    }

    OrderPricing.LineAmounts amounts() {
        return new OrderPricing.LineAmounts(netAmount, taxAmount, totalAmount);
    }

    CoreEvents.OrderLine toEvent() {
        return new CoreEvents.OrderLine(productId, sku, name, quantity, unitPrice, discountPercent, vatRate,
                netAmount, taxAmount, totalAmount);
    }

    public UUID getId() {
        return id;
    }

    public int getPosition() {
        return position;
    }

    public UUID getProductId() {
        return productId;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getDiscountPercent() {
        return discountPercent;
    }

    public BigDecimal getVatRate() {
        return vatRate;
    }

    public BigDecimal getNetAmount() {
        return netAmount;
    }

    public BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }
}
