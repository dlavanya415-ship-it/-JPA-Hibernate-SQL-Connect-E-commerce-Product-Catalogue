# E-Commerce Product Catalogue (Spring Boot + Spring Data JPA + Hibernate)

Production-ready Java 21 + Maven e-commerce product catalogue built with normalized JPA entities, Hibernate JDBC batching, custom JPQL projection and filtering queries, externalized configuration, defensive input/config validation, and 15,000-record scale benchmarks measured with `System.nanoTime()`.

---

## 1. One-Command Build, Test & Run

### Local Maven Build & Full JUnit 5 Verification
Runs all unit, `@DataJpaTest`, security/validation, and 15,000-record scale tests, then packages the executable Spring Boot JAR:
```bash
mvn -B test package
```

Run the packaged application directly (uses externalized defaults with embedded H2 PostgreSQL-mode SQL database and auto-seeds 15,000 products on startup):
```bash
java -jar target/product-catalogue-jpa-1.0.0.jar
```

### Containerized Run with PostgreSQL (Least-Privilege Compose)
1. Create a local `.env` from `.env.example` and set a strong `POSTGRES_PASSWORD`:
   ```bash
   cp .env.example .env
   ```
2. Build and start PostgreSQL + the non-root Spring Boot service in one command:
   ```bash
   docker compose up --build
   ```

---

## 2. Measured Execution Timings (15,000-Record Scale)

All timings below were measured via `System.nanoTime()` during `mvn -B test package` on Java `21.0.13.1` + Hibernate `6.6` (Spring Boot `3.4.1`) against H2 `2.3.232` (`MODE=PostgreSQL`), batch size `100`, `10` normalized categories, and `15,000` products:

| Operation | Measured Timing | Notes |
| --- | --- | --- |
| **15,000-Record Batch Seeding** | **2,847.615 ms** (`5,267.57 records/sec`) | `SEQUENCE` IDs (`allocationSize=100`), `hibernate.jdbc.batch_size=100`, `order_inserts=true`, `flush()/clear()` per 100 rows |
| **Custom JPQL Filtered Search (Page 0)** | **47.434 ms** (`1,303` total matches) | `searchCatalogueSummaries` (`electronics`, `$25–$450`, `activeOnly=true`, keyword `pro`, `ORDER BY price ASC`, size `20`) |
| **Custom JPQL Deep Pagination (Page 250)** | **117.505 ms** | `searchCatalogueSummaries` at offset `5,000` (`page=250, size=20`, sorted by `id ASC`) |
| **Custom JPQL Aggregate Stats** | **66.174 ms** | `findCategoryPriceStatistics()` (`COUNT`, conditional `SUM`, `MIN`, `MAX`, `AVG` across all 15,000 products & 10 categories) |
| **Full Maven Test & Package Suite** | **35.657 s** (`10/10` tests passing) | `ExternalConfigurationSecurityTest` (`0.287 s`), `CategoryProductRepositoryDataJpaTest` (`9.155 s`), `CatalogueScaleAndTimingIntegrationTest` (`7.240 s`), `CatalogueApiSecurityAndValidationTest` (`6.730 s`) |

---

## 3. JPA / Hibernate / JPQL Design Notes

- **Normalized Entities (`Category` & `Product`)**:
  - `Category` (`categories`) has unique constraints on `slug` (`uk_category_slug`) and `name` (`uk_category_name`) plus a lazy `@OneToMany(mappedBy = "category")` inverse collection.
  - `Product` (`products`) references `Category` via `@ManyToOne(fetch = FetchType.LAZY, optional = false)` with explicit foreign key `fk_product_category`, unique SKU constraint `uk_product_sku`, optimistic locking (`@Version`), and composite/targeted indexes (`idx_product_sku`, `idx_product_category_active_price`, `idx_product_active_created`, `idx_product_price`, `idx_product_name`).
- **Batch-Capable Primary Keys (`SEQUENCE` vs `IDENTITY`)**:
  - Both entities use `GenerationType.SEQUENCE` (`allocationSize = 100` on `Product`, `20` on `Category`). Using `IDENTITY` forces Hibernate to execute each `INSERT` immediately to obtain generated keys, disabling JDBC batching; `SEQUENCE` pre-allocates blocks of 100 IDs so Hibernate flushes genuine multi-row JDBC batches.
- **Persistence Context Memory Control**:
  - During 15,000-record seeding, `CatalogueSeedService` resolves categories via `EntityManager.getReference(...)` (avoiding extra `SELECT`s) and calls `entityManager.flush()` + `entityManager.clear()` every `batchSize` rows so the 1st-level cache remains bounded to 100 entities instead of growing to 15,000.
- **N+1 Prevention & Constructor Projections**:
  - Single-product reads use `JOIN FETCH p.category`, while list/search endpoints execute `SELECT new com.catalogue.repository.ProductSummaryDto(...)` directly in JPQL so Hibernate hydrates immutable records in a single SQL join without proxy initialization or `open-in-view` (`spring.jpa.open-in-view=false`).
