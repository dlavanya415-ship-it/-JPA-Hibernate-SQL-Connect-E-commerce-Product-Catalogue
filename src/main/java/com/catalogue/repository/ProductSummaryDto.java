package com.catalogue.repository;

import java.math.BigDecimal;
import java.time.Instant;

public record ProductSummaryDto(
    Long id,
    String sku,
    String name,
    BigDecimal price,
    int stockQuantity,
    BigDecimal rating,
    boolean active,
    String categorySlug,
    String categoryName,
    Instant createdAt
) {
}
