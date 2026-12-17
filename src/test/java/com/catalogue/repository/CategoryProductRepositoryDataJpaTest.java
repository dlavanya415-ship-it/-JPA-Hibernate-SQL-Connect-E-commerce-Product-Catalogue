package com.catalogue.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.catalogue.domain.Category;
import com.catalogue.domain.Product;
import com.catalogue.validation.InputSecurityValidator;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
class CategoryProductRepositoryDataJpaTest {

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void persistsNormalizedRelationshipAndEnforcesUniqueSkuConstraint() {
        Category electronics = categoryRepository.saveAndFlush(
            new Category("electronics", "Electronics", "Devices and accessories")
        );

        Product p1 = new Product(
            "SKU-1001",
            "Studio Monitor 27",
            "4K IPS display",
            new BigDecimal("349.99"),
            25,
            new BigDecimal("4.80"),
            true,
            electronics
        );
        productRepository.saveAndFlush(p1);

        Product duplicateSku = new Product(
            "SKU-1001",
            "Duplicate SKU Item",
            "Should violate unique SKU constraint",
            new BigDecimal("199.99"),
            10,
            new BigDecimal("4.00"),
            true,
            electronics
        );

        assertThatThrownBy(() -> productRepository.saveAndFlush(duplicateSku))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void executesCustomJpqlSearchProjectionsAndLikeWildcardEscaping() {
        Category home = categoryRepository.saveAndFlush(
            new Category("home-kitchen", "Home & Kitchen", "Cookware and appliances")
        );
        Category audio = categoryRepository.saveAndFlush(
            new Category("audio", "Audio Gear", "Headphones and speakers")
        );

        productRepository.save(new Product(
            "HK-001", "100% Cotton Apron", "Heavy apron",
            new BigDecimal("24.50"), 40, new BigDecimal("4.50"), true, home
        ));
        productRepository.save(new Product(
            "HK-002", "Stainless Kettle", "Fast boil kettle",
            new BigDecimal("79.00"), 15, new BigDecimal("4.75"), true, home
        ));
        productRepository.save(new Product(
            "AUD-001", "Studio Headphones", "Closed back",
            new BigDecimal("149.00"), 0, new BigDecimal("4.90"), true, audio
        ));
        productRepository.save(new Product(
            "AUD-002", "Archived DAC", "Legacy model",
            new BigDecimal("89.00"), 5, new BigDecimal("4.10"), false, audio
        ));
        entityManager.flush();
        entityManager.clear();

        String escapedLiteralPercent = InputSecurityValidator.toEscapedLikePattern("100%");
        Page<ProductSummaryDto> percentMatch = productRepository.searchCatalogueSummaries(
            "home-kitchen",
            new BigDecimal("10.00"),
            new BigDecimal("100.00"),
            true,
            escapedLiteralPercent,
            PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "price"))
        );

        assertThat(percentMatch.getTotalElements()).isEqualTo(1);
        assertThat(percentMatch.getContent().get(0).sku()).isEqualTo("HK-001");

        List<CategoryPriceStatsDto> stats = categoryRepository.findCategoryPriceStatistics();
        assertThat(stats).hasSize(2);
        CategoryPriceStatsDto audioStats = stats.stream()
            .filter(s -> "audio".equals(s.categorySlug()))
            .findFirst()
            .orElseThrow();
        assertThat(audioStats.productCount()).isEqualTo(2);
        assertThat(audioStats.activeProductCount()).isEqualTo(1);
        assertThat(audioStats.minPrice()).isEqualByComparingTo("89.00");
        assertThat(audioStats.maxPrice()).isEqualByComparingTo("149.00");

        List<ProductSummaryDto> topHome = productRepository.findTopRatedInStockByCategory(
            "home-kitchen", PageRequest.of(0, 5)
        );
        assertThat(topHome).hasSize(2);
        assertThat(topHome.get(0).sku()).isEqualTo("HK-002");
    }
}