- **SQL & JPQL Injection Prevention**:
  - All repository queries use named JPQL parameters (`:categorySlug`, `:minPrice`, `:maxPrice`, `:keywordPattern`). Search keywords escape `\`, `%`, and `_` and query with `ESCAPE '\\'` so user input cannot trigger wildcard scans. Sorting maps `sortBy` through a strict allowlist before constructing `Sort`.

---

## 4. Security & Configuration Notes

- **Zero Hardcoded Secrets & Startup Validation**:
  - `application.yml`, `docker-compose.yml`, and `.env.example` contain zero hardcoded passwords, tokens, or API keys.
  - `ConfigurationSecurityValidator` runs at startup to reject secret-like tokens (`AIza...`, `sk-...`, `ghp_...`, `AKIA...`, private keys), reject hardcoded credentials inside classpath `application.yml`/`application.properties`, and reject missing or weak passwords when pointed at a non-embedded SQL database.
- **Strict Input Validation & Bounds**:
  - `@SafeCatalogueText` and `InputSecurityValidator` reject `CR` (`\r`), `LF` (`\n`), NUL (`\0`), all ISO control characters, and HTML angle brackets (`<`, `>`) across both JSON request bodies and URL query parameters.
  - Strict numeric/size bounds enforce `sku` (`^[A-Z0-9-]{3,32}$`), `slug` (`^[a-z0-9-]{2,64}$`), `price` (`0.01..999999.99`), `stockQuantity` (`0..1000000`), `rating` (`0.00..5.00`), `page` (`0..10000`), `size` (`1..100`), `recordCount` (`0..100000`), and `batchSize` (`10..1000`).
- **Safe Structured Error Handling**:
  - `GlobalExceptionHandler` (`@RestControllerAdvice`) returns uniform `ApiErrorResponse` JSON for domain, validation, conflict, and malformed payload errors while `server.error.include-stacktrace=never` and sanitized log paths prevent stack-trace, SQL, or CRLF log-forging leaks.
- **Least-Privilege Runtime & CI**:
  - `Dockerfile` runs as unprivileged user `10001:10001`.
  - `docker-compose.yml` sets `read_only: true`, mounts only `/tmp` as `noexec,nosuid` `tmpfs`, drops all Linux capabilities (`cap_drop: [ALL]`), and enforces `no-new-privileges:true`.
  - `.github/workflows/ci.yml` restricts workflow token permissions to `contents: read` and runs tests + secret/container checks on every push.

---

## 5. Short Report: Trade-Offs, Limits, and Next Improvements

### Trade-Offs
- **Offset Pagination vs. Keyset Pagination**: Spring Data `Pageable` offset pagination (`LIMIT/OFFSET`) supports arbitrary page jumping and total counts, at the cost of linear offset scan overhead (`47.434 ms` on Page 0 vs `117.505 ms` at Page 250).
- **Embedded H2 Default vs. External PostgreSQL**: Defaulting to H2 PostgreSQL compatibility mode enables zero-dependency `mvn -B test package` and single-command local execution, while externalized environment variables allow switching cleanly to PostgreSQL in `docker compose up --build` without code changes.
- **JPA `ddl-auto` Convenience vs. Versioned Migrations**: `create-drop`/`update` keeps bootstrap simple for demo and test runs, whereas production rollouts benefit from deterministic schema migrations.

### Current Limits
- **Substring `LIKE '%keyword%'` Scaling**: Leading-wildcard `LIKE` predicates cannot use standard B-tree indexes efficiently above ~100k–1M rows, causing full/index-range scans on `name` and `sku`.
- **Single-Instance Seeding State**: `BenchmarkResult` is stored in memory (`AtomicReference`), suitable for single-instance diagnostics rather than multi-replica cluster telemetry.
- **No Built-In AuthN/AuthZ Filter**: Endpoints validate and sanitize all inputs strictly, assuming an API gateway or Spring Security OAuth2/JWT layer handles caller authentication in multi-tenant deployments.

### What to Improve Next
1. **Keyset (Cursor) Pagination**: Add `(price, id)` / `(createdAt, id)` keyset queries for deep catalogue browsing so page-250 latency stays flat (`< 15 ms`) even at 1M+ rows.
2. **PostgreSQL Full-Text / Trigram Indexing + Flyway**: Add Flyway migrations (`V1__init_catalogue.sql`) with `GIN` / `pg_trgm` indexes on `products(name, sku)` to eliminate leading-wildcard `LIKE` scan cost.
3. **Read-Through Caching & Integration Tests with Testcontainers**: Cache hot `CategoryPriceStatsDto` and top-rated queries with Caffeine/Redis, and run PostgreSQL Testcontainers in CI alongside H2 tests.

---

## 6. REST API Endpoints

- `POST /api/v1/categories` — Create category
- `GET /api/v1/categories` — List categories
- `GET /api/v1/categories/statistics` — JPQL aggregate price/count stats per category
- `GET /api/v1/categories/{slug}/top-rated?limit=10` — Top-rated in-stock products
- `POST /api/v1/products` — Create product (enforces unique SKU)
- `GET /api/v1/products/{id}` / `GET /api/v1/products/sku/{sku}` — Fetch product with category
- `PUT /api/v1/products/{id}` / `DELETE /api/v1/products/{id}` — Update or delete product
- `GET /api/v1/products?category=&minPrice=&maxPrice=&activeOnly=true&keyword=&page=0&size=20&sortBy=id&sortDir=asc` — Parameterized JPQL search + projection
- `GET /api/v1/catalogue/benchmarks` — Latest `System.nanoTime()` benchmark metrics
