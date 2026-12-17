package com.catalogue.service;

import com.catalogue.config.CatalogueProperties;
import com.catalogue.domain.Category;
import com.catalogue.domain.Product;
import com.catalogue.exception.DuplicateResourceException;
import com.catalogue.exception.InvalidCatalogueInputException;
import com.catalogue.exception.ResourceNotFoundException;
import com.catalogue.repository.CategoryPriceStatsDto;
import com.catalogue.repository.CategoryRepository;
import com.catalogue.repository.ProductRepository;
import com.catalogue.repository.ProductSummaryDto;
import com.catalogue.validation.InputSecurityValidator;
import com.catalogue.web.CategoryResponse;
import com.catalogue.web.CreateCategoryRequest;
import com.catalogue.web.CreateProductRequest;
import com.catalogue.web.PagedResponse;
import com.catalogue.web.ProductResponse;
import com.catalogue.web.UpdateProductRequest;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogueService {

    private static final BigDecimal MAX_CATALOGUE_PRICE = new BigDecimal("999999.99");

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CatalogueProperties properties;

    public CatalogueService(
        CategoryRepository categoryRepository,
        ProductRepository productRepository,
        CatalogueProperties properties
    ) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.properties = properties;
    }

    @Transactional
    public CategoryResponse createCategory(CreateCategoryRequest request) {
        String normalizedSlug = request.slug().trim().toLowerCase();
        String normalizedName = InputSecurityValidator.validateRequiredSafeText(request.name(), "name", 2, 100);
        String normalizedDesc = InputSecurityValidator.validateOptionalQueryText(request.description(), "description", 500);

        if (categoryRepository.existsBySlugIgnoreCase(normalizedSlug)) {
            throw new DuplicateResourceException("Category slug is already registered");
        }
        if (categoryRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new DuplicateResourceException("Category name is already registered");
        }

        Category created = categoryRepository.save(new Category(normalizedSlug, normalizedName, normalizedDesc));
        return mapCategory(created);
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories() {
        return categoryRepository.findAll(Sort.by(Sort.Direction.ASC, "name"))
            .stream()
            .map(this::mapCategory)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryPriceStatsDto> getCategoryStatistics() {
        return categoryRepository.findCategoryPriceStatistics();
    }

    @Transactional
    public ProductResponse createProduct(CreateProductRequest request) {
        String normalizedSku = request.sku().trim().toUpperCase();
        if (productRepository.existsBySkuIgnoreCase(normalizedSku)) {
            throw new DuplicateResourceException("Product SKU is already registered");
        }

        Category category = categoryRepository.findBySlugIgnoreCase(request.categorySlug().trim())
            .orElseThrow(() -> new ResourceNotFoundException("Requested category does not exist"));

        String safeName = InputSecurityValidator.validateRequiredSafeText(request.name(), "name", 2, 120);
        String safeDescription = InputSecurityValidator.validateOptionalQueryText(request.description(), "description", 1000);

        Product entity = new Product(
            normalizedSku,
            safeName,
            safeDescription,
            request.price(),
            request.stockQuantity(),
            request.rating(),
            request.active(),
            category
        );
        return mapProduct(productRepository.save(entity));
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long id) {
        Product entity = productRepository.findByIdWithCategory(id)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        return mapProduct(entity);
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductBySku(String sku) {
        String safeSku = InputSecurityValidator.validateRequiredSafeText(sku, "sku", 3, 32);
        Product entity = productRepository.findBySkuWithCategory(safeSku)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        return mapProduct(entity);
    }

    @Transactional
    public ProductResponse updateProduct(Long id, UpdateProductRequest request) {
        Product entity = productRepository.findByIdWithCategory(id)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        Category category = categoryRepository.findBySlugIgnoreCase(request.categorySlug().trim())
            .orElseThrow(() -> new ResourceNotFoundException("Requested category does not exist"));

        entity.setName(InputSecurityValidator.validateRequiredSafeText(request.name(), "name", 2, 120));
        entity.setDescription(InputSecurityValidator.validateOptionalQueryText(request.description(), "description", 1000));
        entity.setPrice(request.price());
        entity.setStockQuantity(request.stockQuantity());
        entity.setRating(request.rating());
        entity.setActive(request.active());
        entity.setCategory(category);

        return mapProduct(productRepository.save(entity));
    }

    @Transactional
    public void deleteProduct(Long id) {
        Product entity = productRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        productRepository.delete(entity);
    }

    @Transactional(readOnly = true)
    public PagedResponse<ProductSummaryDto> searchProducts(
        String categorySlug,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        boolean activeOnly,
        String keyword,
        int page,
        Integer size,
        String sortBy,
        String sortDir
    ) {
        validatePaginationAndPriceBounds(page, size, minPrice, maxPrice);
        int resolvedSize = size == null ? properties.getPagination().getDefaultPageSize() : size;
        String safeSlug = InputSecurityValidator.validateOptionalQueryText(categorySlug, "categorySlug", 64);
        String likePattern = InputSecurityValidator.toEscapedLikePattern(keyword);
        Sort sort = InputSecurityValidator.resolveSort(sortBy, sortDir);

        long startNs = System.nanoTime();
        Page<ProductSummaryDto> pageResult = productRepository.searchCatalogueSummaries(
            safeSlug,
            minPrice,
            maxPrice,
            activeOnly,
            likePattern,
            PageRequest.of(page, resolvedSize, sort)
        );
        long elapsedMicros = (System.nanoTime() - startNs) / 1_000L;

        return new PagedResponse<>(
            pageResult.getContent(),
            pageResult.getNumber(),
            pageResult.getSize(),
            pageResult.getTotalElements(),
            pageResult.getTotalPages(),
            pageResult.hasNext(),
            elapsedMicros
        );
    }

    @Transactional(readOnly = true)
    public List<ProductSummaryDto> getTopRatedInStockByCategory(String categorySlug, int limit) {
        String safeSlug = InputSecurityValidator.validateRequiredSafeText(categorySlug, "categorySlug", 2, 64);
        if (limit < 1 || limit > 50) {
            throw new InvalidCatalogueInputException("limit must be between 1 and 50");
        }
        return productRepository.findTopRatedInStockByCategory(safeSlug, PageRequest.of(0, limit));
    }

    private void validatePaginationAndPriceBounds(
        int page,
        Integer size,
        BigDecimal minPrice,
        BigDecimal maxPrice
    ) {
        if (page < 0 || page > 10_000) {
            throw new InvalidCatalogueInputException("page must be between 0 and 10000");
        }
        int resolvedSize = size == null ? properties.getPagination().getDefaultPageSize() : size;
        int maxAllowed = properties.getPagination().getMaxPageSize();
        if (resolvedSize < 1 || resolvedSize > maxAllowed) {
            throw new InvalidCatalogueInputException("size must be between 1 and " + maxAllowed);
        }
        if (minPrice != null && minPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidCatalogueInputException("minPrice must be >= 0");
        }
        if (maxPrice != null && maxPrice.compareTo(MAX_CATALOGUE_PRICE) > 0) {
            throw new InvalidCatalogueInputException("maxPrice must not exceed 999999.99");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new InvalidCatalogueInputException("minPrice must not exceed maxPrice");
        }
    }

    private CategoryResponse mapCategory(Category category) {
        return new CategoryResponse(
            category.getId(),
            category.getSlug(),
            category.getName(),
            category.getDescription(),
            category.getCreatedAt(),
            category.getUpdatedAt()
        );
    }

    private ProductResponse mapProduct(Product product) {
        return new ProductResponse(
            product.getId(),
            product.getSku(),
            product.getName(),
            product.getDescription(),
            product.getPrice(),
            product.getStockQuantity(),
            product.getRating(),
            product.isActive(),
            product.getCategory().getSlug(),
            product.getCategory().getName(),
            product.getCreatedAt(),
            product.getUpdatedAt()
        );
    }
}
