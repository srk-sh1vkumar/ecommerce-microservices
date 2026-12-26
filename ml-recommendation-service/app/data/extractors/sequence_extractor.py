"""
Sequence Data Extractor for LSTM/GRU Training.

Extracts product sequences from user browsing history:
- Creates training sequences (sliding window approach)
- Input: sequence of N products
- Target: next product (N+1)
- Handles variable-length sequences with padding
"""

from motor.motor_asyncio import AsyncIOMotorDatabase
import numpy as np
from typing import Tuple, Dict, List
from datetime import datetime, timedelta
import logging
from collections import defaultdict
import pickle

logger = logging.getLogger(__name__)


class SequenceExtractor:
    """
    Extract product sequences from user behavior for sequence model training.

    Data format:
    - Source: MongoDB `user_behaviors` collection
    - Creates sequences: [prod1, prod2, prod3, ..., prodN] → next_product
    - Sliding window: from each user session, extract multiple sequences
    - Padding: shorter sequences padded with 0
    """

    def __init__(self, db: AsyncIOMotorDatabase, sequence_length: int = 20):
        """
        Initialize extractor.

        Args:
            db: MongoDB database instance
            sequence_length: Length of input sequences (default: 20)
        """
        self.db = db
        self.sequence_length = sequence_length
        self.product_to_idx: Dict[str, int] = {}
        self.idx_to_product: Dict[int, str] = {}

    async def extract_training_data(
        self,
        days: int = 90,
        min_sequence_length: int = 3,
        validation_split: float = 0.2,
        random_seed: int = 42
    ) -> Tuple[
        Tuple[np.ndarray, np.ndarray],  # Train data
        Tuple[np.ndarray, np.ndarray],  # Validation data
        Dict[str, any]  # Mappings and metadata
    ]:
        """
        Extract and prepare sequence training/validation data.

        Args:
            days: Number of days of history to use (default: 90)
            min_sequence_length: Minimum sequence length to include (default: 3)
            validation_split: Fraction of data for validation (default: 0.2)
            random_seed: Random seed for reproducibility

        Returns:
            Tuple of (train_data, validation_data, mappings)
        """
        np.random.seed(random_seed)

        logger.info(f"Extracting sequence data: last {days} days, min_len={min_sequence_length}")

        # Calculate cutoff date
        cutoff_date = datetime.utcnow() - timedelta(days=days)

        # Query user behaviors (ordered by timestamp)
        cursor = self.db.user_behaviors.find({
            "timestamp": {"$gte": cutoff_date},
            "action": {"$in": ["VIEW", "ADD_TO_CART", "PURCHASE"]}
        }).sort("timestamp", 1)

        # Group by user to build sequences
        user_sequences: Dict[str, List[Tuple[datetime, str]]] = defaultdict(list)

        async for behavior in cursor:
            user_email = behavior.get("userEmail")
            product_id = behavior.get("productId")
            timestamp = behavior.get("timestamp")

            if not user_email or not product_id:
                continue

            user_sequences[user_email].append((timestamp, product_id))

        logger.info(f"Found {len(user_sequences)} users with browsing history")

        # Build product vocabulary
        all_products = set()
        for sequences in user_sequences.values():
            all_products.update(prod_id for _, prod_id in sequences)

        # Create ID mappings (reserve index 0 for padding)
        sorted_products = sorted(all_products)
        self.product_to_idx = {product: idx + 1 for idx, product in enumerate(sorted_products)}
        self.idx_to_product = {idx: product for product, idx in self.product_to_idx.items()}
        self.idx_to_product[0] = "<PAD>"  # Padding token

        logger.info(f"Created vocabulary: {len(self.product_to_idx)} products")

        # Extract sequences with sliding window
        sequences_list = []
        next_products_list = []

        for user_email, user_history in user_sequences.items():
            if len(user_history) < min_sequence_length:
                continue

            # Extract product IDs (sorted by timestamp)
            product_ids = [prod_id for _, prod_id in user_history]

            # Sliding window to create multiple training samples
            for i in range(len(product_ids) - 1):
                # Input sequence: products up to position i
                input_sequence = product_ids[max(0, i - self.sequence_length + 1):i + 1]

                # Target: next product
                next_product = product_ids[i + 1]

                # Convert to indices
                input_indices = [self.product_to_idx[pid] for pid in input_sequence]
                next_product_idx = self.product_to_idx[next_product]

                # Pad sequence if needed (pad at beginning)
                if len(input_indices) < self.sequence_length:
                    padding = [0] * (self.sequence_length - len(input_indices))
                    input_indices = padding + input_indices

                sequences_list.append(input_indices)
                next_products_list.append(next_product_idx)

        logger.info(f"Generated {len(sequences_list)} training sequences")

        # Convert to numpy arrays
        all_sequences = np.array(sequences_list, dtype=np.int32)
        all_next_products = np.array(next_products_list, dtype=np.int32)

        # Shuffle data
        indices = np.random.permutation(len(all_sequences))
        all_sequences = all_sequences[indices]
        all_next_products = all_next_products[indices]

        # Split train/validation
        num_validation = int(len(all_sequences) * validation_split)
        val_sequences = all_sequences[:num_validation]
        val_next_products = all_next_products[:num_validation]
        train_sequences = all_sequences[num_validation:]
        train_next_products = all_next_products[num_validation:]

        logger.info(f"Split: {len(train_sequences)} train, {len(val_sequences)} validation")

        # Prepare train and validation tuples
        train_data = (train_sequences, train_next_products)
        validation_data = (val_sequences, val_next_products)

        # Prepare mappings and metadata
        mappings = {
            "product_to_idx": self.product_to_idx,
            "idx_to_product": self.idx_to_product,
            "sequence_length": self.sequence_length,
            "metadata": {
                "num_products": len(self.product_to_idx),
                "num_sequences": len(sequences_list),
                "num_users": len(user_sequences),
                "sequence_length": self.sequence_length,
                "days": days,
                "min_sequence_length": min_sequence_length,
                "created_at": datetime.utcnow().isoformat()
            }
        }

        logger.info("Sequence data extraction complete")
        return train_data, validation_data, mappings

    def save_mappings(self, filepath: str):
        """Save ID mappings to disk."""
        mappings = {
            "product_to_idx": self.product_to_idx,
            "idx_to_product": self.idx_to_product,
            "sequence_length": self.sequence_length
        }

        with open(filepath, 'wb') as f:
            pickle.dump(mappings, f)

        logger.info(f"Saved sequence mappings to {filepath}")

    def load_mappings(self, filepath: str):
        """Load ID mappings from disk."""
        with open(filepath, 'rb') as f:
            mappings = pickle.load(f)

        self.product_to_idx = mappings['product_to_idx']
        self.idx_to_product = mappings['idx_to_product']
        self.sequence_length = mappings['sequence_length']

        logger.info(f"Loaded sequence mappings from {filepath}")
