package com.waselflow.common.testapp;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.waselflow.common.test.TestJwts;
import com.waselflow.common.test.TestcontainersConfiguration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CommonWebIT {

    @Autowired
    MockMvc mvc;

    @Test
    void unauthenticatedRequestGets401Problem() throws Exception {
        mvc.perform(get("/probe/tenant"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("unauthorized"));
    }

    @Test
    void tenantComesFromJwtClaim() throws Exception {
        UUID tenant = UUID.randomUUID();
        mvc.perform(get("/probe/tenant").with(TestJwts.user(tenant, "STAFF")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tenantId").value(tenant.toString()));
    }

    @Test
    void tokenWithoutTenantIsForbidden() throws Exception {
        mvc.perform(get("/probe/tenant").with(TestJwts.withoutTenant("STAFF")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("forbidden"));
    }

    @Test
    void missingRoleIsForbiddenProblem() throws Exception {
        mvc.perform(get("/probe/admin").with(TestJwts.user(UUID.randomUUID(), "STAFF")))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("forbidden"));
        mvc.perform(get("/probe/admin").with(TestJwts.user(UUID.randomUUID(), "admin")))
                .andExpect(status().isOk());
    }

    @Test
    void notFoundAndBusinessRuleProblems() throws Exception {
        mvc.perform(get("/probe/missing/" + UUID.randomUUID()).with(TestJwts.user(UUID.randomUUID(), "STAFF")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("not_found"))
                .andExpect(jsonPath("$.type").value("urn:problem:waselflow:not_found"));
        mvc.perform(get("/probe/rule").with(TestJwts.user(UUID.randomUUID(), "STAFF")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("thing_not_allowed"));
    }

    @Test
    void validationProblemListsFieldErrors() throws Exception {
        mvc.perform(post("/probe/validate").with(TestJwts.user(UUID.randomUUID(), "STAFF"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation_failed"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("name"));
        mvc.perform(post("/probe/validate").with(TestJwts.user(UUID.randomUUID(), "STAFF"))
                        .contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("bad_request"));
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
