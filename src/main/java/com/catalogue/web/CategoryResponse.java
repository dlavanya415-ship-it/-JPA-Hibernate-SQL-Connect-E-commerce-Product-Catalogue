package com.catalogue.web;

import java.time.Instant;

public record CategoryResponse(
    Long id,
    String slug,
    String name,
    String description,
    Instant createdAt,
    Instant updatedAt
) {
}
