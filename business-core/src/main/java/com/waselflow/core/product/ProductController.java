package com.waselflow.core.product;

import com.waselflow.common.security.Roles;
import com.waselflow.common.tenant.Actor;
import com.waselflow.common.tenant.TenantContext;
import com.waselflow.common.web.PageResponse;
import com.waselflow.core.product.ProductDtos.CreateProductRequest;
import com.waselflow.core.product.ProductDtos.ProductResponse;
import com.waselflow.core.product.ProductDtos.UpdateProductRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
@Tag(name = "Products")
@Validated
public class ProductController {

    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(Roles.ANY_MEMBER)
    @Operation(summary = "Search the catalog (name, SKU)")
    public PageResponse<ProductResponse> search(
            @RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(required = false) Boolean active,
            @ParameterObject @PageableDefault(size = 20, sort = "name", direction = Sort.Direction.ASC)
            Pageable pageable) {
        return PageResponse.of(service.search(TenantContext.requireTenantId(), q, active, pageable),
                ProductResponse::from);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Roles.ANY_MEMBER)
    @Operation(summary = "Get a product")
    public ProductResponse get(@PathVariable UUID id) {
        return ProductResponse.from(service.get(TenantContext.requireTenantId(), id));
    }

    @PostMapping
    @PreAuthorize(Roles.MANAGEMENT)
    @Operation(summary = "Create a product")
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
        Product product = service.create(Actor.current(), request.toDetails());
        return ResponseEntity.created(URI.create("/api/products/" + product.getId()))
                .body(ProductResponse.from(product));
    }

    @PutMapping("/{id}")
    @PreAuthorize(Roles.MANAGEMENT)
    @Operation(summary = "Update or (de)activate a product")
    public ProductResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateProductRequest request) {
        return ProductResponse.from(service.update(Actor.current(), id, request.toDetails(), request.active(),
                request.version()));
    }
}
