"""
Sequence Predictor for serving LSTM/GRU recommendations.

Handles:
- Model loading (LSTM or GRU)
- Sequence preprocessing from user history
- Inference with caching
- Top-K next product predictions
"""

import numpy as np
from typing import List, Dict, Optional, Tuple
import logging
import time
from pathlib import Path
import pickle

from tensorflow import keras
from app.db.redis import RedisCache
from app.config import settings

logger = logging.getLogger(__name__)


class SequencePredictor:
    """
    Sequence predictor for production inference.

    Features:
    - Lazy model loading (LSTM or GRU)
    - Redis caching for predictions
    - Sequence preprocessing from raw product IDs
    - Top-K next product recommendations
    - Product ID mapping
    """

    def __init__(
        self,
        model_type: str = "lstm",  # "lstm" or "gru"
        redis_cache: Optional[RedisCache] = None
    ):
        """
        Initialize sequence predictor.

        Args:
            model_type: Type of model to use ("lstm" or "gru")
            redis_cache: Optional Redis cache instance
        """
        self.model_type = model_type
        self.model = None
        self.redis_cache = redis_cache

        # ID mappings (loaded with model)
        self.product_to_idx: Dict[str, int] = {}  # product_id -> product_idx
        self.idx_to_product: Dict[int, str] = {}

        self.sequence_length: int = 20  # Max sequence length
        self.model_version: str = "unknown"
        self.model_loaded: bool = False

    def load_model(
        self,
        model_path: str = None,
        mappings_path: str = None
    ):
        """
        Load sequence model and ID mappings.

        Args:
            model_path: Path to saved model (default: settings.model_path/sequence_{type}/model.h5)
            mappings_path: Path to ID mappings (default: settings.model_path/sequence_{type}/mappings.pkl)
        """
        if model_path is None:
            model_path = f"{settings.model_path}/sequence_{self.model_type}/model.h5"
        if mappings_path is None:
            mappings_path = f"{settings.model_path}/sequence_{self.model_type}/mappings.pkl"

        start_time = time.time()

        # Load model
        if not Path(model_path).exists():
            logger.warning(f"Sequence model not found at {model_path}")
            return False

        try:
            # Load Keras model
            self.model = keras.models.load_model(model_path)
            logger.info(f"Sequence model ({self.model_type.upper()}) loaded from {model_path}")

            # Load ID mappings
            if Path(mappings_path).exists():
                with open(mappings_path, 'rb') as f:
                    mappings = pickle.load(f)
                    self.product_to_idx = mappings['product_to_idx']
                    self.idx_to_product = mappings['idx_to_product']
                    self.sequence_length = mappings.get('sequence_length', 20)

                logger.info(f"Loaded mappings: {len(self.product_to_idx)} products, seq_len={self.sequence_length}")
            else:
                logger.warning(f"Mappings file not found at {mappings_path}")

            # Extract model version
            self.model_version = Path(model_path).parent.name
            self.model_loaded = True

            load_time = time.time() - start_time
            logger.info(f"Sequence model loaded successfully in {load_time:.2f}s")
            return True

        except Exception as e:
            logger.error(f"Failed to load sequence model: {e}")
            self.model_loaded = False
            return False

    def _preprocess_sequence(
        self,
        product_history: List[str]
    ) -> Optional[np.ndarray]:
        """
        Convert product ID history to padded sequence.

        Args:
            product_history: List of product IDs (most recent last)

        Returns:
            Padded sequence [1, sequence_length] or None if no valid products
        """
        # Map product IDs to indices
        sequence_indices = [
            self.product_to_idx[pid]
            for pid in product_history
            if pid in self.product_to_idx
        ]

        if not sequence_indices:
            logger.warning("No valid products in history")
            return None

        # Take last N products (most recent)
        if len(sequence_indices) > self.sequence_length:
            sequence_indices = sequence_indices[-self.sequence_length:]

        # Pad sequence to sequence_length (pad with 0 at beginning)
        if len(sequence_indices) < self.sequence_length:
            padding = [0] * (self.sequence_length - len(sequence_indices))
            sequence_indices = padding + sequence_indices

        # Convert to numpy array [1, sequence_length]
        sequence = np.array([sequence_indices], dtype=np.int32)

        return sequence

    async def predict_next(
        self,
        user_email: str,
        product_history: List[str],
        top_k: int = 10,
        use_cache: bool = True
    ) -> List[Dict[str, any]]:
        """
        Predict next products from browsing sequence.

        Args:
            user_email: User email (for caching)
            product_history: List of product IDs in browsing order (most recent last)
            top_k: Number of recommendations to return
            use_cache: Whether to use Redis cache

        Returns:
            List of recommendations: [{"product_id": str, "score": float, "reason": str}, ...]
        """
        if not self.model_loaded:
            logger.warning("Sequence model not loaded, attempting to load...")
            self.load_model()
            if not self.model_loaded:
                return []

        # Check cache
        if use_cache and self.redis_cache:
            # Create cache key from sequence (last 5 products)
            recent_products = product_history[-5:] if len(product_history) > 5 else product_history
            cache_key = f"sequence:{self.model_type}:{':'.join(recent_products)}:{top_k}"
            cached = await self.redis_cache.get(cache_key)
            if cached:
                logger.debug(f"Cache hit for sequence prediction")
                return cached

        start_time = time.time()

        # Preprocess sequence
        sequence = self._preprocess_sequence(product_history)
        if sequence is None:
            logger.warning("Failed to preprocess sequence")
            return []

        # Predict next products
        predictions = self.model.predict(sequence, verbose=0)  # Shape: [1, num_products]
        predictions = predictions[0]  # Shape: [num_products]

        # Get top-K predictions
        top_k_actual = min(top_k, len(predictions))
        top_k_indices = np.argsort(predictions)[-top_k_actual:][::-1]  # Descending order
        top_k_scores = predictions[top_k_indices]

        # Build recommendations
        recommendations = []
        for idx, score in zip(top_k_indices, top_k_scores):
            if idx not in self.idx_to_product:
                continue

            product_id = self.idx_to_product[idx]
            recommendations.append({
                "product_id": product_id,
                "score": float(score),
                "reason": f"{self.model_type.upper()} sequence prediction (v{self.model_version})"
            })

        latency_ms = (time.time() - start_time) * 1000
        logger.info(f"Generated {len(recommendations)} sequence recommendations in {latency_ms:.1f}ms")

        # Cache results
        if use_cache and self.redis_cache:
            recent_products = product_history[-5:] if len(product_history) > 5 else product_history
            cache_key = f"sequence:{self.model_type}:{':'.join(recent_products)}:{top_k}"
            await self.redis_cache.set(
                cache_key,
                recommendations,
                ttl=settings.redis_cache_ttl
            )

        return recommendations

    def get_product_embedding(self, product_id: str) -> Optional[np.ndarray]:
        """
        Get embedding vector for a specific product.

        Args:
            product_id: Product ID

        Returns:
            Embedding vector or None if not found
        """
        if not self.model_loaded or product_id not in self.product_to_idx:
            return None

        product_idx = self.product_to_idx[product_id]
        embedding_layer = self.model.get_layer('product_embedding')
        return embedding_layer.get_weights()[0][product_idx]

    def get_stats(self) -> Dict[str, any]:
        """Get predictor statistics."""
        return {
            "model_loaded": self.model_loaded,
            "model_type": self.model_type,
            "model_version": self.model_version,
            "num_products": len(self.product_to_idx),
            "sequence_length": self.sequence_length,
            "cache_enabled": self.redis_cache is not None
        }


# Global predictor instances (singletons)
lstm_predictor = SequencePredictor(model_type="lstm")
gru_predictor = SequencePredictor(model_type="gru")
