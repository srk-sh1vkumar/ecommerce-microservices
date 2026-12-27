package com.ecommerce.user.config;

import com.ecommerce.user.dto.UserResponseDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** Writes each cached type and reads it back with the settings the service uses. */
class CacheRoundTripTest {

    @Test
    @DisplayName("A user survives the cache")
    void user() {
        UserResponseDTO user = new UserResponseDTO();
        user.setEmail("a@example.com");
        user.setFirstName("Ann");
        user.setLastName("Lee");
        user.setCreatedAt(LocalDateTime.of(2026, 1, 2, 3, 4, 5));

        assertThat(writeAndRead("userByEmail", user)).usingRecursiveComparison().isEqualTo(user);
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
