package com.ecommerce.product.controller;

import com.ecommerce.product.dto.ProductSearchResponse;
import com.ecommerce.product.service.IProductService;
import com.ecommerce.product.service.ProductIndexingService;
import com.ecommerce.product.service.ProductSearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Registers every controller together, as the running service does.
 * Two methods that claim the same URL make this setup fail.
 */
class ControllerMappingTest {

    private final IProductService productService = mock(IProductService.class);
    private final ProductSearchService searchService = mock(ProductSearchService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        ProductController productController = new ProductController();
        ReflectionTestUtils.setField(productController, "productService", productService);

        mockMvc = MockMvcBuilders.standaloneSetup(
                productController,
                new ProductSearchController(searchService, mock(ProductIndexingService.class)),
                mock(InventoryController.class),
                mock(RecommendationController.class),
                mock(ReviewController.class)).build();
    }

    @Test
    @DisplayName("Search by name uses the product database")
    void searchByName() throws Exception {
        when(productService.searchProductsPaged(eq("phone"), any())).thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        mockMvc.perform(get("/api/products/search").param("name", "phone")).andExpect(status().isOk());

        verify(productService).searchProductsPaged(eq("phone"), any());
        verifyNoInteractions(searchService);
    }

    @Test
    @DisplayName("Search by keyword uses the search index")
    void searchByKeyword() throws Exception {
        when(searchService.quickSearch("phone", 0, 20)).thenReturn(new ProductSearchResponse());

        mockMvc.perform(get("/api/products/search").param("keyword", "phone")).andExpect(status().isOk());

        verify(searchService).quickSearch("phone", 0, 20);
        verifyNoInteractions(productService);
    }
}
