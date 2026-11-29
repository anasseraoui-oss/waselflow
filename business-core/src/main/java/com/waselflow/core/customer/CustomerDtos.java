package com.waselflow.core.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class CustomerDtos {

    private CustomerDtos() {
    }

    public record CreateCustomerRequest(
            @NotNull CustomerType type,
            @NotBlank @Size(max = 200) String name,
            @Pattern(regexp = "^\\d{15}$", message = "must be 15 digits") String ice,
            @Email @Size(max = 254) String email,
            @Pattern(regexp = "^\\+?[0-9 ().-]{6,30}$", message = "is not a valid phone number") String phone,
            @Size(max = 100) String city,
            @Size(max = 500) String address) {

        CustomerDetails toDetails() {
            return new CustomerDetails(type, name, ice, email, phone, city, address);
        }
    }

    /** Full replacement; {@code version} enables optimistic concurrency when provided. */
    public record UpdateCustomerRequest(
            @NotNull CustomerType type,
            @NotBlank @Size(max = 200) String name,
            @Pattern(regexp = "^\\d{15}$", message = "must be 15 digits") String ice,
            @Email @Size(max = 254) String email,
            @Pattern(regexp = "^\\+?[0-9 ().-]{6,30}$", message = "is not a valid phone number") String phone,
            @Size(max = 100) String city,
            @Size(max = 500) String address,
            @NotNull Boolean active,
            Long version) {

        CustomerDetails toDetails() {
            return new CustomerDetails(type, name, ice, email, phone, city, address);
        }
    }

    public record CustomerResponse(UUID id, CustomerType type, String name, String ice, String email, String phone,
                                   String city, String address, boolean active, Instant createdAt,
                                   Instant updatedAt, Long version) {

        static CustomerResponse from(Customer c) {
            return new CustomerResponse(c.getId(), c.getType(), c.getName(), c.getIce(), c.getEmail(), c.getPhone(),
                    c.getCity(), c.getAddress(), c.isActive(), c.getCreatedAt(), c.getUpdatedAt(), c.getVersion());
        }
    }
}
