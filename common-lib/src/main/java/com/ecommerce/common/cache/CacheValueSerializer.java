package com.ecommerce.common.cache;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;

import java.util.ArrayList;
import java.util.List;

/**
 * JSON serializer for values in the Redis cache, shared by all services.
 *
 * <p>Spring's default JSON serializer cannot write {@code LocalDateTime}, cannot
 * read back objects with calculated getters, and cannot read back a {@link Page}.
 * The sort order of a cached page is not kept.
 */
public class CacheValueSerializer implements RedisSerializer<Object> {

    private final GenericJackson2JsonRedisSerializer json = new GenericJackson2JsonRedisSerializer()
            .configure(mapper -> mapper
                    .registerModule(new JavaTimeModule())
                    .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES));

    @Override
    public byte[] serialize(Object value) {
        return json.serialize(value instanceof Page<?> page && page.getPageable().isPaged()
                ? CachedPage.from(page) : value);
    }

    @Override
    public Object deserialize(byte[] bytes) {
        Object value = json.deserialize(bytes);
        return value instanceof CachedPage page ? page.toPage() : value;
    }

    /** The parts of a page that are needed to rebuild it. */
    static class CachedPage {
        public List<Object> content;
        public int number;
        public int size;
        public long total;

        static CachedPage from(Page<?> page) {
            CachedPage cached = new CachedPage();
            cached.content = new ArrayList<>(page.getContent());
            cached.number = page.getNumber();
            cached.size = page.getSize();
            cached.total = page.getTotalElements();
            return cached;
        }

        Page<Object> toPage() {
            return new PageImpl<>(content, PageRequest.of(number, size), total);
        }
    }
}
