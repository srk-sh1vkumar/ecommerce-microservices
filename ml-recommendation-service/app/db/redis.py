"""
Redis connection management for caching ML predictions.
Uses database index 1 (separate from product-service cache).
"""
from redis import asyncio as aioredis
from redis.asyncio import Redis
from typing import Optional, Any
import json
import logging

from app.config import settings

logger = logging.getLogger(__name__)


class RedisCache:
    """Redis client manager for caching predictions."""

    def __init__(self):
        self.client: Optional[Redis] = None

    async def connect(self):
        """Establish Redis connection."""
        try:
            self.client = await aioredis.from_url(
                settings.redis_url,
                max_connections=settings.redis_max_connections,
                decode_responses=True,
                encoding="utf-8"
            )

            # Test connection
            await self.client.ping()
            logger.info(f"Connected to Redis: {settings.redis_url}")

        except Exception as e:
            logger.error(f"Failed to connect to Redis: {e}")
            raise

    async def disconnect(self):
        """Close Redis connection."""
        if self.client:
            await self.client.close()
            logger.info("Disconnected from Redis")

    async def get(self, key: str) -> Optional[Any]:
        """Get value from cache."""
        if not self.client:
            await self.connect()

        try:
            value = await self.client.get(key)
            if value:
                return json.loads(value)
            return None
        except Exception as e:
            logger.error(f"Redis GET error for key {key}: {e}")
            return None

    async def set(
        self,
        key: str,
        value: Any,
        ttl: int = None
    ) -> bool:
        """Set value in cache with optional TTL."""
        if not self.client:
            await self.connect()

        try:
            ttl = ttl or settings.redis_cache_ttl
            serialized = json.dumps(value)
            await self.client.setex(key, ttl, serialized)
            return True
        except Exception as e:
            logger.error(f"Redis SET error for key {key}: {e}")
            return False

    async def delete(self, key: str) -> bool:
        """Delete key from cache."""
        if not self.client:
            await self.connect()

        try:
            await self.client.delete(key)
            return True
        except Exception as e:
            logger.error(f"Redis DELETE error for key {key}: {e}")
            return False

    async def exists(self, key: str) -> bool:
        """Check if key exists in cache."""
        if not self.client:
            await self.connect()

        try:
            return await self.client.exists(key) > 0
        except Exception as e:
            logger.error(f"Redis EXISTS error for key {key}: {e}")
            return False

    def make_cache_key(self, model_type: str, user_email: str = None, **kwargs) -> str:
        """Generate cache key for predictions."""
        parts = [f"ml:{model_type}"]

        if user_email:
            parts.append(f"user:{user_email}")

        for k, v in sorted(kwargs.items()):
            parts.append(f"{k}:{v}")

        return ":".join(parts)


# Global Redis instance
redis_cache = RedisCache()


async def get_redis() -> RedisCache:
    """Dependency injection for FastAPI."""
    return redis_cache
