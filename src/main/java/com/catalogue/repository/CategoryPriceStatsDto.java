package com.catalogue.repository;

import java.math.BigDecimal;

public record CategoryPriceStatsDto(
    String categorySlug,
    String categoryName,
    long productCount,
    long activeProductCount,
    BigDecimal minPrice,
    BigDecimal maxPrice,
    Double averagePrice
) {
}
