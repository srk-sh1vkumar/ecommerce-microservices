package com.ecommerce.order.config;

import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.OrderItem;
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
    @DisplayName("Orders survive the cache")
    void orders() {
        Order order = new Order("a@example.com", new BigDecimal("19.98"), "1 Test Street");
        order.setOrderItems(new ArrayList<>(List.of(new OrderItem("p1", "Phone", new BigDecimal("9.99"), 2))));

        assertThat(writeAndRead("userOrders", new ArrayList<>(List.of(order))))
                .usingRecursiveFieldByFieldElementComparator().containsExactly(order);
        assertThat(writeAndRead("order", order)).usingRecursiveComparison().isEqualTo(order);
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
