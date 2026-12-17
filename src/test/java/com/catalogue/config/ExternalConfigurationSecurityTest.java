package com.catalogue.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.catalogue.exception.InvalidConfigurationSecurityException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

class ExternalConfigurationSecurityTest {

    @Test
    void acceptsCleanExternalizedH2Configuration() {
        MockEnvironment env = new MockEnvironment()
            .withProperty("spring.datasource.url", "jdbc:h2:mem:catalogue_test;MODE=PostgreSQL")
            .withProperty("spring.datasource.username", "sa")
            .withProperty("spring.datasource.password", "");
        CatalogueProperties props = new CatalogueProperties();
        ConfigurationSecurityValidator validator = new ConfigurationSecurityValidator(env, props);

        assertThatCode(() -> validator.validateEnvironment(env, props))
            .doesNotThrowAnyException();
    }

    @Test
    void rejectsHardcodedSecretLikeTokensInConfiguration() {
        MockEnvironment env = new MockEnvironment()
            .withProperty("spring.datasource.url", "jdbc:h2:mem:catalogue_test")
            .withProperty("catalogue.external.token", "ghp_ExampleSecretTokenValue1234567890");
        CatalogueProperties props = new CatalogueProperties();
        ConfigurationSecurityValidator validator = new ConfigurationSecurityValidator(env, props);

        assertThatThrownBy(() -> validator.validateEnvironment(env, props))
            .isInstanceOf(InvalidConfigurationSecurityException.class)
            .hasMessageContaining("Secret-like token value");
    }

    @Test
    void rejectsWeakOrMissingPasswordOnNonEmbeddedDatasource() {
        MockEnvironment missingPasswordEnv = new MockEnvironment()
            .withProperty("spring.datasource.url", "jdbc:postgresql://db:5432/catalogue")
            .withProperty("spring.datasource.password", "");
        CatalogueProperties props = new CatalogueProperties();
        ConfigurationSecurityValidator validator1 = new ConfigurationSecurityValidator(missingPasswordEnv, props);

        assertThatThrownBy(() -> validator1.validateEnvironment(missingPasswordEnv, props))
            .isInstanceOf(InvalidConfigurationSecurityException.class)
            .hasMessageContaining("requires a non-empty externalized CATALOGUE_DB_PASSWORD");

        MockEnvironment weakPasswordEnv = new MockEnvironment()
            .withProperty("spring.datasource.url", "jdbc:postgresql://db:5432/catalogue")
            .withProperty("spring.datasource.password", "changeme");
        ConfigurationSecurityValidator validator2 = new ConfigurationSecurityValidator(weakPasswordEnv, props);

        assertThatThrownBy(() -> validator2.validateEnvironment(weakPasswordEnv, props))
            .isInstanceOf(InvalidConfigurationSecurityException.class)
            .hasMessageContaining("Weak or default database password");
    }

    @Test
    void rejectsHardcodedCredentialInClasspathApplicationConfig() {
        MockEnvironment env = new MockEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource(
            "Config resource 'class path resource [application.yml]'",
            Map.of("spring.datasource.password", "NonExternalizedLiteral99!")
        ));
        CatalogueProperties props = new CatalogueProperties();
        ConfigurationSecurityValidator validator = new ConfigurationSecurityValidator(env, props);

        assertThatThrownBy(() -> validator.validateEnvironment(env, props))
            .isInstanceOf(InvalidConfigurationSecurityException.class)
            .hasMessageContaining("must be externalized");
    }
}
