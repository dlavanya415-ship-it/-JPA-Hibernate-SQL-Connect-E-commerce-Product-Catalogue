package com.catalogue.repository;

import com.catalogue.domain.Product;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findBySkuIgnoreCase(String sku);

    boolean existsBySkuIgnoreCase(String sku);

    @Query("""
        SELECT p
        FROM Product p
        JOIN FETCH p.category c
        WHERE UPPER(p.sku) = UPPER(:sku)
        """)
    Optional<Product> findBySkuWithCategory(@Param("sku") String sku);

    @Query("""
        SELECT p
        FROM Product p
        JOIN FETCH p.category c
        WHERE p.id = :id
        """)
    Optional<Product> findByIdWithCategory(@Param("id") Long id);

    @Query(
        value = """
            SELECT p
            FROM Product p
            JOIN FETCH p.category c
            WHERE (:categorySlug IS NULL OR LOWER(c.slug) = LOWER(:categorySlug))
              AND (:minPrice IS NULL OR p.price >= :minPrice)
              AND (:maxPrice IS NULL OR p.price <= :maxPrice)
              AND (:activeOnly = false OR p.active = true)
              AND (
                  :keywordPattern IS NULL
                  OR LOWER(p.name) LIKE :keywordPattern ESCAPE '\\'
                  OR LOWER(p.sku) LIKE :keywordPattern ESCAPE '\\'
              )
            """,
        countQuery = """
            SELECT COUNT(p.id)
            FROM Product p
            JOIN p.category c
            WHERE (:categorySlug IS NULL OR LOWER(c.slug) = LOWER(:categorySlug))
              AND (:minPrice IS NULL OR p.price >= :minPrice)
              AND (:maxPrice IS NULL OR p.price <= :maxPrice)
              AND (:activeOnly = false OR p.active = true)
              AND (
                  :keywordPattern IS NULL
                  OR LOWER(p.name) LIKE :keywordPattern ESCAPE '\\'
                  OR LOWER(p.sku) LIKE :keywordPattern ESCAPE '\\'
              )
            """
    )
    Page<Product> searchCatalogue(
        @Param("categorySlug") String categorySlug,
        @Param("minPrice") BigDecimal minPrice,
        @Param("maxPrice") BigDecimal maxPrice,
        @Param("activeOnly") boolean activeOnly,
        @Param("keywordPattern") String keywordPattern,
        Pageable pageable
    );

    @Query(
        value = """
            SELECT new com.catalogue.repository.ProductSummaryDto(
                p.id,
                p.sku,
                p.name,
                p.price,
                p.stockQuantity,
                p.rating,
                p.active,
                c.slug,
                c.name,
                p.createdAt
            )
            FROM Product p
            JOIN p.category c
            WHERE (:categorySlug IS NULL OR LOWER(c.slug) = LOWER(:categorySlug))
              AND (:minPrice IS NULL OR p.price >= :minPrice)
              AND (:maxPrice IS NULL OR p.price <= :maxPrice)
              AND (:activeOnly = false OR p.active = true)
              AND (
                  :keywordPattern IS NULL
                  OR LOWER(p.name) LIKE :keywordPattern ESCAPE '\\'
                  OR LOWER(p.sku) LIKE :keywordPattern ESCAPE '\\'
              )
            """,
        countQuery = """
            SELECT COUNT(p.id)
            FROM Product p
            JOIN p.category c
            WHERE (:categorySlug IS NULL OR LOWER(c.slug) = LOWER(:categorySlug))
              AND (:minPrice IS NULL OR p.price >= :minPrice)
              AND (:maxPrice IS NULL OR p.price <= :maxPrice)
              AND (:activeOnly = false OR p.active = true)
              AND (
                  :keywordPattern IS NULL
                  OR LOWER(p.name) LIKE :keywordPattern ESCAPE '\\'
                  OR LOWER(p.sku) LIKE :keywordPattern ESCAPE '\\'
              )
            """
    )
    Page<ProductSummaryDto> searchCatalogueSummaries(
        @Param("categorySlug") String categorySlug,
        @Param("minPrice") BigDecimal minPrice,
        @Param("maxPrice") BigDecimal maxPrice,
        @Param("activeOnly") boolean activeOnly,
        @Param("keywordPattern") String keywordPattern,
        Pageable pageable
    );

    @Query("""
        SELECT new com.catalogue.repository.ProductSummaryDto(
            p.id,
            p.sku,
            p.name,
            p.price,
            p.stockQuantity,
            p.rating,
            p.active,
            c.slug,
            c.name,
            p.createdAt
        )
        FROM Product p
        JOIN p.category c
        WHERE LOWER(c.slug) = LOWER(:categorySlug)
          AND p.active = true
          AND p.stockQuantity > 0
        ORDER BY p.rating DESC, p.price ASC
        """)
    List<ProductSummaryDto> findTopRatedInStockByCategory(
        @Param("categorySlug") String categorySlug,
        Pageable pageable
    );
}
