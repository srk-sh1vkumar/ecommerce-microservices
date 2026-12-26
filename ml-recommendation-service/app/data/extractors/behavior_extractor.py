"""
User Behavior Data Extractor for NCF Training.

Extracts training data from MongoDB user_behaviors collection:
- Positive interactions: VIEW, ADD_TO_CART, PURCHASE
- Negative sampling: random non-interacted products
- Time-based filtering (last N days)
- Train/validation split
"""

from motor.motor_asyncio import AsyncIOMotorDatabase
import numpy as np
from typing import Tuple, Dict, List, Set
from datetime import datetime, timedelta
import logging
from collections import defaultdict
import pickle

logger = logging.getLogger(__name__)


class BehaviorExtractor:
    """
    Extract and prepare user-product interaction data for NCF training.

    Data format:
    - Source: MongoDB `user_behaviors` collection
    - Positive samples: USER_EMAIL + PRODUCT_ID where action in [VIEW, ADD_TO_CART, PURCHASE]
    - Negative samples: Random non-interacted products (4 negatives per 1 positive)
    - Output: (user_indices, product_indices, labels, mappings)
    """

    def __init__(self, db: AsyncIOMotorDatabase):
        """
        Initialize extractor.

        Args:
            db: MongoDB database instance
        """
        self.db = db
        self.user_to_idx: Dict[str, int] = {}
        self.idx_to_user: Dict[int, str] = {}
        self.product_to_idx: Dict[str, int] = {}
        self.idx_to_product: Dict[int, str] = {}

    async def extract_training_data(
        self,
        days: int = 90,
        negative_ratio: int = 4,
        min_user_interactions: int = 3,
        validation_split: float = 0.2,
        random_seed: int = 42
    ) -> Tuple[
        Tuple[np.ndarray, np.ndarray, np.ndarray],  # Train data
        Tuple[np.ndarray, np.ndarray, np.ndarray],  # Validation data
        Dict[str, any]  # Mappings and metadata
    ]:
        """
        Extract and prepare training/validation data from user behaviors.

        Args:
            days: Number of days of history to use (default: 90)
            negative_ratio: Number of negative samples per positive (default: 4)
            min_user_interactions: Minimum interactions per user (default: 3)
            validation_split: Fraction of data for validation (default: 0.2)
            random_seed: Random seed for reproducibility

        Returns:
            Tuple of (train_data, validation_data, mappings)
        """
        np.random.seed(random_seed)

        logger.info(f"Extracting training data: last {days} days, neg_ratio={negative_ratio}")

        # Calculate cutoff date
        cutoff_date = datetime.utcnow() - timedelta(days=days)

        # Query user behaviors
        cursor = self.db.user_behaviors.find({
            "timestamp": {"$gte": cutoff_date},
            "action": {"$in": ["VIEW", "ADD_TO_CART", "PURCHASE"]}
        })

        # Collect positive interactions
        user_product_pairs: Set[Tuple[str, str]] = set()
        user_interactions: Dict[str, List[str]] = defaultdict(list)

        async for behavior in cursor:
            user_email = behavior.get("userEmail")
            product_id = behavior.get("productId")

            if not user_email or not product_id:
                continue

            user_product_pairs.add((user_email, product_id))
            user_interactions[user_email].append(product_id)

        logger.info(f"Found {len(user_product_pairs)} positive user-product interactions")

        # Filter users with minimum interactions
        filtered_users = {
            user: products
            for user, products in user_interactions.items()
            if len(products) >= min_user_interactions
        }

        logger.info(f"Filtered to {len(filtered_users)} users with >= {min_user_interactions} interactions")

        # Create ID mappings
        all_users = sorted(filtered_users.keys())
        all_products = sorted(set(
            product for products in filtered_users.values() for product in products
        ))

        self.user_to_idx = {user: idx for idx, user in enumerate(all_users)}
        self.idx_to_user = {idx: user for user, idx in self.user_to_idx.items()}
        self.product_to_idx = {product: idx for idx, product in enumerate(all_products)}
        self.idx_to_product = {idx: product for product, idx in self.product_to_idx.items()}

        logger.info(f"Created mappings: {len(self.user_to_idx)} users, {len(self.product_to_idx)} products")

        # Generate positive samples
        positive_samples = [
            (self.user_to_idx[user], self.product_to_idx[product], 1.0)
            for user, product in user_product_pairs
            if user in self.user_to_idx and product in self.product_to_idx
        ]

        logger.info(f"Generated {len(positive_samples)} positive samples")

        # Generate negative samples
        negative_samples = self._generate_negative_samples(
            filtered_users,
            negative_ratio
        )

        logger.info(f"Generated {len(negative_samples)} negative samples")

        # Combine and shuffle
        all_samples = positive_samples + negative_samples
        np.random.shuffle(all_samples)

        # Split train/validation
        num_validation = int(len(all_samples) * validation_split)
        validation_samples = all_samples[:num_validation]
        train_samples = all_samples[num_validation:]

        logger.info(f"Split: {len(train_samples)} train, {len(validation_samples)} validation")

        # Convert to numpy arrays
        train_data = self._samples_to_arrays(train_samples)
        validation_data = self._samples_to_arrays(validation_samples)

        # Prepare mappings and metadata
        mappings = {
            "user_to_idx": self.user_to_idx,
            "idx_to_user": self.idx_to_user,
            "product_to_idx": self.product_to_idx,
            "idx_to_product": self.idx_to_product,
            "metadata": {
                "num_users": len(self.user_to_idx),
                "num_products": len(self.product_to_idx),
                "num_positive_samples": len(positive_samples),
                "num_negative_samples": len(negative_samples),
                "negative_ratio": negative_ratio,
                "days": days,
                "created_at": datetime.utcnow().isoformat()
            }
        }

        logger.info("Training data extraction complete")
        return train_data, validation_data, mappings

    def _generate_negative_samples(
        self,
        user_interactions: Dict[str, List[str]],
        negative_ratio: int
    ) -> List[Tuple[int, int, float]]:
        """
        Generate negative samples by random sampling.

        For each user, sample products they haven't interacted with.

        Args:
            user_interactions: Dict of user -> list of interacted products
            negative_ratio: Number of negative samples per user

        Returns:
            List of (user_idx, product_idx, label=0.0) tuples
        """
        negative_samples = []
        all_product_indices = set(range(len(self.product_to_idx)))

        for user_email, interacted_products in user_interactions.items():
            if user_email not in self.user_to_idx:
                continue

            user_idx = self.user_to_idx[user_email]

            # Get indices of interacted products
            interacted_indices = {
                self.product_to_idx[product]
                for product in interacted_products
                if product in self.product_to_idx
            }

            # Candidate negative products
            negative_candidates = list(all_product_indices - interacted_indices)

            if not negative_candidates:
                continue

            # Sample negative products
            num_negatives = min(
                negative_ratio * len(interacted_indices),
                len(negative_candidates)
            )
            sampled_products = np.random.choice(
                negative_candidates,
                size=num_negatives,
                replace=False
            )

            # Add negative samples
            for product_idx in sampled_products:
                negative_samples.append((user_idx, product_idx, 0.0))

        return negative_samples

    def _samples_to_arrays(
        self,
        samples: List[Tuple[int, int, float]]
    ) -> Tuple[np.ndarray, np.ndarray, np.ndarray]:
        """
        Convert list of samples to numpy arrays.

        Args:
            samples: List of (user_idx, product_idx, label) tuples

        Returns:
            Tuple of (user_indices, product_indices, labels)
        """
        user_indices = np.array([s[0] for s in samples], dtype=np.int32)
        product_indices = np.array([s[1] for s in samples], dtype=np.int32)
        labels = np.array([s[2] for s in samples], dtype=np.float32)

        return user_indices, product_indices, labels

    async def get_user_history(
        self,
        user_email: str,
        days: int = 90,
        limit: int = 100
    ) -> List[str]:
        """
        Get recent product interactions for a user.

        Args:
            user_email: User email address
            days: Number of days of history
            limit: Maximum number of products to return

        Returns:
            List of product IDs (most recent first)
        """
        cutoff_date = datetime.utcnow() - timedelta(days=days)

        cursor = self.db.user_behaviors.find({
            "userEmail": user_email,
            "timestamp": {"$gte": cutoff_date},
            "action": {"$in": ["VIEW", "ADD_TO_CART", "PURCHASE"]}
        }).sort("timestamp", -1).limit(limit)

        product_ids = []
        async for behavior in cursor:
            if product_id := behavior.get("productId"):
                if product_id not in product_ids:  # Deduplicate
                    product_ids.append(product_id)

        return product_ids

    def save_mappings(self, filepath: str):
        """Save ID mappings to disk."""
        mappings = {
            "user_to_idx": self.user_to_idx,
            "idx_to_user": self.idx_to_user,
            "product_to_idx": self.product_to_idx,
            "idx_to_product": self.idx_to_product
        }

        with open(filepath, 'wb') as f:
            pickle.dump(mappings, f)

        logger.info(f"Saved mappings to {filepath}")

    def load_mappings(self, filepath: str):
        """Load ID mappings from disk."""
        with open(filepath, 'rb') as f:
            mappings = pickle.load(f)

        self.user_to_idx = mappings['user_to_idx']
        self.idx_to_user = mappings['idx_to_user']
        self.product_to_idx = mappings['product_to_idx']
        self.idx_to_product = mappings['idx_to_product']

        logger.info(f"Loaded mappings from {filepath}")
