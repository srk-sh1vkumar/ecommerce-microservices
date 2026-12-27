package com.ecommerce.cart.config;

import com.ecommerce.cart.entity.CartItem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** Writes each cached type and reads it back with the settings the service uses. */
class CacheRoundTripTest {

    @Test
    @DisplayName("A cart with items survives the cache")
    void cartItems() {
        CartItem item = new CartItem();
        item.setProductId("p1");
        item.setProductPrice(new BigDecimal("9.99"));
        item.setQuantity(2);

        List<CartItem> cached = writeAndRead("userCartItems", new ArrayList<>(List.of(item)));

        assertThat(cached).usingRecursiveFieldByFieldElementComparator().containsExactly(item);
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
