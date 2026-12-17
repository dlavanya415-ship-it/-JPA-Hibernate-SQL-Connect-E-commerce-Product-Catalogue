package com.catalogue.config;

import com.catalogue.exception.InvalidConfigurationSecurityException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.Environment;
import org.springframework.core.env.PropertySource;
import org.springframework.stereotype.Component;

@Component
public class ConfigurationSecurityValidator implements ApplicationRunner {

    private static final List<Pattern> FORBIDDEN_SECRET_PATTERNS = List.of(
        Pattern.compile("AIza[0-9A-Za-z_-]{20,}"),
        Pattern.compile("sk-[0-9A-Za-z]{16,}"),
        Pattern.compile("ghp_[0-9A-Za-z]{20,}"),
        Pattern.compile("AKIA[0-9A-Z]{16}"),
        Pattern.compile("-----BEGIN\\s+[A-Z ]*PRIVATE KEY-----")
    );

    private static final Set<String> WEAK_PASSWORDS = Set.of(
        "password", "changeme", "admin", "admin123", "secret", "123456", "postgres", "root", "qwerty"
    );

    private final Environment environment;
    private final CatalogueProperties properties;

    public ConfigurationSecurityValidator(Environment environment, CatalogueProperties properties) {
        this.environment = environment;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (properties.getSecurity().isFailOnInsecureConfig()) {
            validateEnvironment(environment, properties);
        }
    }

    public void validateEnvironment(Environment env, CatalogueProperties props) {
        if (props.getPagination().getDefaultPageSize() > props.getPagination().getMaxPageSize()) {
            throw new InvalidConfigurationSecurityException(
                "catalogue.pagination.default-page-size must not exceed max-page-size"
            );
        }

        if (env instanceof ConfigurableEnvironment configurableEnv) {
            for (PropertySource<?> source : configurableEnv.getPropertySources()) {
                if (!(source instanceof EnumerablePropertySource<?> enumerable)) {
                    continue;
                }
                String sourceName = source.getName();
                boolean isClasspathConfig = (sourceName.contains("class path resource") || sourceName.contains("classpath:"))
                    && (sourceName.contains("application.yml") || sourceName.contains("application.properties"));

                for (String key : enumerable.getPropertyNames()) {
                    if (!isApplicationRelevantKey(key)) {
                        continue;
                    }
                    Object rawVal = enumerable.getProperty(key);
                    if (rawVal == null) {
                        continue;
                    }
                    String val = rawVal.toString();

                    if (isClasspathConfig && isSensitiveCredentialKey(key) && !val.isBlank() && !isEnvPlaceholder(val)) {
                        throw new InvalidConfigurationSecurityException(
                            "Sensitive credential property '" + key + "' must be externalized, not hardcoded in classpath config"
                        );
                    }

                    for (Pattern pattern : FORBIDDEN_SECRET_PATTERNS) {
                        if (pattern.matcher(val).find()) {
                            throw new InvalidConfigurationSecurityException(
                                "Secret-like token value detected in configuration property '" + key + "'"
                            );
                        }
                    }
                }
            }
        }

        String jdbcUrl = env.getProperty("spring.datasource.url", "");
        String dbPassword = env.getProperty("spring.datasource.password", "");
        if (!jdbcUrl.isBlank() && !jdbcUrl.startsWith("jdbc:h2:mem:")) {
            if (dbPassword.isBlank()) {
                throw new InvalidConfigurationSecurityException(
                    "Non-embedded database URL requires a non-empty externalized CATALOGUE_DB_PASSWORD"
                );
            }
            if (WEAK_PASSWORDS.contains(dbPassword.toLowerCase(Locale.ROOT))) {
                throw new InvalidConfigurationSecurityException(
                    "Weak or default database password rejected for non-embedded datasource"
                );
            }
        }
    }

    private boolean isApplicationRelevantKey(String key) {
        String lower = key.toLowerCase(Locale.ROOT);
        return lower.startsWith("spring.")
            || lower.startsWith("catalogue.")
            || lower.startsWith("server.")
            || lower.startsWith("management.");
    }

    private boolean isSensitiveCredentialKey(String key) {
        String lower = key.toLowerCase(Locale.ROOT);
        return lower.contains("password")
            || lower.contains("secret")
            || lower.contains("api-key")
            || lower.contains("apikey")
            || lower.contains("token");
    }

    private boolean isEnvPlaceholder(String value) {
        return value.startsWith("${") && value.endsWith("}");
    }
}
