"""
NCF Training Pipeline.

End-to-end pipeline for training Neural Collaborative Filtering model:
1. Extract training data from MongoDB
2. Train NCF model
3. Evaluate performance
4. Save model and mappings
5. Generate training report

Usage:
    python -m training.pipelines.ncf_pipeline --days 90 --epochs 10
"""

import asyncio
import argparse
import logging
from pathlib import Path
from datetime import datetime
import json

from motor.motor_asyncio import AsyncIOMotorClient

from app.config import settings
from app.models.ncf.model import NCFModel
from app.data.extractors.behavior_extractor import BehaviorExtractor

logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)


async def train_ncf_model(
    days: int = 90,
    epochs: int = 10,
    batch_size: int = 256,
    embedding_dim: int = 128,
    negative_ratio: int = 4,
    learning_rate: float = 0.001,
    validation_split: float = 0.2,
    output_dir: str = None
):
    """
    Complete NCF training pipeline.

    Args:
        days: Number of days of user behavior data to use
        epochs: Number of training epochs
        batch_size: Training batch size
        embedding_dim: Embedding dimension
        negative_ratio: Number of negative samples per positive
        learning_rate: Learning rate for optimizer
        validation_split: Fraction of data for validation
        output_dir: Directory to save model (default: settings.model_path/ncf)
    """
    logger.info("=" * 80)
    logger.info("NCF Training Pipeline Starting")
    logger.info("=" * 80)
    logger.info(f"Configuration:")
    logger.info(f"  Data window: {days} days")
    logger.info(f"  Epochs: {epochs}")
    logger.info(f"  Batch size: {batch_size}")
    logger.info(f"  Embedding dim: {embedding_dim}")
    logger.info(f"  Negative ratio: {negative_ratio}")
    logger.info(f"  Learning rate: {learning_rate}")
    logger.info(f"  Validation split: {validation_split}")
    logger.info("")

    # Setup output directory
    if output_dir is None:
        output_dir = f"{settings.model_path}/ncf"
    output_path = Path(output_dir)
    output_path.mkdir(parents=True, exist_ok=True)
    logger.info(f"Output directory: {output_path}")

    # Connect to MongoDB
    logger.info(f"Connecting to MongoDB database: {settings.mongodb_database}")
    client = AsyncIOMotorClient(settings.mongodb_uri)
    db = client[settings.mongodb_database]

    try:
        # Step 1: Extract training data
        logger.info("\n" + "=" * 80)
        logger.info("Step 1: Extracting Training Data")
        logger.info("=" * 80)

        extractor = BehaviorExtractor(db)
        train_data, val_data, mappings = await extractor.extract_training_data(
            days=days,
            negative_ratio=negative_ratio,
            validation_split=validation_split
        )

        user_train, product_train, labels_train = train_data
        user_val, product_val, labels_val = val_data

        logger.info(f"\nData extraction complete:")
        logger.info(f"  Users: {mappings['metadata']['num_users']}")
        logger.info(f"  Products: {mappings['metadata']['num_products']}")
        logger.info(f"  Train samples: {len(user_train)}")
        logger.info(f"  Validation samples: {len(user_val)}")
        logger.info(f"  Positive samples: {mappings['metadata']['num_positive_samples']}")
        logger.info(f"  Negative samples: {mappings['metadata']['num_negative_samples']}")

        # Step 2: Build NCF model
        logger.info("\n" + "=" * 80)
        logger.info("Step 2: Building NCF Model")
        logger.info("=" * 80)

        ncf_model = NCFModel(
            num_users=mappings['metadata']['num_users'],
            num_products=mappings['metadata']['num_products'],
            embedding_dim=embedding_dim,
            mlp_layers=(256, 128, 64),
            dropout_rate=0.2
        )

        logger.info("Model architecture:")
        ncf_model.summary()

        # Compile model
        ncf_model.compile_model(learning_rate=learning_rate)

        # Step 3: Train model
        logger.info("\n" + "=" * 80)
        logger.info("Step 3: Training NCF Model")
        logger.info("=" * 80)

        from tensorflow.keras.callbacks import TensorBoard, ModelCheckpoint

        callbacks = [
            ModelCheckpoint(
                filepath=str(output_path / "best_model.h5"),
                monitor='val_auc',
                mode='max',
                save_best_only=True,
                verbose=1
            ),
            TensorBoard(
                log_dir=str(output_path / "tensorboard_logs"),
                histogram_freq=1
            )
        ]

        history = ncf_model.train(
            train_data=(user_train, product_train, labels_train),
            validation_data=(user_val, product_val, labels_val),
            epochs=epochs,
            batch_size=batch_size,
            callbacks=callbacks
        )

        # Step 4: Evaluate model
        logger.info("\n" + "=" * 80)
        logger.info("Step 4: Evaluating Model")
        logger.info("=" * 80)

        final_metrics = history.history
        best_epoch = len(final_metrics['loss'])

        logger.info(f"\nTraining Results (Epoch {best_epoch}):")
        logger.info(f"  Train Loss: {final_metrics['loss'][-1]:.4f}")
        logger.info(f"  Train Accuracy: {final_metrics['accuracy'][-1]:.4f}")
        logger.info(f"  Train AUC: {final_metrics['auc'][-1]:.4f}")

        if 'val_loss' in final_metrics:
            logger.info(f"  Val Loss: {final_metrics['val_loss'][-1]:.4f}")
            logger.info(f"  Val Accuracy: {final_metrics['val_accuracy'][-1]:.4f}")
            logger.info(f"  Val AUC: {final_metrics['val_auc'][-1]:.4f}")

        # Step 5: Save model and mappings
        logger.info("\n" + "=" * 80)
        logger.info("Step 5: Saving Model and Mappings")
        logger.info("=" * 80)

        # Save final model
        model_file = output_path / "model.h5"
        ncf_model.save(str(model_file))
        logger.info(f"✅ Model saved: {model_file}")

        # Save ID mappings
        mappings_file = output_path / "mappings.pkl"
        extractor.save_mappings(str(mappings_file))
        logger.info(f"✅ Mappings saved: {mappings_file}")

        # Save training metadata
        metadata = {
            "model_type": "NCF",
            "version": "1.0",
            "training_config": {
                "days": days,
                "epochs": epochs,
                "batch_size": batch_size,
                "embedding_dim": embedding_dim,
                "negative_ratio": negative_ratio,
                "learning_rate": learning_rate,
                "validation_split": validation_split
            },
            "data_stats": {
                "num_users": mappings['metadata']['num_users'],
                "num_products": mappings['metadata']['num_products'],
                "train_samples": len(user_train),
                "validation_samples": len(user_val),
                "positive_samples": mappings['metadata']['num_positive_samples'],
                "negative_samples": mappings['metadata']['num_negative_samples']
            },
            "final_metrics": {
                "train_loss": float(final_metrics['loss'][-1]),
                "train_accuracy": float(final_metrics['accuracy'][-1]),
                "train_auc": float(final_metrics['auc'][-1]),
                "val_loss": float(final_metrics.get('val_loss', [0])[-1]),
                "val_accuracy": float(final_metrics.get('val_accuracy', [0])[-1]),
                "val_auc": float(final_metrics.get('val_auc', [0])[-1])
            },
            "trained_at": datetime.utcnow().isoformat()
        }

        metadata_file = output_path / "metadata.json"
        with open(metadata_file, 'w') as f:
            json.dump(metadata, f, indent=2)
        logger.info(f"✅ Metadata saved: {metadata_file}")

        # Step 6: Generate training report
        logger.info("\n" + "=" * 80)
        logger.info("Training Complete - Summary")
        logger.info("=" * 80)
        logger.info(f"✅ NCF model trained successfully")
        logger.info(f"✅ Best validation AUC: {metadata['final_metrics']['val_auc']:.4f}")
        logger.info(f"✅ Model files saved to: {output_path}")
        logger.info("")
        logger.info("Next steps:")
        logger.info("  1. Start the ML service: uvicorn app.main:app --reload")
        logger.info("  2. Test the endpoint: POST /api/v1/ncf/predict")
        logger.info("  3. Monitor predictions in production")
        logger.info("")

    except Exception as e:
        logger.error(f"❌ Training pipeline failed: {e}", exc_info=True)
        raise

    finally:
        # Cleanup
        client.close()
        logger.info("MongoDB connection closed")


