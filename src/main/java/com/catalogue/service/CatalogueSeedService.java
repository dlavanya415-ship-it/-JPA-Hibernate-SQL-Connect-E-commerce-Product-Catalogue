package com.catalogue.service;

import com.catalogue.config.CatalogueProperties;
import com.catalogue.domain.Category;
import com.catalogue.domain.Product;
import com.catalogue.exception.InvalidCatalogueInputException;
import com.catalogue.repository.CategoryPriceStatsDto;
import com.catalogue.repository.CategoryRepository;
import com.catalogue.repository.ProductRepository;
import com.catalogue.repository.ProductSummaryDto;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class CatalogueSeedService {

    private static final Logger log = LoggerFactory.getLogger(CatalogueSeedService.class);

    private static final List<String[]> DEFAULT_CATEGORIES = List.of(
        new String[]{"electronics", "Electronics", "Consumer electronics, audio, and computing hardware"},
        new String[]{"home-kitchen", "Home & Kitchen", "Appliances, cookware, and living space essentials"},
        new String[]{"books-media", "Books & Media", "Technical manuals, fiction, and digital media"},
        new String[]{"apparel", "Apparel", "Everyday clothing, outerwear, and footwear"},
        new String[]{"sports-outdoors", "Sports & Outdoors", "Fitness gear, cycling, and trail equipment"},
        new String[]{"office-supplies", "Office Supplies", "Desks, ergonomic chairs, and stationery"},
        new String[]{"beauty-personal-care", "Beauty & Personal Care", "Skincare, grooming, and wellness essentials"},
        new String[]{"toys-games", "Toys & Games", "Board games, puzzles, and educational kits"},
        new String[]{"automotive", "Automotive", "Vehicle maintenance, tools, and interior accessories"},
        new String[]{"garden-patio", "Garden & Patio", "Outdoor furniture, planters, and irrigation gear"}
    );

    private static final String[] ADJECTIVES = {
        "Pro", "Ultra", "Essential", "Compact", "Studio", "Apex", "Prime", "Classic", "Aero", "Vanguard"
    };

    private static final String[] NOUNS = {
        "Hub", "Monitor", "Kettle", "Backpack", "Lamp", "Keyboard", "Thermos", "Sensor", "Router", "Stand"
    };

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final EntityManager entityManager;
    private final TransactionTemplate transactionTemplate;
    private final CatalogueProperties properties;
    private final AtomicReference<BenchmarkResult> latestBenchmark = new AtomicReference<>();

    public CatalogueSeedService(
        CategoryRepository categoryRepository,
        ProductRepository productRepository,
        EntityManager entityManager,
        TransactionTemplate transactionTemplate,
        CatalogueProperties properties
    ) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.entityManager = entityManager;
        this.transactionTemplate = transactionTemplate;
        this.properties = properties;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (properties.getSeed().isEnabled() && properties.getSeed().isRunOnStartup()) {
            long existing = productRepository.count();
            if (existing == 0) {
                BenchmarkResult result = seedAndBenchmark(
                    properties.getSeed().getRecordCount(),
                    properties.getSeed().getBatchSize()
                );
                log.info(
                    "Catalogue startup seed complete: records={}, seedMs={}, page0Ms={}, deepPageMs={}, aggMs={}",
                    result.totalProductsInDatabase(),
                    result.seedDurationMs(),
                    result.filteredQueryPage0DurationMs(),
                    result.filteredQueryDeepPageDurationMs(),
                    result.aggregateQueryDurationMs()
                );
            }
        }
    }

    public Optional<BenchmarkResult> getLatestBenchmark() {
        return Optional.ofNullable(latestBenchmark.get());
    }

    public BenchmarkResult seedAndBenchmark(int recordCount, int batchSize) {
        if (recordCount < 0 || recordCount > 100_000) {
            throw new InvalidCatalogueInputException("recordCount must be between 0 and 100000");
        }
        if (batchSize < 10 || batchSize > 1_000) {
            throw new InvalidCatalogueInputException("batchSize must be between 10 and 1000");
        }

        long seedStartNs = System.nanoTime();
        List<Category> categories = transactionTemplate.execute(status -> {
            List<Category> resolved = ensureCategories();
            insertProductsInBatches(resolved, recordCount, batchSize);
            return resolved;
        });
        long seedElapsedNs = System.nanoTime() - seedStartNs;

        int categoryCount = categories == null ? 0 : categories.size();
        double seedDurationMs = roundMs(seedElapsedNs);
        double seedRecordsPerSec = seedElapsedNs > 0
            ? round2((recordCount * 1_000_000_000.0) / seedElapsedNs)
            : 0.0;

        BenchmarkResult result = transactionTemplate.execute(status -> {
            long totalCount = productRepository.count();

            long q1Start = System.nanoTime();
            Page<ProductSummaryDto> page0 = productRepository.searchCatalogueSummaries(
                "electronics",
                BigDecimal.valueOf(25.00),
                BigDecimal.valueOf(450.00),
                true,
                "%pro%",
                PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "price"))
            );
            long q1Elapsed = System.nanoTime() - q1Start;

            int deepPageIndex = Math.max(0, Math.min(250, Math.max(0, (recordCount / 40) - 1)));
            long q2Start = System.nanoTime();
            productRepository.searchCatalogueSummaries(
                null,
                BigDecimal.valueOf(10.00),
                BigDecimal.valueOf(900.00),
                true,
                null,
                PageRequest.of(deepPageIndex, 20, Sort.by(Sort.Direction.ASC, "id"))
            );
            long q2Elapsed = System.nanoTime() - q2Start;

            long q3Start = System.nanoTime();
            List<CategoryPriceStatsDto> stats = categoryRepository.findCategoryPriceStatistics();
            long q3Elapsed = System.nanoTime() - q3Start;

            return new BenchmarkResult(
                categoryCount,
                recordCount,
                batchSize,
                totalCount,
                seedDurationMs,
                seedRecordsPerSec,
                roundMs(q1Elapsed),
                page0.getTotalElements(),
                roundMs(q2Elapsed),
                roundMs(q3Elapsed),
                stats.size(),
                Instant.now()
            );
        });

        latestBenchmark.set(result);
        return result;
    }

    private List<Category> ensureCategories() {
        List<Category> existing = categoryRepository.findAll();
        if (!existing.isEmpty()) {
            return existing;
        }
        List<Category> created = new ArrayList<>(DEFAULT_CATEGORIES.size());
        for (String[] def : DEFAULT_CATEGORIES) {
            Category category = new Category(def[0], def[1], def[2]);
            entityManager.persist(category);
            created.add(category);
        }
        entityManager.flush();
        return created;
    }

    private void insertProductsInBatches(List<Category> categories, int recordCount, int batchSize) {
        if (recordCount == 0 || categories.isEmpty()) {
            return;
        }

        List<Long> categoryIds = categories.stream().map(Category::getId).toList();
        for (int i = 1; i <= recordCount; i++) {
            Long catId = categoryIds.get((i - 1) % categoryIds.size());
            Category categoryRef = entityManager.getReference(Category.class, catId);

            String adj = ADJECTIVES[(i - 1) % ADJECTIVES.length];
            String noun = NOUNS[((i - 1) / ADJECTIVES.length) % NOUNS.length];
            String sku = String.format("CAT-%06d", i);
            String name = adj + " " + noun + " Series " + i;
            String description = "Precision engineered " + adj.toLowerCase() + " " + noun.toLowerCase()
                + " model #" + i + " designed for everyday reliability.";
            BigDecimal price = BigDecimal.valueOf(999L + ((i * 37L) % 49_000L), 2);
            int stock = (i * 13) % 250;
            BigDecimal rating = BigDecimal.valueOf(300L + ((i * 19L) % 201L), 2);
            boolean active = (i % 10) != 0;

            Product product = new Product(sku, name, description, price, stock, rating, active, categoryRef);
            entityManager.persist(product);

            if (i % batchSize == 0) {
                entityManager.flush();
                entityManager.clear();
            }
        }
        entityManager.flush();
        entityManager.clear();
    }

    private static double roundMs(long nanos) {
        return BigDecimal.valueOf(nanos / 1_000_000.0)
            .setScale(3, RoundingMode.HALF_UP)
            .doubleValue();
    }

    private static double round2(double value) {
        return BigDecimal.valueOf(value)
            .setScale(2, RoundingMode.HALF_UP)
            .doubleValue();
    }
}
