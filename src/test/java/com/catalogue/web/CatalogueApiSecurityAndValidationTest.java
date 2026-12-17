package com.catalogue.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class CatalogueApiSecurityAndValidationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUpCategory() throws Exception {
        mockMvc.perform(post("/api/v1/categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "slug": "electronics",
                      "name": "Electronics",
                      "description": "Devices and peripherals"
                    }
                    """))
            .andExpect(status().isCreated());
    }

    @Test
    void supportsNormalCrudLifecycleAndFilteredSearch() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/api/v1/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "sku": "ELC-1001",
                      "name": "Precision Wireless Mouse",
                      "description": "Ergonomic optical sensor mouse",
                      "price": 59.95,
                      "stockQuantity": 120,
                      "rating": 4.75,
                      "active": true,
                      "categorySlug": "electronics"
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.sku").value("ELC-1001"))
            .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long id = created.get("id").asLong();

        mockMvc.perform(get("/api/v1/products/{id}", id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Precision Wireless Mouse"));

        mockMvc.perform(get("/api/v1/products")
                .param("category", "electronics")
                .param("keyword", "Wireless")
                .param("minPrice", "20.00")
                .param("maxPrice", "100.00"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.items[0].sku").value("ELC-1001"));

        mockMvc.perform(put("/api/v1/products/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "Precision Wireless Mouse v2",
                      "description": "Updated sensor",
                      "price": 64.95,
                      "stockQuantity": 95,
                      "rating": 4.85,
                      "active": true,
                      "categorySlug": "electronics"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.price").value(64.95));

        mockMvc.perform(delete("/api/v1/products/{id}", id))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/products/{id}", id))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void rejectsCrLfControlCharactersAndHtmlAngleBracketsInBodyAndQuery() throws Exception {
        mockMvc.perform(post("/api/v1/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "sku": "ELC-2001",
                      "name": "Mouse\\r\\nInjectedHeader: bad",
                      "description": "Safe desc",
                      "price": 29.99,
                      "stockQuantity": 10,
                      "rating": 4.50,
                      "active": true,
                      "categorySlug": "electronics"
                    }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mockMvc.perform(post("/api/v1/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "sku": "ELC-2002",
                      "name": "<script>alert(1)</script>",
                      "description": "XSS attempt",
                      "price": 29.99,
                      "stockQuantity": 10,
                      "rating": 4.50,
                      "active": true,
                      "categorySlug": "electronics"
                    }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mockMvc.perform(get("/api/v1/products")
                .param("keyword", "laptop\nforged"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        mockMvc.perform(get("/api/v1/products")
                .param("keyword", "<img src=x>"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void enforcesBoundsDuplicateSkuHandlingAndNoInternalStackLeak() throws Exception {
        mockMvc.perform(get("/api/v1/products").param("size", "101"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        mockMvc.perform(get("/api/v1/products").param("size", "0"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        mockMvc.perform(get("/api/v1/products").param("page", "-1"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        mockMvc.perform(get("/api/v1/products").param("sortBy", "passwordHash"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        mockMvc.perform(post("/api/v1/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "sku": "ELC-3001",
                      "name": "Duplicate Check Item",
                      "description": "First insert",
                      "price": 19.99,
                      "stockQuantity": 5,
                      "rating": 4.00,
                      "active": true,
                      "categorySlug": "electronics"
                    }
                    """))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "sku": "ELC-3001",
                      "name": "Duplicate Check Item Two",
                      "description": "Second insert",
                      "price": 29.99,
                      "stockQuantity": 5,
                      "rating": 4.00,
                      "active": true,
                      "categorySlug": "electronics"
                    }
                    """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("DUPLICATE_RESOURCE"))
            .andExpect(jsonPath("$.message").value(not(containsString("SQL"))))
            .andExpect(jsonPath("$.message").value(not(containsString("ConstraintViolationException"))));

        mockMvc.perform(post("/api/v1/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{malformed json"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
            .andExpect(jsonPath("$.message").value(not(containsString("Jackson"))));
    }
}
