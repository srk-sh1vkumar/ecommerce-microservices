"""
NCF Predictor for serving recommendations.

Handles:
- Model loading and lazy initialization
- Inference with caching
- Top-K recommendation generation
- User/product ID mapping
"""

import numpy as np
from typing import List, Dict, Optional, Tuple
import logging
import time
from pathlib import Path
import pickle

from .model import NCFModel
from app.db.redis import RedisCache
from app.config import settings

logger = logging.getLogger(__name__)


class NCFPredictor:
    """
    NCF predictor for production inference.

    Features:
    - Lazy model loading (load on first request)
    - Redis caching for predictions
    - Efficient top-K recommendation generation
    - ID mapping (email/productId -> internal indices)
    """

    def __init__(self, redis_cache: Optional[RedisCache] = None):
        """
        Initialize predictor.

        Args:
            redis_cache: Optional Redis cache instance
        """
        self.model: Optional[NCFModel] = None
        self.redis_cache = redis_cache

        # ID mappings (loaded with model)
        self.user_to_idx: Dict[str, int] = {}  # email -> user_idx
        self.idx_to_user: Dict[int, str] = {}
        self.product_to_idx: Dict[str, int] = {}  # product_id -> product_idx
        self.idx_to_product: Dict[int, str] = {}

        self.model_version: str = "unknown"
        self.model_loaded: bool = False

    def load_model(
        self,
        model_path: str = None,
        mappings_path: str = None
    ):
        """
        Load NCF model and ID mappings.

        Args:
            model_path: Path to saved model (default: settings.model_path/ncf/model.h5)
            mappings_path: Path to ID mappings (default: settings.model_path/ncf/mappings.pkl)
        """
        if model_path is None:
            model_path = f"{settings.model_path}/ncf/model.h5"
        if mappings_path is None:
            mappings_path = f"{settings.model_path}/ncf/mappings.pkl"

        start_time = time.time()

        # Load model
        if not Path(model_path).exists():
            logger.warning(f"NCF model not found at {model_path} - model not loaded")
            return False

        try:
            # Load TensorFlow model
            from tensorflow import keras
            self.model = keras.models.load_model(model_path)
            logger.info(f"NCF model loaded from {model_path}")

            # Load ID mappings
            if Path(mappings_path).exists():
                with open(mappings_path, 'rb') as f:
                    mappings = pickle.load(f)
                    self.user_to_idx = mappings['user_to_idx']
                    self.idx_to_user = mappings['idx_to_user']
                    self.product_to_idx = mappings['product_to_idx']
                    self.idx_to_product = mappings['idx_to_product']

                logger.info(f"Loaded mappings: {len(self.user_to_idx)} users, {len(self.product_to_idx)} products")
            else:
                logger.warning(f"Mappings file not found at {mappings_path}")

            # Extract model version from path
            self.model_version = Path(model_path).parent.name
            self.model_loaded = True

            load_time = time.time() - start_time
            logger.info(f"NCF model loaded successfully in {load_time:.2f}s")
            return True

        except Exception as e:
            logger.error(f"Failed to load NCF model: {e}")
            self.model_loaded = False
            return False

    async def predict_top_k(
        self,
        user_email: str,
        candidate_product_ids: Optional[List[str]] = None,
        top_k: int = 10,
        use_cache: bool = True
    ) -> List[Dict[str, any]]:
        """
        Generate top-K product recommendations for a user.

        Args:
            user_email: User email address
            candidate_product_ids: Optional list of candidate products (if None, use all products)
            top_k: Number of recommendations to return
            use_cache: Whether to use Redis cache

        Returns:
            List of recommendations: [{"product_id": str, "score": float, "reason": str}, ...]
        """
        if not self.model_loaded:
            logger.warning("NCF model not loaded, attempting to load...")
            self.load_model()
            if not self.model_loaded:
                return []

        # Check cache
        if use_cache and self.redis_cache:
            cache_key = f"ncf:recommendations:{user_email}:{top_k}"
            cached = await self.redis_cache.get(cache_key)
            if cached:
                logger.debug(f"Cache hit for user {user_email}")
                return cached

        start_time = time.time()

        # Map user email to index
        if user_email not in self.user_to_idx:
            logger.warning(f"User {user_email} not in training data (cold start)")
            return []

        user_idx = self.user_to_idx[user_email]

        # Get candidate products
        if candidate_product_ids:
            # Filter to products in training data
            candidate_indices = [
                self.product_to_idx[pid]
                for pid in candidate_product_ids
                if pid in self.product_to_idx
            ]
        else:
            # Use all products
            candidate_indices = list(range(len(self.product_to_idx)))

        if not candidate_indices:
            logger.warning(f"No valid candidate products for user {user_email}")
            return []

        # Prepare batch prediction
        user_indices = np.array([user_idx] * len(candidate_indices))
        product_indices = np.array(candidate_indices)

        # Predict scores
        scores = self.model.predict(
            [user_indices, product_indices],
            batch_size=512,
            verbose=0
        ).flatten()

        # Get top-K
        top_k_actual = min(top_k, len(scores))
        top_indices = np.argsort(scores)[-top_k_actual:][::-1]  # Descending order

        # Build recommendations
        recommendations = []
        for idx in top_indices:
            product_idx = candidate_indices[idx]
            product_id = self.idx_to_product[product_idx]
            score = float(scores[idx])

            recommendations.append({
                "product_id": product_id,
                "score": score,
                "reason": f"NCF prediction (v{self.model_version})"
            })

        latency_ms = (time.time() - start_time) * 1000
        logger.info(f"Generated {len(recommendations)} NCF recommendations for {user_email} in {latency_ms:.1f}ms")

        # Cache results
        if use_cache and self.redis_cache:
            await self.redis_cache.set(
                f"ncf:recommendations:{user_email}:{top_k}",
                recommendations,
                ttl=settings.redis_cache_ttl
            )

        return recommendations

    async def predict_score(
        self,
        user_email: str,
        product_id: str
    ) -> Optional[float]:
        """
        Predict interaction score for a specific user-product pair.

        Args:
            user_email: User email
            product_id: Product ID

        Returns:
            Prediction score (0-1) or None if user/product not found
        """
        if not self.model_loaded:
            self.load_model()
            if not self.model_loaded:
                return None

        # Check if user and product exist
        if user_email not in self.user_to_idx or product_id not in self.product_to_idx:
            return None

        user_idx = self.user_to_idx[user_email]
        product_idx = self.product_to_idx[product_id]

        # Predict
        score = self.model.predict(
            [np.array([user_idx]), np.array([product_idx])],
            verbose=0
        )[0][0]

        return float(score)

    def get_similar_products(
        self,
        product_id: str,
        top_k: int = 10
    ) -> List[Tuple[str, float]]:
        """
        Find similar products based on embedding cosine similarity.

        Args:
            product_id: Source product ID
            top_k: Number of similar products to return

        Returns:
            List of (product_id, similarity_score) tuples
        """
        if not self.model_loaded or product_id not in self.product_to_idx:
            return []

        # Get product embedding
        product_idx = self.product_to_idx[product_id]
        query_embedding = self.model.get_layer('gmf_product_embedding').get_weights()[0][product_idx]

        # Get all product embeddings
        all_embeddings = self.model.get_layer('gmf_product_embedding').get_weights()[0]

        # Compute cosine similarity
        query_norm = np.linalg.norm(query_embedding)
        all_norms = np.linalg.norm(all_embeddings, axis=1)
        similarities = np.dot(all_embeddings, query_embedding) / (all_norms * query_norm + 1e-9)

        # Get top-K (excluding self)
        top_indices = np.argsort(similarities)[-(top_k + 1):-1][::-1]

        similar_products = [
            (self.idx_to_product[idx], float(similarities[idx]))
            for idx in top_indices
            if idx != product_idx
        ]

        return similar_products[:top_k]

    def get_stats(self) -> Dict[str, any]:
        """Get predictor statistics."""
        return {
            "model_loaded": self.model_loaded,
            "model_version": self.model_version,
            "num_users": len(self.user_to_idx),
            "num_products": len(self.product_to_idx),
            "cache_enabled": self.redis_cache is not None
        }


# Global predictor instance (singleton)
ncf_predictor = NCFPredictor()
