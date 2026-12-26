"""
MongoDB connection management using Motor (async MongoDB driver).
Shares the same MongoDB instance with Java services.
"""
from motor.motor_asyncio import AsyncIOMotorClient, AsyncIOMotorDatabase
from typing import Optional
import logging

from app.config import settings

logger = logging.getLogger(__name__)


class MongoDB:
    """MongoDB client manager."""

    def __init__(self):
        self.client: Optional[AsyncIOMotorClient] = None
        self.db: Optional[AsyncIOMotorDatabase] = None

    async def connect(self):
        """Establish MongoDB connection."""
        try:
            self.client = AsyncIOMotorClient(
                settings.mongodb_uri,
                maxPoolSize=settings.mongodb_max_pool_size,
                minPoolSize=settings.mongodb_min_pool_size,
                serverSelectionTimeoutMS=5000
            )
            self.db = self.client[settings.mongodb_database]

            # Test connection
            await self.client.admin.command('ping')
            logger.info(f"Connected to MongoDB: {settings.mongodb_database}")

        except Exception as e:
            logger.error(f"Failed to connect to MongoDB: {e}")
            raise

    async def disconnect(self):
        """Close MongoDB connection."""
        if self.client:
            self.client.close()
            logger.info("Disconnected from MongoDB")

    async def get_database(self) -> AsyncIOMotorDatabase:
        """Get database instance."""
        if not self.db:
            await self.connect()
        return self.db

    async def get_collection(self, name: str):
        """Get collection by name."""
        db = await self.get_database()
        return db[name]


# Global MongoDB instance
mongodb = MongoDB()


async def get_mongodb() -> MongoDB:
    """Dependency injection for FastAPI."""
    return mongodb