def main():
    """Command-line interface for NCF training."""
    parser = argparse.ArgumentParser(
        description="Train NCF (Neural Collaborative Filtering) model",
        formatter_class=argparse.ArgumentDefaultsHelpFormatter
    )

    parser.add_argument(
        "--days",
        type=int,
        default=90,
        help="Number of days of user behavior data to use"
    )
    parser.add_argument(
        "--epochs",
        type=int,
        default=10,
        help="Number of training epochs"
    )
    parser.add_argument(
        "--batch-size",
        type=int,
        default=256,
        help="Training batch size"
    )
    parser.add_argument(
        "--embedding-dim",
        type=int,
        default=128,
        help="Embedding dimension"
    )
    parser.add_argument(
        "--negative-ratio",
        type=int,
        default=4,
        help="Number of negative samples per positive"
    )
    parser.add_argument(
        "--learning-rate",
        type=float,
        default=0.001,
        help="Learning rate"
    )
    parser.add_argument(
        "--validation-split",
        type=float,
        default=0.2,
        help="Validation split (0.0-1.0)"
    )
    parser.add_argument(
        "--output-dir",
        type=str,
        default=None,
        help="Output directory for model files"
    )

    args = parser.parse_args()

    # Run training pipeline
    asyncio.run(train_ncf_model(
        days=args.days,
        epochs=args.epochs,
        batch_size=args.batch_size,
        embedding_dim=args.embedding_dim,
        negative_ratio=args.negative_ratio,
        learning_rate=args.learning_rate,
        validation_split=args.validation_split,
        output_dir=args.output_dir
    ))


if __name__ == "__main__":
    main()
