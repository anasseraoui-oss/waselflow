package com.waselflow.core.order;

import com.waselflow.common.security.Roles;
import com.waselflow.common.tenant.Actor;
import com.waselflow.common.tenant.TenantContext;
import com.waselflow.common.web.PageResponse;
import com.waselflow.core.order.OrderDtos.CancelInput;
import com.waselflow.core.order.OrderDtos.OrderInput;
import com.waselflow.core.order.OrderDtos.OrderResponse;
import com.waselflow.core.order.OrderDtos.OrderSummary;
import com.waselflow.core.order.OrderDtos.TransitionInput;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@Tag(name = "Sales orders")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(Roles.ANY_MEMBER)
    @Operation(summary = "List orders, optionally filtered by status and customer")
    public PageResponse<OrderSummary> search(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) UUID customerId,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return PageResponse.of(service.search(TenantContext.requireTenantId(), status, customerId, pageable),
                OrderSummary::from);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Roles.ANY_MEMBER)
    @Operation(summary = "Get an order with its lines")
    public OrderResponse get(@PathVariable UUID id) {
        return OrderResponse.from(service.get(TenantContext.requireTenantId(), id));
    }

    @PostMapping
    @PreAuthorize(Roles.ANY_MEMBER)
    @Operation(summary = "Create a draft order")
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody OrderInput input) {
        SalesOrder order = service.create(Actor.current(), input.customerId(), input.notes(), input.lineRequests());
        return ResponseEntity.created(URI.create("/api/orders/" + order.getId())).body(OrderResponse.from(order));
    }

    @PutMapping("/{id}")
    @PreAuthorize(Roles.ANY_MEMBER)
    @Operation(summary = "Replace a draft order's customer, notes and lines")
    public OrderResponse update(@PathVariable UUID id, @Valid @RequestBody OrderInput input) {
        return OrderResponse.from(service.update(Actor.current(), id, input.customerId(), input.notes(),
                input.lineRequests(), input.version()));
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize(Roles.ANY_MEMBER)
    @Operation(summary = "Confirm a draft order (publishes OrderConfirmed)")
    public OrderResponse confirm(@PathVariable UUID id, @RequestBody(required = false) TransitionInput input) {
        return OrderResponse.from(service.confirm(Actor.current(), id, input == null ? null : input.version()));
    }

    @PostMapping("/{id}/fulfill")
    @PreAuthorize(Roles.ANY_MEMBER)
    @Operation(summary = "Mark a confirmed order fulfilled (publishes OrderFulfilled)")
    public OrderResponse fulfill(@PathVariable UUID id, @RequestBody(required = false) TransitionInput input) {
        return OrderResponse.from(service.fulfill(Actor.current(), id, input == null ? null : input.version()));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize(Roles.MANAGEMENT)
    @Operation(summary = "Cancel a draft or confirmed order (confirmed orders publish OrderCancelled)")
    public OrderResponse cancel(@PathVariable UUID id, @Valid @RequestBody(required = false) CancelInput input) {
        return OrderResponse.from(service.cancel(Actor.current(), id, input == null ? null : input.reason(),
                input == null ? null : input.version()));
    }
}
