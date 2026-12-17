package com.catalogue.web;

import com.catalogue.validation.SafeCatalogueText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCategoryRequest(
    @NotBlank(message = "slug is required")
    @Pattern(regexp = "^[a-z0-9-]{2,64}$", message = "slug must be 2-64 lowercase alphanumeric or hyphen characters")
    String slug,

    @NotBlank(message = "name is required")
    @Size(min = 2, max = 100, message = "name must be between 2 and 100 characters")
    @SafeCatalogueText
    String name,

    @Size(max = 500, message = "description must not exceed 500 characters")
    @SafeCatalogueText
    String description
) {
}
