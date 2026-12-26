package com.ecommerce.inventory.config;

import com.ecommerce.inventory.dto.InventoryResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class CacheConfigTest {

    @Test
    @DisplayName("A response with a restock date survives a round trip through the cache")
    void cachesResponseWithDate() {
        var values = new CacheConfig().cacheConfiguration().getValueSerializationPair();
        InventoryResponse response = new InventoryResponse();
        response.setProductId("prod1");
        response.setLastRestockDate(LocalDateTime.of(2026, 1, 2, 3, 4, 5));

        Object cached = values.read(values.write(response));

        assertThat(cached).isEqualTo(response);
    }
}
