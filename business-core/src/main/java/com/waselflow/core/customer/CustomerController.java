package com.waselflow.core.customer;

import com.waselflow.common.security.Roles;
import com.waselflow.common.tenant.Actor;
import com.waselflow.common.tenant.TenantContext;
import com.waselflow.common.web.PageResponse;
import com.waselflow.core.customer.CustomerDtos.CreateCustomerRequest;
import com.waselflow.core.customer.CustomerDtos.CustomerResponse;
import com.waselflow.core.customer.CustomerDtos.UpdateCustomerRequest;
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
@RequestMapping("/api/customers")
@Tag(name = "Customers")
@Validated
public class CustomerController {

    private final CustomerService service;

    public CustomerController(CustomerService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(Roles.ANY_MEMBER)
    @Operation(summary = "Search customers (name, email, ICE, phone)")
    public PageResponse<CustomerResponse> search(
            @RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(required = false) Boolean active,
            @ParameterObject @PageableDefault(size = 20, sort = "name", direction = Sort.Direction.ASC)
            Pageable pageable) {
        return PageResponse.of(service.search(TenantContext.requireTenantId(), q, active, pageable),
                CustomerResponse::from);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Roles.ANY_MEMBER)
    @Operation(summary = "Get a customer")
    public CustomerResponse get(@PathVariable UUID id) {
        return CustomerResponse.from(service.get(TenantContext.requireTenantId(), id));
    }

    @PostMapping
    @PreAuthorize(Roles.ANY_MEMBER)
    @Operation(summary = "Create a customer")
    public ResponseEntity<CustomerResponse> create(@Valid @RequestBody CreateCustomerRequest request) {
        Customer customer = service.create(Actor.current(), request.toDetails());
        return ResponseEntity.created(URI.create("/api/customers/" + customer.getId()))
                .body(CustomerResponse.from(customer));
    }

    @PutMapping("/{id}")
    @PreAuthorize(Roles.MANAGEMENT)
    @Operation(summary = "Update or (de)activate a customer")
    public CustomerResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateCustomerRequest request) {
        return CustomerResponse.from(service.update(Actor.current(), id, request.toDetails(), request.active(),
                request.version()));
    }
}
