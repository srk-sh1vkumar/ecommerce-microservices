package com.ecommerce.product.config;

import com.ecommerce.product.entity.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** Writes each cached type and reads it back with the settings the service uses. */
class CacheRoundTripTest {

    private static final Product PRODUCT = newProduct();

    @Test
    @DisplayName("A product survives the cache")
    void product() {
        assertThat(writeAndRead("product", PRODUCT)).usingRecursiveComparison().isEqualTo(PRODUCT);
    }

    @Test
    @DisplayName("A page of products survives the cache with its paging details")
    void pageOfProducts() {
        Page<Product> page = new PageImpl<>(List.of(PRODUCT), PageRequest.of(1, 5), 6);

        Page<Product> cached = writeAndRead("products", page);

        assertThat(cached.getContent()).usingRecursiveFieldByFieldElementComparator().containsExactly(PRODUCT);
        assertThat(cached.getNumber()).isEqualTo(1);
        assertThat(cached.getSize()).isEqualTo(5);
        assertThat(cached.getTotalElements()).isEqualTo(6);
    }

    private static Product newProduct() {
        Product product = new Product();
        product.setId("p1");
        product.setPrice(new BigDecimal("9.99"));
        product.setStockQuantity(5);
        return product;
    }

    @SuppressWarnings("unchecked")
    private static <T> T writeAndRead(String cache, T value) {
        RedisCacheManager manager =
                (RedisCacheManager) new CacheConfig().cacheManager(mock(RedisConnectionFactory.class));
        manager.afterPropertiesSet();
        SerializationPair<Object> pair = manager.getCacheConfigurations().get(cache).getValueSerializationPair();
        return (T) pair.read(pair.write(value));
    }
}
