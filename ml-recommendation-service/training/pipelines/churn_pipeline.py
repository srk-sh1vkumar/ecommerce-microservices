"""
Customer Churn Prediction Training Pipeline.

Trains XGBoost model to predict customer churn.

Usage:
    python -m training.pipelines.churn_pipeline --churn-days 90 --min-orders 3
"""

import asyncio
import argparse
import logging
from pathlib import Path
from datetime import datetime, timedelta
import json

from motor.motor_asyncio import AsyncIOMotorClient
import numpy as np
from tqdm import tqdm
from sklearn.model_selection import train_test_split
from sklearn.metrics import classification_report, roc_auc_score, confusion_matrix

from app.config import settings
from app.models.churn.model import ChurnPredictor
from app.data.transformers.user_features import UserFeatureExtractor

logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)


async def train_churn_model(
    churn_threshold_days: int = 90,
    min_orders: int = 3,
    test_size: float = 0.2,
    limit: Optional[int] = None
):
    """
    Train customer churn prediction model.

    Args:
        churn_threshold_days: Days without purchase = churned
        min_orders: Minimum number of orders for user to be included
        test_size: Fraction of data for testing (0.2 = 20%)
        limit: Maximum number of users to train on (None = all)
    """
    logger.info("=" * 80)
    logger.info("Customer Churn Prediction Training Pipeline")
    logger.info("=" * 80)
    logger.info(f"Configuration:")
    logger.info(f"  Churn threshold: {churn_threshold_days} days")
    logger.info(f"  Minimum orders: {min_orders}")
    logger.info(f"  Test size: {test_size:.0%}")
    logger.info(f"  User limit: {limit if limit else 'All users'}")
    logger.info("")

    # Connect to MongoDB
    logger.info(f"Connecting to MongoDB database: {settings.mongodb_database}")
    client = AsyncIOMotorClient(settings.mongodb_uri)
    db = client[settings.mongodb_database]

    try:
        # Get users with purchase history
        logger.info("\n" + "=" * 80)
        logger.info("Step 1: Fetching Users")
        logger.info("=" * 80)

        pipeline = [
            {
                "$group": {
                    "_id": "$userEmail",
                    "order_count": {"$sum": 1},
                    "last_order_date": {"$max": "$createdAt"}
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
        user_data = [doc async for doc in users_cursor]

        if not user_data:
            logger.error("No users found matching criteria!")
            return

        logger.info(f"Found {len(user_data)} users")

        # Extract features and labels
        logger.info("\n" + "=" * 80)
        logger.info("Step 2: Extracting Features and Labels")
        logger.info("=" * 80)

        extractor = UserFeatureExtractor(db)
        all_features = []
        all_labels = []
        user_emails = []

        reference_date = datetime.utcnow()
        churn_cutoff = reference_date - timedelta(days=churn_threshold_days)

        pbar = tqdm(total=len(user_data), desc="Extracting features")

        churned_count = 0
        active_count = 0

        for user_doc in user_data:
            user_email = user_doc["_id"]
            last_order_date = user_doc["last_order_date"]

            try:
                # Extract features
                features = await extractor.extract_features(user_email, reference_date)
                feature_array = extractor.features_to_array(features)

                # Determine churn label
                is_churned = 1 if last_order_date < churn_cutoff else 0

                all_features.append(feature_array)
                all_labels.append(is_churned)
                user_emails.append(user_email)

                if is_churned:
                    churned_count += 1
                else:
                    active_count += 1

            except Exception as e:
                logger.warning(f"Failed to process {user_email}: {e}")

            pbar.update(1)

        pbar.close()

        if not all_features:
            logger.error("No features extracted!")
            return

        # Convert to numpy arrays
        X = np.array(all_features)
        y = np.array(all_labels)

        logger.info(f"Feature matrix shape: {X.shape}")
        logger.info(f"Churn rate: {y.mean():.1%} ({churned_count} churned, {active_count} active)")

        # Class balance check
        if y.mean() < 0.1 or y.mean() > 0.9:
            logger.warning(
                f"Class imbalance detected: {y.mean():.1%} churn rate. "
                "Consider using class weights or SMOTE."
            )

        # Split into train/test
        logger.info("\n" + "=" * 80)
        logger.info("Step 3: Splitting Train/Test Data")
        logger.info("=" * 80)

        X_train, X_test, y_train, y_test = train_test_split(
            X, y, test_size=test_size, random_state=42, stratify=y
        )

        logger.info(f"Train set: {len(X_train)} users")
        logger.info(f"Test set: {len(X_test)} users")
        logger.info(f"Train churn rate: {y_train.mean():.1%}")
        logger.info(f"Test churn rate: {y_test.mean():.1%}")

        # Train churn model
        logger.info("\n" + "=" * 80)
        logger.info("Step 4: Training XGBoost Model")
        logger.info("=" * 80)

        model = ChurnPredictor(churn_threshold_days=churn_threshold_days)
        model.fit(X_train, y_train, eval_set=(X_test, y_test))

        # Evaluate model
        logger.info("\n" + "=" * 80)
        logger.info("Step 5: Evaluating Model")
        logger.info("=" * 80)

        # Predictions on test set
        y_pred = model.predict(X_test)
        y_pred_proba = model.predict_proba(X_test)

        # Classification report
        logger.info("\nClassification Report:")
        logger.info("\n" + classification_report(
            y_test, y_pred,
            target_names=["Active", "Churned"]
        ))

        # ROC AUC
        roc_auc = roc_auc_score(y_test, y_pred_proba)
        logger.info(f"ROC AUC Score: {roc_auc:.3f}")

        # Confusion matrix
        cm = confusion_matrix(y_test, y_pred)
        logger.info("\nConfusion Matrix:")
        logger.info(f"  True Negatives (Active correctly predicted): {cm[0][0]}")
        logger.info(f"  False Positives (False churn alerts): {cm[0][1]}")
        logger.info(f"  False Negatives (Missed churners): {cm[1][0]}")
        logger.info(f"  True Positives (Churners correctly predicted): {cm[1][1]}")

        # Feature importance
        logger.info("\n" + "=" * 80)
        logger.info("Step 6: Analyzing Feature Importance")
        logger.info("=" * 80)

        importance = model.get_feature_importance()
        sorted_features = sorted(importance.items(), key=lambda x: x[1], reverse=True)

        logger.info("\nTop 10 Most Important Features:")
        for i, (feature, score) in enumerate(sorted_features[:10], 1):
            logger.info(f"  {i}. {feature}: {score:.3f}")

        # Save model
        logger.info("\n" + "=" * 80)
        logger.info("Step 7: Saving Model")
        logger.info("=" * 80)

        model_path = Path(settings.model_path) / "churn" / "xgboost.pkl"
        model.save(str(model_path))
        logger.info(f"Model saved to: {model_path}")

        # Save metadata
        metadata = {
            "pipeline": "churn_prediction",
            "churn_threshold_days": churn_threshold_days,
            "n_users": len(user_data),
            "n_train": len(X_train),
            "n_test": len(X_test),
            "churn_rate": float(y.mean()),
            "min_orders": min_orders,
            "metrics": {
                "roc_auc": float(roc_auc),
                "test_accuracy": float((y_pred == y_test).mean()),
                "test_churn_rate": float(y_test.mean())
            },
            "feature_importance": {k: float(v) for k, v in sorted_features[:10]},
            "feature_names": extractor.feature_names,
            "trained_at": datetime.utcnow().isoformat()
        }

        metadata_path = Path(settings.model_path) / "churn" / "metadata.json"
        metadata_path.parent.mkdir(parents=True, exist_ok=True)
        with open(metadata_path, 'w') as f:
            json.dump(metadata, f, indent=2)

        logger.info(f"Metadata saved to: {metadata_path}")

        # Summary
        logger.info("\n" + "=" * 80)
        logger.info("Training Complete - Summary")
        logger.info("=" * 80)
        logger.info(f"✅ Users trained: {len(user_data)}")
        logger.info(f"✅ ROC AUC: {roc_auc:.3f}")
        logger.info(f"✅ Model saved: {model_path}")
        logger.info("")
        logger.info("Next steps:")
        logger.info("  1. Start the ML service: uvicorn app.main:app --reload")
        logger.info("  2. Test churn prediction: POST /api/v1/churn/predict")
        logger.info("  3. Find at-risk users: GET /api/v1/churn/at-risk")
        logger.info("")

    except Exception as e:
        logger.error(f"❌ Training failed: {e}", exc_info=True)
        raise

    finally:
        # Cleanup
        client.close()
        logger.info("MongoDB connection closed")


def main():
    """Command-line interface for churn training."""
    parser = argparse.ArgumentParser(
        description="Train customer churn prediction model",
        formatter_class=argparse.ArgumentDefaultsHelpFormatter
    )

    parser.add_argument(
        "--churn-days",
        type=int,
        default=90,
        help="Days without purchase to be considered churned"
    )
    parser.add_argument(
        "--min-orders",
        type=int,
        default=3,
        help="Minimum number of orders for user to be included in training"
    )
    parser.add_argument(
        "--test-size",
        type=float,
        default=0.2,
        help="Fraction of data for testing (0.0-1.0)"
    )
    parser.add_argument(
        "--limit",
        type=int,
        default=None,
        help="Maximum number of users to train on (None = all)"
    )

    args = parser.parse_args()

    # Run training
    asyncio.run(train_churn_model(
        churn_threshold_days=args.churn_days,
        min_orders=args.min_orders,
        test_size=args.test_size,
        limit=args.limit
    ))


if __name__ == "__main__":
    main()
