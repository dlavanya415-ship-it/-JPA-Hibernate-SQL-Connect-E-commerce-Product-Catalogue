package com.catalogue.web;

import com.catalogue.repository.CategoryPriceStatsDto;
import com.catalogue.repository.ProductSummaryDto;
import com.catalogue.service.BenchmarkResult;
import com.catalogue.service.CatalogueSeedService;
import com.catalogue.service.CatalogueService;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class CatalogueController {

    private final CatalogueService catalogueService;
    private final CatalogueSeedService seedService;

    public CatalogueController(CatalogueService catalogueService, CatalogueSeedService seedService) {
        this.catalogueService = catalogueService;
        this.seedService = seedService;
    }

    @PostMapping("/categories")
    public ResponseEntity<CategoryResponse> createCategory(@Valid @RequestBody CreateCategoryRequest request) {
        CategoryResponse created = catalogueService.createCategory(request);
        return ResponseEntity.created(URI.create("/api/v1/categories/" + created.slug())).body(created);
    }

    @GetMapping("/categories")
    public List<CategoryResponse> listCategories() {
        return catalogueService.listCategories();
    }

    @GetMapping("/categories/statistics")
    public List<CategoryPriceStatsDto> getCategoryStatistics() {
        return catalogueService.getCategoryStatistics();
    }

    @GetMapping("/categories/{slug}/top-rated")
    public List<ProductSummaryDto> getTopRatedInStock(
        @PathVariable("slug") String slug,
        @RequestParam(name = "limit", defaultValue = "10") int limit
    ) {
        return catalogueService.getTopRatedInStockByCategory(slug, limit);
    }

    @PostMapping("/products")
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody CreateProductRequest request) {
        ProductResponse created = catalogueService.createProduct(request);
        return ResponseEntity.created(URI.create("/api/v1/products/" + created.id())).body(created);
    }

    @GetMapping("/products/{id}")
    public ProductResponse getProductById(@PathVariable("id") Long id) {
        return catalogueService.getProductById(id);
    }

    @GetMapping("/products/sku/{sku}")
    public ProductResponse getProductBySku(@PathVariable("sku") String sku) {
        return catalogueService.getProductBySku(sku);
    }

    @PutMapping("/products/{id}")
    public ProductResponse updateProduct(
        @PathVariable("id") Long id,
        @Valid @RequestBody UpdateProductRequest request
    ) {
        return catalogueService.updateProduct(id, request);
    }

    @DeleteMapping("/products/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable("id") Long id) {
        catalogueService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/products")
    public PagedResponse<ProductSummaryDto> searchProducts(
        @RequestParam(name = "category", required = false) String categorySlug,
        @RequestParam(name = "minPrice", required = false) BigDecimal minPrice,
        @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
        @RequestParam(name = "activeOnly", defaultValue = "true") boolean activeOnly,
        @RequestParam(name = "keyword", required = false) String keyword,
        @RequestParam(name = "page", defaultValue = "0") int page,
        @RequestParam(name = "size", required = false) Integer size,
        @RequestParam(name = "sortBy", defaultValue = "id") String sortBy,
        @RequestParam(name = "sortDir", defaultValue = "asc") String sortDir
    ) {
        return catalogueService.searchProducts(
            categorySlug,
            minPrice,
            maxPrice,
            activeOnly,
            keyword,
            page,
            size,
            sortBy,
            sortDir
        );
    }

    @GetMapping("/catalogue/benchmarks")
    public ResponseEntity<BenchmarkResult> getLatestBenchmark() {
        return seedService.getLatestBenchmark()
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
