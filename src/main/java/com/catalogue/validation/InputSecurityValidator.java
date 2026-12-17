package com.catalogue.validation;

import com.catalogue.exception.InvalidCatalogueInputException;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Sort;

public final class InputSecurityValidator {

    private static final Map<String, String> ALLOWED_SORT_FIELDS = Map.of(
        "id", "id",
        "sku", "sku",
        "name", "name",
        "price", "price",
        "stockQuantity", "stockQuantity",
        "rating", "rating",
        "createdAt", "createdAt"
    );

    private static final Set<String> ALLOWED_SORT_DIRECTIONS = Set.of("asc", "desc");

    private InputSecurityValidator() {
    }

    public static boolean isSafeText(String value) {
        if (value == null) {
            return true;
        }
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch == '\r' || ch == '\n' || ch == '\0' || Character.isISOControl(ch)) {
                return false;
            }
            if (ch == '<' || ch == '>') {
                return false;
            }
        }
        return true;
    }

    public static String validateOptionalQueryText(String value, String fieldName, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new InvalidCatalogueInputException(
                fieldName + " exceeds maximum allowed length of " + maxLength
            );
        }
        if (!isSafeText(trimmed)) {
            throw new InvalidCatalogueInputException(
                fieldName + " contains disallowed control characters, line breaks, or HTML angle brackets"
            );
        }
        return trimmed;
    }

    public static String validateRequiredSafeText(String value, String fieldName, int minLength, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new InvalidCatalogueInputException(fieldName + " must not be blank");
        }
        String trimmed = value.trim();
        if (trimmed.length() < minLength || trimmed.length() > maxLength) {
            throw new InvalidCatalogueInputException(
                fieldName + " length must be between " + minLength + " and " + maxLength
            );
        }
        if (!isSafeText(trimmed)) {
            throw new InvalidCatalogueInputException(
                fieldName + " contains disallowed control characters, line breaks, or HTML angle brackets"
            );
        }
        return trimmed;
    }

    public static String toEscapedLikePattern(String keyword) {
        String safe = validateOptionalQueryText(keyword, "keyword", 120);
        if (safe == null) {
            return null;
        }
        String escaped = safe.toLowerCase()
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    public static Sort resolveSort(String sortBy, String sortDir) {
        String safeField = (sortBy == null || sortBy.isBlank()) ? "id" : sortBy.trim();
        if (!isSafeText(safeField) || !ALLOWED_SORT_FIELDS.containsKey(safeField)) {
            throw new InvalidCatalogueInputException("Unsupported sortBy field");
        }
        String safeDir = (sortDir == null || sortDir.isBlank()) ? "asc" : sortDir.trim().toLowerCase();
        if (!isSafeText(safeDir) || !ALLOWED_SORT_DIRECTIONS.contains(safeDir)) {
            throw new InvalidCatalogueInputException("sortDir must be 'asc' or 'desc'");
        }
        Sort.Direction direction = "desc".equals(safeDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        return Sort.by(direction, ALLOWED_SORT_FIELDS.get(safeField));
    }

    public static String sanitizeForLog(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (!Character.isISOControl(ch)) {
                sb.append(ch);
            } else {
                sb.append('_');
            }
        }
        return sb.toString();
    }
}
