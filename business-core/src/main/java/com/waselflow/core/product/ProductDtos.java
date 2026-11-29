package com.waselflow.core.product;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class ProductDtos {

    private ProductDtos() {
    }

    public record CreateProductRequest(
            @NotBlank @Size(max = 64) @Pattern(regexp = "^[A-Za-z0-9._-]+$",
                    message = "may contain letters, digits, '.', '_' and '-' only") String sku,
            @NotBlank @Size(max = 200) String name,
            @Size(max = 2000) String description,
            @Size(max = 20) String unit,
            @NotNull @DecimalMin("0.00") @Digits(integer = 12, fraction = 2) BigDecimal unitPrice,
            @NotNull BigDecimal vatRate) {

        ProductDetails toDetails() {
            return new ProductDetails(sku, name, description, unit, unitPrice, vatRate);
        }
    }

    public record UpdateProductRequest(
            @NotBlank @Size(max = 64) @Pattern(regexp = "^[A-Za-z0-9._-]+$",
                    message = "may contain letters, digits, '.', '_' and '-' only") String sku,
            @NotBlank @Size(max = 200) String name,
            @Size(max = 2000) String description,
            @Size(max = 20) String unit,
            @NotNull @DecimalMin("0.00") @Digits(integer = 12, fraction = 2) BigDecimal unitPrice,
            @NotNull BigDecimal vatRate,
            @NotNull Boolean active,
            Long version) {

        ProductDetails toDetails() {
            return new ProductDetails(sku, name, description, unit, unitPrice, vatRate);
        }
    }

    public record ProductResponse(UUID id, String sku, String name, String description, String unit,
                                  BigDecimal unitPrice, BigDecimal vatRate, String currency, boolean active,
                                  Instant createdAt, Instant updatedAt, Long version) {

        static ProductResponse from(Product p) {
            return new ProductResponse(p.getId(), p.getSku(), p.getName(), p.getDescription(), p.getUnit(),
                    p.getUnitPrice(), p.getVatRate(), p.getCurrency(), p.isActive(), p.getCreatedAt(),
                    p.getUpdatedAt(), p.getVersion());
        }
    }
}
