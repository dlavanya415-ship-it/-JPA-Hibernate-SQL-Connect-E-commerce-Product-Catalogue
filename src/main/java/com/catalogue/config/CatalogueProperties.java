package com.catalogue.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "catalogue")
public class CatalogueProperties {

    @Valid
    private Seed seed = new Seed();

    @Valid
    private Pagination pagination = new Pagination();

    @Valid
    private Security security = new Security();

    public Seed getSeed() {
        return seed;
    }

    public void setSeed(Seed seed) {
        this.seed = seed;
    }

    public Pagination getPagination() {
        return pagination;
    }

    public void setPagination(Pagination pagination) {
        this.pagination = pagination;
    }

    public Security getSecurity() {
        return security;
    }

    public void setSecurity(Security security) {
        this.security = security;
    }

    public static class Seed {

        private boolean enabled = true;
        private boolean runOnStartup = true;

        @Min(0)
        @Max(100_000)
        private int recordCount = 15_000;

        @Min(10)
        @Max(1_000)
        private int batchSize = 100;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public boolean isRunOnStartup() {
            return runOnStartup;
        }

        public void setRunOnStartup(boolean runOnStartup) {
            this.runOnStartup = runOnStartup;
        }

        public int getRecordCount() {
            return recordCount;
        }

        public void setRecordCount(int recordCount) {
            this.recordCount = recordCount;
        }

        public int getBatchSize() {
            return batchSize;
        }

        public void setBatchSize(int batchSize) {
            this.batchSize = batchSize;
        }
    }

    public static class Pagination {

        @Min(1)
        @Max(100)
        private int defaultPageSize = 20;

        @Min(1)
        @Max(100)
        private int maxPageSize = 100;

        public int getDefaultPageSize() {
            return defaultPageSize;
        }

        public void setDefaultPageSize(int defaultPageSize) {
            this.defaultPageSize = defaultPageSize;
        }

        public int getMaxPageSize() {
            return maxPageSize;
        }

        public void setMaxPageSize(int maxPageSize) {
            this.maxPageSize = maxPageSize;
        }
    }

    public static class Security {

        private boolean failOnInsecureConfig = true;

        public boolean isFailOnInsecureConfig() {
            return failOnInsecureConfig;
        }

        public void setFailOnInsecureConfig(boolean failOnInsecureConfig) {
            this.failOnInsecureConfig = failOnInsecureConfig;
        }
    }
}
