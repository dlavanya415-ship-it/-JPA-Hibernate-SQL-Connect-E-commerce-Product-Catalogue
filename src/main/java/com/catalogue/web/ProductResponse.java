package com.catalogue.web;

import java.math.BigDecimal;
import java.time.Instant;

public record ProductResponse(
    Long id,
    String sku,
    String name,
    String description,
    BigDecimal price,
    int stockQuantity,
    BigDecimal rating,
    boolean active,
    String categorySlug,
    String categoryName,
    Instant createdAt,
    Instant updatedAt
) {
}
