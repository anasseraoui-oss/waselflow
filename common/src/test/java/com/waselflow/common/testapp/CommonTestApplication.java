package com.waselflow.common.testapp;

import com.waselflow.common.error.BusinessRuleException;
import com.waselflow.common.error.NotFoundException;
import com.waselflow.common.security.Roles;
import com.waselflow.common.tenant.TenantContext;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Minimal application used only by common's own integration tests. */
@SpringBootApplication
public class CommonTestApplication {

    @RestController
    static class ProbeController {

        record Body(@NotBlank String name) {
        }

        @GetMapping("/probe/tenant")
        @PreAuthorize(Roles.ANY_MEMBER)
        Map<String, Object> tenant() {
            return Map.of("tenantId", TenantContext.requireTenantId());
        }

        @GetMapping("/probe/admin")
        @PreAuthorize(Roles.ADMIN_ONLY)
        Map<String, Object> admin() {
            return Map.of("ok", true);
        }

        @GetMapping("/probe/missing/{id}")
        @PreAuthorize(Roles.ANY_MEMBER)
        Object missing(@PathVariable UUID id) {
            throw new NotFoundException("Thing", id);
        }

        @GetMapping("/probe/rule")
        @PreAuthorize(Roles.ANY_MEMBER)
        Object rule() {
            throw new BusinessRuleException("thing_not_allowed", "Not allowed");
        }

        @PostMapping("/probe/validate")
        @PreAuthorize(Roles.ANY_MEMBER)
        Object validate(@Valid @RequestBody Body body) {
            return body;
        }
    }
}
