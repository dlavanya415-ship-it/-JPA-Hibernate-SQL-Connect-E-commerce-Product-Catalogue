package com.catalogue.service;

import java.time.Instant;

public record BenchmarkResult(
    int categoriesSeeded,
    int targetProductCount,
    int batchSize,
    long totalProductsInDatabase,
    double seedDurationMs,
    double seedRecordsPerSecond,
    double filteredQueryPage0DurationMs,
    long filteredQueryTotalMatches,
    double filteredQueryDeepPageDurationMs,
    double aggregateQueryDurationMs,
    int categoryStatsCount,
    Instant measuredAt
) {
}
