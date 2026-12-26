"""
Customer Segmentation Training Pipeline.

Trains K-Means clustering model on customer behavioral features.

Usage:
    python -m training.pipelines.segmentation_pipeline --n-clusters 5 --min-orders 3
"""

import asyncio
import argparse
import logging
from pathlib import Path
from datetime import datetime
import json

from motor.motor_asyncio import AsyncIOMotorClient
import numpy as np
from tqdm import tqdm

from app.config import settings
from app.models.segmentation.kmeans import CustomerSegmentation
from app.data.transformers.user_features import UserFeatureExtractor

logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)


async def train_segmentation_model(
    n_clusters: int = 5,
    min_orders: int = 3,
    limit: Optional[int] = None
):
    """
    Train customer segmentation model.

    Args:
        n_clusters: Number of customer segments to create
        min_orders: Minimum number of orders for user to be included
        limit: Maximum number of users to train on (None = all)
    """
    logger.info("=" * 80)
    logger.info("Customer Segmentation Training Pipeline")
    logger.info("=" * 80)
    logger.info(f"Configuration:")
    logger.info(f"  Number of clusters: {n_clusters}")
    logger.info(f"  Minimum orders: {min_orders}")
    logger.info(f"  User limit: {limit if limit else 'All users'}")
    logger.info("")

    # Connect to MongoDB
    logger.info(f"Connecting to MongoDB database: {settings.mongodb_database}")
    client = AsyncIOMotorClient(settings.mongodb_uri)
    db = client[settings.mongodb_database]

    try:
        # Get active users (users with at least min_orders)
        logger.info("\n" + "=" * 80)
        logger.info("Step 1: Fetching Active Users")
        logger.info("=" * 80)

        pipeline = [
            {
                "$group": {
                    "_id": "$userEmail",
                    "order_count": {"$sum": 1}
                }
            },
            {
                "$match": {
                    "order_count": {"$gte": min_orders}
                }
            }
        ]

        if limit:
            pipeline.append({"$limit": limit})

        users_cursor = db.orders.aggregate(pipeline)
        users = [doc["_id"] async for doc in users_cursor]

        if not users:
            logger.error("No users found matching criteria!")
            return

        logger.info(f"Found {len(users)} active users")

        # Extract features for all users
        logger.info("\n" + "=" * 80)
        logger.info("Step 2: Extracting User Features")
        logger.info("=" * 80)

        extractor = UserFeatureExtractor(db)
        all_features = []
        user_emails = []

        pbar = tqdm(total=len(users), desc="Extracting features")

        for user_email in users:
            try:
                features = await extractor.extract_features(user_email)

                # Convert to array
                feature_array = extractor.features_to_array(features)
                all_features.append(feature_array)
                user_emails.append(user_email)

            except Exception as e:
                logger.warning(f"Failed to extract features for {user_email}: {e}")

            pbar.update(1)

        pbar.close()

        if not all_features:
            logger.error("No features extracted!")
            return

        # Convert to numpy array
        X = np.array(all_features)
        logger.info(f"Feature matrix shape: {X.shape}")
        logger.info(f"Features: {extractor.feature_names}")

        # Train segmentation model
        logger.info("\n" + "=" * 80)
        logger.info("Step 3: Training K-Means Model")
        logger.info("=" * 80)

        model = CustomerSegmentation(n_clusters=n_clusters)
        model.fit(X, user_emails)

        # Analyze results
        logger.info("\n" + "=" * 80)
        logger.info("Step 4: Analyzing Segments")
        logger.info("=" * 80)

        segments = model.get_all_segments()
        for segment in segments:
            logger.info(f"\n{segment['segment_label']} (Segment {segment['segment_id']}):")
            chars = segment['characteristics']
            logger.info(f"  Average Order Value: ${chars.get('average_order_value', 0):.2f}")
            logger.info(f"  Purchase Frequency: {chars.get('purchase_frequency', 0):.2f} orders/month")
            logger.info(f"  Days Since Last Purchase: {chars.get('days_since_last_purchase', 0):.0f}")
            logger.info(f"  Cart Abandonment Rate: {chars.get('cart_abandonment_rate', 0):.1%}")

        # Get segment distribution
        predictions = model.predict(X)
        segment_counts = np.bincount(predictions, minlength=n_clusters)

        logger.info("\nSegment Distribution:")
        for i, count in enumerate(segment_counts):
            label = model.segment_labels.get(i, f"Segment {i}")
            percentage = (count / len(predictions)) * 100
            logger.info(f"  {label}: {count} users ({percentage:.1f}%)")

        # Save model
        logger.info("\n" + "=" * 80)
        logger.info("Step 5: Saving Model")
        logger.info("=" * 80)

        model_path = Path(settings.model_path) / "segmentation" / "kmeans.pkl"
        model.save(str(model_path))
        logger.info(f"Model saved to: {model_path}")

        # Save metadata
        metadata = {
            "pipeline": "customer_segmentation",
            "n_clusters": n_clusters,
            "n_users": len(users),
            "n_features": X.shape[1],
            "min_orders": min_orders,
            "segment_distribution": {
                model.segment_labels.get(i, f"Segment {i}"): int(count)
                for i, count in enumerate(segment_counts)
            },
            "feature_names": extractor.feature_names,
            "trained_at": datetime.utcnow().isoformat()
        }

        metadata_path = Path(settings.model_path) / "segmentation" / "metadata.json"
        metadata_path.parent.mkdir(parents=True, exist_ok=True)
        with open(metadata_path, 'w') as f:
            json.dump(metadata, f, indent=2)

        logger.info(f"Metadata saved to: {metadata_path}")

        # Summary
        logger.info("\n" + "=" * 80)
        logger.info("Training Complete - Summary")
        logger.info("=" * 80)
        logger.info(f"✅ Users trained: {len(users)}")
        logger.info(f"✅ Segments created: {n_clusters}")
        logger.info(f"✅ Model saved: {model_path}")
        logger.info("")
        logger.info("Next steps:")
        logger.info("  1. Start the ML service: uvicorn app.main:app --reload")
        logger.info("  2. Test segmentation: POST /api/v1/segmentation/predict")
        logger.info("  3. View all segments: GET /api/v1/segmentation/segments")
        logger.info("")

    except Exception as e:
        logger.error(f"❌ Training failed: {e}", exc_info=True)
        raise

    finally:
        # Cleanup
        client.close()
        logger.info("MongoDB connection closed")


def main():
    """Command-line interface for segmentation training."""
    parser = argparse.ArgumentParser(
        description="Train customer segmentation model",
        formatter_class=argparse.ArgumentDefaultsHelpFormatter
    )

    parser.add_argument(
        "--n-clusters",
        type=int,
        default=5,
        help="Number of customer segments to create"
    )
    parser.add_argument(
        "--min-orders",
        type=int,
        default=3,
        help="Minimum number of orders for user to be included in training"
    )
    parser.add_argument(
        "--limit",
        type=int,
        default=None,
        help="Maximum number of users to train on (None = all)"
    )

    args = parser.parse_args()

    # Run training
    asyncio.run(train_segmentation_model(
        n_clusters=args.n_clusters,
        min_orders=args.min_orders,
        limit=args.limit
    ))


if __name__ == "__main__":
    main()
