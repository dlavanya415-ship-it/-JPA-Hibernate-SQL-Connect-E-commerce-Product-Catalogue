package com.catalogue.repository;

import com.catalogue.domain.Category;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    Optional<Category> findBySlugIgnoreCase(String slug);

    boolean existsBySlugIgnoreCase(String slug);

    boolean existsByNameIgnoreCase(String name);

    @Query("""
        SELECT new com.catalogue.repository.CategoryPriceStatsDto(
            c.slug,
            c.name,
            COUNT(p.id),
            SUM(CASE WHEN p.active = true THEN 1L ELSE 0L END),
            MIN(p.price),
            MAX(p.price),
            AVG(p.price)
        )
        FROM Category c
        LEFT JOIN c.products p
        GROUP BY c.id, c.slug, c.name
        ORDER BY c.name ASC
        """)
    List<CategoryPriceStatsDto> findCategoryPriceStatistics();
}
