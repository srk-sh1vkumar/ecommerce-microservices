"""
Sequence Model (LSTM/GRU) Training Pipeline.

End-to-end pipeline for training sequence recommendation models:
1. Extract sequences from MongoDB user behaviors
2. Train LSTM or GRU model
3. Evaluate performance (Top-K accuracy)
4. Save model and mappings
5. Generate training report

Usage:
    # Train LSTM
    python -m training.pipelines.sequence_pipeline --model-type lstm --days 90 --epochs 20

    # Train GRU (faster alternative)
    python -m training.pipelines.sequence_pipeline --model-type gru --days 90 --epochs 15
"""

import asyncio
import argparse
import logging
from pathlib import Path
from datetime import datetime
import json

from motor.motor_asyncio import AsyncIOMotorClient

from app.config import settings
from app.models.sequence.lstm_model import LSTMSequenceModel
from app.models.sequence.gru_model import GRUSequenceModel
from app.data.extractors.sequence_extractor import SequenceExtractor

logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)


async def train_sequence_model(
    model_type: str = "lstm",  # "lstm" or "gru"
    days: int = 90,
    epochs: int = 20,
    batch_size: int = 128,
    embedding_dim: int = 128,
    sequence_length: int = 20,
    learning_rate: float = 0.001,
    validation_split: float = 0.2,
    output_dir: str = None
):
    """
    Complete sequence model training pipeline.

    Args:
        model_type: Model type ("lstm" or "gru")
        days: Number of days of user behavior data to use
        epochs: Number of training epochs
        batch_size: Training batch size
        embedding_dim: Embedding dimension
        sequence_length: Length of input sequences
        learning_rate: Learning rate for optimizer
        validation_split: Fraction of data for validation
        output_dir: Directory to save model
    """
    logger.info("=" * 80)
    logger.info(f"{model_type.upper()} Sequence Model Training Pipeline Starting")
    logger.info("=" * 80)
    logger.info(f"Configuration:")
    logger.info(f"  Model type: {model_type.upper()}")
    logger.info(f"  Data window: {days} days")
    logger.info(f"  Epochs: {epochs}")
    logger.info(f"  Batch size: {batch_size}")
    logger.info(f"  Embedding dim: {embedding_dim}")
    logger.info(f"  Sequence length: {sequence_length}")
    logger.info(f"  Learning rate: {learning_rate}")
    logger.info(f"  Validation split: {validation_split}")
    logger.info("")

    # Setup output directory
    if output_dir is None:
        output_dir = f"{settings.model_path}/sequence_{model_type}"
    output_path = Path(output_dir)
    output_path.mkdir(parents=True, exist_ok=True)
    logger.info(f"Output directory: {output_path}")

    # Connect to MongoDB
    logger.info(f"Connecting to MongoDB database: {settings.mongodb_database}")
    client = AsyncIOMotorClient(settings.mongodb_uri)
    db = client[settings.mongodb_database]

    try:
        # Step 1: Extract sequence data
        logger.info("\n" + "=" * 80)
        logger.info("Step 1: Extracting Sequence Data")
        logger.info("=" * 80)

        extractor = SequenceExtractor(db, sequence_length=sequence_length)
        train_data, val_data, mappings = await extractor.extract_training_data(
            days=days,
            min_sequence_length=3,
            validation_split=validation_split
        )

        sequences_train, next_products_train = train_data
        sequences_val, next_products_val = val_data

        logger.info(f"\nData extraction complete:")
        logger.info(f"  Products: {mappings['metadata']['num_products']}")
        logger.info(f"  Users: {mappings['metadata']['num_users']}")
        logger.info(f"  Total sequences: {mappings['metadata']['num_sequences']}")
        logger.info(f"  Train sequences: {len(sequences_train)}")
        logger.info(f"  Validation sequences: {len(sequences_val)}")
        logger.info(f"  Sequence length: {sequence_length}")

        # Step 2: Build model
        logger.info("\n" + "=" * 80)
        logger.info(f"Step 2: Building {model_type.upper()} Model")
        logger.info("=" * 80)

        if model_type == "lstm":
            model = LSTMSequenceModel(
                num_products=mappings['metadata']['num_products'] + 1,  # +1 for padding
                embedding_dim=embedding_dim,
                sequence_length=sequence_length,
                lstm_units=(256, 128),
                dropout_rate=0.3,
                recurrent_dropout=0.2
            )
        elif model_type == "gru":
            model = GRUSequenceModel(
                num_products=mappings['metadata']['num_products'] + 1,  # +1 for padding
                embedding_dim=embedding_dim,
                sequence_length=sequence_length,
                gru_units=(256, 128),
                dropout_rate=0.3,
                recurrent_dropout=0.2
            )
        else:
            raise ValueError(f"Invalid model type: {model_type}. Must be 'lstm' or 'gru'")

        logger.info("Model architecture:")
        model.summary()

        # Compile model
        model.compile_model(learning_rate=learning_rate)

        # Step 3: Train model
        logger.info("\n" + "=" * 80)
        logger.info(f"Step 3: Training {model_type.upper()} Model")
        logger.info("=" * 80)

        from tensorflow.keras.callbacks import TensorBoard, ModelCheckpoint

        callbacks = [
            ModelCheckpoint(
                filepath=str(output_path / "best_model.h5"),
                monitor='val_top10_accuracy',
                mode='max',
                save_best_only=True,
                verbose=1
            ),
            TensorBoard(
                log_dir=str(output_path / "tensorboard_logs"),
                histogram_freq=1
            )
        ]

        history = model.train(
            train_data=(sequences_train, next_products_train),
            validation_data=(sequences_val, next_products_val),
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
        logger.info(f"  Train Top-5 Acc: {final_metrics['top5_accuracy'][-1]:.4f}")
        logger.info(f"  Train Top-10 Acc: {final_metrics['top10_accuracy'][-1]:.4f}")

        if 'val_loss' in final_metrics:
            logger.info(f"  Val Loss: {final_metrics['val_loss'][-1]:.4f}")
            logger.info(f"  Val Accuracy: {final_metrics['val_accuracy'][-1]:.4f}")
            logger.info(f"  Val Top-5 Acc: {final_metrics['val_top5_accuracy'][-1]:.4f}")
            logger.info(f"  Val Top-10 Acc: {final_metrics['val_top10_accuracy'][-1]:.4f}")

        # Step 5: Save model and mappings
        logger.info("\n" + "=" * 80)
        logger.info("Step 5: Saving Model and Mappings")
        logger.info("=" * 80)

        # Save final model
        model_file = output_path / "model.h5"
        model.save(str(model_file))
        logger.info(f"✅ Model saved: {model_file}")

        # Save ID mappings
        mappings_file = output_path / "mappings.pkl"
        extractor.save_mappings(str(mappings_file))
        logger.info(f"✅ Mappings saved: {mappings_file}")

        # Save training metadata
        metadata = {
            "model_type": model_type.upper(),
            "version": "1.0",
            "training_config": {
                "days": days,
                "epochs": epochs,
                "batch_size": batch_size,
                "embedding_dim": embedding_dim,
                "sequence_length": sequence_length,
                "learning_rate": learning_rate,
                "validation_split": validation_split
            },
            "data_stats": {
                "num_products": mappings['metadata']['num_products'],
                "num_users": mappings['metadata']['num_users'],
                "num_sequences": mappings['metadata']['num_sequences'],
                "train_sequences": len(sequences_train),
                "validation_sequences": len(sequences_val)
            },
            "final_metrics": {
                "train_loss": float(final_metrics['loss'][-1]),
                "train_accuracy": float(final_metrics['accuracy'][-1]),
                "train_top5_accuracy": float(final_metrics['top5_accuracy'][-1]),
                "train_top10_accuracy": float(final_metrics['top10_accuracy'][-1]),
                "val_loss": float(final_metrics.get('val_loss', [0])[-1]),
                "val_accuracy": float(final_metrics.get('val_accuracy', [0])[-1]),
                "val_top5_accuracy": float(final_metrics.get('val_top5_accuracy', [0])[-1]),
                "val_top10_accuracy": float(final_metrics.get('val_top10_accuracy', [0])[-1])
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
        logger.info(f"✅ {model_type.upper()} model trained successfully")
        logger.info(f"✅ Best validation Top-10 accuracy: {metadata['final_metrics']['val_top10_accuracy']:.4f}")
        logger.info(f"✅ Model files saved to: {output_path}")
        logger.info("")
        logger.info("Next steps:")
        logger.info("  1. Start the ML service: uvicorn app.main:app --reload")
        logger.info(f"  2. Test the endpoint: POST /api/v1/sequence/predict (model_type='{model_type}')")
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
    """Command-line interface for sequence model training."""
    parser = argparse.ArgumentParser(
        description="Train sequence recommendation model (LSTM or GRU)",
        formatter_class=argparse.ArgumentDefaultsHelpFormatter
    )

    parser.add_argument(
        "--model-type",
        type=str,
        choices=["lstm", "gru"],
        default="lstm",
        help="Model type: 'lstm' or 'gru'"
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
        default=20,
        help="Number of training epochs"
    )
    parser.add_argument(
        "--batch-size",
        type=int,
        default=128,
        help="Training batch size"
    )
    parser.add_argument(
        "--embedding-dim",
        type=int,
        default=128,
        help="Embedding dimension"
    )
    parser.add_argument(
        "--sequence-length",
        type=int,
        default=20,
        help="Length of input sequences"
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
    asyncio.run(train_sequence_model(
        model_type=args.model_type,
        days=args.days,
        epochs=args.epochs,
        batch_size=args.batch_size,
        embedding_dim=args.embedding_dim,
        sequence_length=args.sequence_length,
        learning_rate=args.learning_rate,
        validation_split=args.validation_split,
        output_dir=args.output_dir
    ))


if __name__ == "__main__":
    main()
