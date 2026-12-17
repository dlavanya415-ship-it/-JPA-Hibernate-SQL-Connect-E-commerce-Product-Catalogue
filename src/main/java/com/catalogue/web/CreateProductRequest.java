package com.catalogue.web;

import com.catalogue.validation.SafeCatalogueText;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CreateProductRequest(
    @NotBlank(message = "sku is required")
    @Pattern(regexp = "^[A-Z0-9-]{3,32}$", message = "sku must be 3-32 uppercase alphanumeric or hyphen characters")
    String sku,

    @NotBlank(message = "name is required")
    @Size(min = 2, max = 120, message = "name must be between 2 and 120 characters")
    @SafeCatalogueText
    String name,

    @Size(max = 1000, message = "description must not exceed 1000 characters")
    @SafeCatalogueText
    String description,

    @NotNull(message = "price is required")
    @DecimalMin(value = "0.01", message = "price must be at least 0.01")
    @DecimalMax(value = "999999.99", message = "price must not exceed 999999.99")
    @Digits(integer = 6, fraction = 2, message = "price must have at most 6 integer digits and 2 decimals")
    BigDecimal price,

    @Min(value = 0, message = "stockQuantity must be >= 0")
    @Max(value = 1_000_000, message = "stockQuantity must not exceed 1000000")
    int stockQuantity,

    @NotNull(message = "rating is required")
    @DecimalMin(value = "0.00", message = "rating must be >= 0.00")
    @DecimalMax(value = "5.00", message = "rating must be <= 5.00")
    @Digits(integer = 1, fraction = 2, message = "rating must have at most 1 integer digit and 2 decimals")
    BigDecimal rating,

    boolean active,

    @NotBlank(message = "categorySlug is required")
    @Pattern(regexp = "^[a-z0-9-]{2,64}$", message = "categorySlug must be 2-64 lowercase alphanumeric or hyphen characters")
    String categorySlug
) {
}
