"""
Visual Similarity Search.

Efficient similarity search for product image embeddings.
Uses MongoDB for storage and cosine similarity for ranking.

Use case: "Find products that look like this" or "Visual search by image upload"
"""

import numpy as np
from typing import List, Dict, Optional, Tuple
from motor.motor_asyncio import AsyncIOMotorDatabase
import logging
import time

from .image_encoder import ImageEncoder

logger = logging.getLogger(__name__)


class VisualSimilaritySearch:
    """
    Visual similarity search engine.

    Features:
    - Store pre-computed image embeddings in MongoDB
    - Fast top-K similarity search using cosine similarity
    - Support for query by image URL or product ID
    - Caching for frequently searched products
    """

    def __init__(
        self,
        db: AsyncIOMotorDatabase,
        encoder: ImageEncoder,
        collection_name: str = "product_image_embeddings"
    ):
        """
        Initialize similarity search.

        Args:
            db: MongoDB database instance
            encoder: Image encoder for generating embeddings
            collection_name: MongoDB collection name for embeddings
        """
        self.db = db
        self.encoder = encoder
        self.collection_name = collection_name
        self.collection = self.db[collection_name]

    async def store_embedding(
        self,
        product_id: str,
        embedding: np.ndarray,
        image_url: Optional[str] = None,
        metadata: Optional[Dict] = None
    ):
        """
        Store product image embedding in MongoDB.

        Args:
            product_id: Product ID
            embedding: Image embedding vector (1280-dim)
            image_url: Optional image URL
            metadata: Optional metadata (category, etc.)
        """
        document = {
            "product_id": product_id,
            "embedding": embedding.tolist(),  # Convert to list for MongoDB
            "embedding_dim": len(embedding),
            "image_url": image_url,
            "metadata": metadata or {},
            "created_at": time.time()
        }

        await self.collection.update_one(
            {"product_id": product_id},
            {"$set": document},
            upsert=True
        )

        logger.debug(f"Stored embedding for product {product_id}")

    async def get_embedding(self, product_id: str) -> Optional[np.ndarray]:
        """
        Retrieve embedding for a product.

        Args:
            product_id: Product ID

        Returns:
            Embedding vector or None if not found
        """
        document = await self.collection.find_one({"product_id": product_id})

        if document and "embedding" in document:
            return np.array(document["embedding"], dtype=np.float32)

        return None

    async def search_similar_by_product(
        self,
        product_id: str,
        top_k: int = 10,
        filter_metadata: Optional[Dict] = None
    ) -> List[Dict[str, any]]:
        """
        Find similar products by product ID.

        Args:
            product_id: Source product ID
            top_k: Number of similar products to return
            filter_metadata: Optional metadata filters (e.g., {"category": "Electronics"})

        Returns:
            List of similar products with similarity scores
        """
        # Get query embedding
        query_embedding = await self.get_embedding(product_id)

        if query_embedding is None:
            logger.warning(f"No embedding found for product {product_id}")
            return []

        # Search by embedding
        return await self.search_similar_by_embedding(
            query_embedding,
            top_k=top_k + 1,  # +1 to exclude self
            exclude_product_id=product_id,
            filter_metadata=filter_metadata
        )

    async def search_similar_by_image_url(
        self,
        image_url: str,
        top_k: int = 10,
        filter_metadata: Optional[Dict] = None
    ) -> List[Dict[str, any]]:
        """
        Find similar products by image URL.

        Args:
            image_url: URL of query image
            top_k: Number of similar products to return
            filter_metadata: Optional metadata filters

        Returns:
            List of similar products with similarity scores
        """
        start_time = time.time()

        # Encode query image
        try:
            query_embedding = self.encoder.encode_from_url(image_url)
        except Exception as e:
            logger.error(f"Failed to encode image from URL: {e}")
            return []

        encode_time = (time.time() - start_time) * 1000
        logger.debug(f"Image encoding took {encode_time:.1f}ms")

        # Search by embedding
        return await self.search_similar_by_embedding(
            query_embedding,
            top_k=top_k,
            filter_metadata=filter_metadata
        )

    async def search_similar_by_embedding(
        self,
        query_embedding: np.ndarray,
        top_k: int = 10,
        exclude_product_id: Optional[str] = None,
        filter_metadata: Optional[Dict] = None
    ) -> List[Dict[str, any]]:
        """
        Find similar products by embedding vector.

        Args:
            query_embedding: Query embedding vector (1280-dim, L2-normalized)
            top_k: Number of similar products to return
            exclude_product_id: Optional product ID to exclude (e.g., query product itself)
            filter_metadata: Optional metadata filters

        Returns:
            List of similar products with similarity scores
        """
        start_time = time.time()

        # Build MongoDB query
        query = {}
        if exclude_product_id:
            query["product_id"] = {"$ne": exclude_product_id}
        if filter_metadata:
            for key, value in filter_metadata.items():
                query[f"metadata.{key}"] = value

        # Fetch all candidate embeddings
        # Note: For production with large datasets, consider using vector database
        # (e.g., Milvus, Faiss, Pinecone) for faster similarity search
        cursor = self.collection.find(query)

        candidates = []
        async for document in cursor:
            product_id = document["product_id"]
            embedding = np.array(document["embedding"], dtype=np.float32)

            # Compute cosine similarity (embeddings are L2-normalized)
            similarity = float(np.dot(query_embedding, embedding))

            candidates.append({
                "product_id": product_id,
                "similarity_score": similarity,
                "image_url": document.get("image_url"),
                "metadata": document.get("metadata", {})
            })

        # Sort by similarity (descending)
        candidates.sort(key=lambda x: x["similarity_score"], reverse=True)

        # Return top-K
        results = candidates[:top_k]

        search_time = (time.time() - start_time) * 1000
        logger.info(f"Visual similarity search: {len(results)} results in {search_time:.1f}ms")

        return results

    async def get_stats(self) -> Dict[str, any]:
        """Get statistics about stored embeddings."""
        count = await self.collection.count_documents({})

        return {
            "total_embeddings": count,
            "collection_name": self.collection_name,
            "embedding_dim": self.encoder.get_embedding_dim()
        }

    async def delete_embedding(self, product_id: str):
        """Delete embedding for a product."""
        result = await self.collection.delete_one({"product_id": product_id})
        logger.info(f"Deleted embedding for product {product_id}: {result.deleted_count} documents")

    async def clear_all_embeddings(self):
        """Clear all embeddings (use with caution!)."""
        result = await self.collection.delete_many({})
        logger.warning(f"Cleared all embeddings: {result.deleted_count} documents deleted")


# Helper function to create similarity search instance
def create_similarity_search(
    db: AsyncIOMotorDatabase,
    encoder: Optional[ImageEncoder] = None
) -> VisualSimilaritySearch:
    """
    Create visual similarity search instance.

    Args:
        db: MongoDB database
        encoder: Optional image encoder (uses global instance if None)

    Returns:
        VisualSimilaritySearch instance
    """
    if encoder is None:
        from .image_encoder import image_encoder
        encoder = image_encoder

    return VisualSimilaritySearch(db, encoder)
