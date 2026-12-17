package com.catalogue.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.catalogue.repository.ProductRepository;
import com.catalogue.repository.ProductSummaryDto;
import com.catalogue.web.PagedResponse;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CatalogueScaleAndTimingIntegrationTest {

    private static final Logger log = LoggerFactory.getLogger(CatalogueScaleAndTimingIntegrationTest.class);

    @Autowired
    private CatalogueSeedService seedService;

    @Autowired
    private CatalogueService catalogueService;

    @Autowired
    private ProductRepository productRepository;

    @Test
    void seedsFifteenThousandProductsAndMeasuresJpqlQueryTimings() {
        BenchmarkResult benchmark = seedService.seedAndBenchmark(15_000, 100);

        log.info(
            "BENCHMARK_15K => categories={}, products={}, batchSize={}, seedMs={}, seedRatePerSec={}, "
                + "filteredPage0Ms={}, filteredMatches={}, deepPageMs={}, aggStatsMs={}, categoryStatsCount={}",
            benchmark.categoriesSeeded(),
            benchmark.totalProductsInDatabase(),
            benchmark.batchSize(),
            benchmark.seedDurationMs(),
            benchmark.seedRecordsPerSecond(),
            benchmark.filteredQueryPage0DurationMs(),
            benchmark.filteredQueryTotalMatches(),
            benchmark.filteredQueryDeepPageDurationMs(),
            benchmark.aggregateQueryDurationMs(),
            benchmark.categoryStatsCount()
        );

        assertThat(productRepository.count()).isEqualTo(15_000L);
        assertThat(benchmark.categoriesSeeded()).isEqualTo(10);
        assertThat(benchmark.totalProductsInDatabase()).isEqualTo(15_000L);
        assertThat(benchmark.seedDurationMs()).isGreaterThan(0.0);
        assertThat(benchmark.filteredQueryPage0DurationMs()).isGreaterThan(0.0);
        assertThat(benchmark.filteredQueryDeepPageDurationMs()).isGreaterThan(0.0);
        assertThat(benchmark.aggregateQueryDurationMs()).isGreaterThan(0.0);
        assertThat(benchmark.categoryStatsCount()).isEqualTo(10);

        PagedResponse<ProductSummaryDto> paged = catalogueService.searchProducts(
            "electronics",
            new BigDecimal("25.00"),
            new BigDecimal("450.00"),
            true,
            "pro",
            0,
            25,
            "price",
            "asc"
        );
        assertThat(paged.items()).isNotEmpty();
        assertThat(paged.size()).isEqualTo(25);
        assertThat(paged.items()).allSatisfy(item -> {
            assertThat(item.categorySlug()).isEqualTo("electronics");
            assertThat(item.active()).isTrue();
            assertThat(item.price()).isBetween(new BigDecimal("25.00"), new BigDecimal("450.00"));
        });
    }
}
