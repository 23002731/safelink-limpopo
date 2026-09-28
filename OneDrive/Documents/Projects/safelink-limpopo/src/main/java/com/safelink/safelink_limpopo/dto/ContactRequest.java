package com.safelink.safelink_limpopo.dto;

import com.safelink.safelink_limpopo.entity.ContactRelationship;
import com.safelink.safelink_limpopo.validation.SouthAfricanCell;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body for adding or changing a trusted contact.
 * (A "record" is a short way to write a class that only holds values.)
 */
public record ContactRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must be 100 characters or fewer")
        String name,

        @NotNull(message = "Choose how this person is related to you")
        ContactRelationship relationship,

        @NotBlank(message = "Cell number is required")
        @SouthAfricanCell
        String phone,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        @Size(max = 254, message = "Email is too long")
        String email
) { }
