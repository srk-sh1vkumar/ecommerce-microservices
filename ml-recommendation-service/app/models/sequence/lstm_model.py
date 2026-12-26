"""
LSTM-based Sequence Recommendation Model.

Predicts next product in browsing sequence using Long Short-Term Memory networks.
Captures temporal patterns in user behavior for session-based recommendations.

Use case: "Users who viewed A, B, C are likely to view D next"
"""

import tensorflow as tf
from tensorflow import keras
from tensorflow.keras import layers, Model
import numpy as np
from typing import Optional, Tuple
import logging

logger = logging.getLogger(__name__)


class LSTMSequenceModel:
    """
    LSTM model for sequence-based product recommendations.

    Architecture:
    1. Input: Sequence of product IDs (e.g., last 20 products viewed)
    2. Embedding: Convert product IDs to dense vectors (128-dim)
    3. LSTM layers: 256 units → 128 units (stacked)
    4. Dropout: Regularization between layers
    5. Dense layers: Feature extraction
    6. Output: Softmax over all products (next product probability)

    Training:
    - Input: [batch_size, sequence_length]
    - Output: [batch_size, num_products]
    - Loss: Categorical crossentropy
    """

    def __init__(
        self,
        num_products: int,
        embedding_dim: int = 128,
        sequence_length: int = 20,
        lstm_units: Tuple[int, int] = (256, 128),
        dropout_rate: float = 0.3,
        recurrent_dropout: float = 0.2
    ):
        """
        Initialize LSTM sequence model.

        Args:
            num_products: Total number of unique products (vocabulary size)
            embedding_dim: Dimension of product embeddings (default: 128)
            sequence_length: Length of input sequences (default: 20)
            lstm_units: Tuple of LSTM layer sizes (default: (256, 128))
            dropout_rate: Dropout rate for regularization (default: 0.3)
            recurrent_dropout: Recurrent dropout for LSTM (default: 0.2)
        """
        self.num_products = num_products
        self.embedding_dim = embedding_dim
        self.sequence_length = sequence_length
        self.lstm_units = lstm_units
        self.dropout_rate = dropout_rate
        self.recurrent_dropout = recurrent_dropout

        self.model: Optional[Model] = None
        self._build_model()

    def _build_model(self):
        """Build the LSTM sequence model architecture."""

        # Input layer: sequence of product IDs
        sequence_input = layers.Input(
            shape=(self.sequence_length,),
            name='sequence_input',
            dtype=tf.int32
        )

        # Embedding layer: product ID → dense vector
        embedding = layers.Embedding(
            input_dim=self.num_products,
            output_dim=self.embedding_dim,
            mask_zero=True,  # Mask padding (ID=0)
            embeddings_initializer='glorot_uniform',
            embeddings_regularizer=keras.regularizers.l2(1e-6),
            name='product_embedding'
        )(sequence_input)

        # Dropout after embedding
        x = layers.Dropout(self.dropout_rate, name='embedding_dropout')(embedding)

        # Stacked LSTM layers
        for idx, units in enumerate(self.lstm_units):
            return_sequences = (idx < len(self.lstm_units) - 1)  # Only last layer returns single output

            x = layers.LSTM(
                units,
                return_sequences=return_sequences,
                recurrent_dropout=self.recurrent_dropout,
                kernel_regularizer=keras.regularizers.l2(1e-6),
                recurrent_regularizer=keras.regularizers.l2(1e-6),
                name=f'lstm_{idx}'
            )(x)

            # Batch normalization
            x = layers.BatchNormalization(name=f'lstm_bn_{idx}')(x)

            # Dropout between LSTM layers
            if idx < len(self.lstm_units) - 1:
                x = layers.Dropout(self.dropout_rate, name=f'lstm_dropout_{idx}')(x)

        # Dense layers for feature extraction
        x = layers.Dense(
            256,
            activation='relu',
            kernel_regularizer=keras.regularizers.l2(1e-6),
            name='dense_1'
        )(x)
        x = layers.BatchNormalization(name='dense_bn_1')(x)
        x = layers.Dropout(self.dropout_rate, name='dense_dropout_1')(x)

        x = layers.Dense(
            128,
            activation='relu',
            kernel_regularizer=keras.regularizers.l2(1e-6),
            name='dense_2'
        )(x)
        x = layers.BatchNormalization(name='dense_bn_2')(x)
        x = layers.Dropout(self.dropout_rate, name='dense_dropout_2')(x)

        # Output layer: softmax over all products
        output = layers.Dense(
            self.num_products,
            activation='softmax',
            kernel_initializer='glorot_uniform',
            name='prediction'
        )(x)

        # Create model
        self.model = Model(
            inputs=sequence_input,
            outputs=output,
            name='LSTM_Sequence'
        )

        logger.info(f"LSTM model built: {self.num_products} products, seq_len={self.sequence_length}")

    def compile_model(
        self,
        learning_rate: float = 0.001,
        loss: str = 'sparse_categorical_crossentropy',
        metrics: Optional[list] = None
    ):
        """
        Compile the model with optimizer and loss.

        Args:
            learning_rate: Learning rate for Adam optimizer
            loss: Loss function (default: sparse_categorical_crossentropy)
            metrics: List of metrics to track
        """
        if metrics is None:
            metrics = [
                'accuracy',
                tf.keras.metrics.SparseTopKCategoricalAccuracy(k=5, name='top5_accuracy'),
                tf.keras.metrics.SparseTopKCategoricalAccuracy(k=10, name='top10_accuracy')
            ]

        optimizer = keras.optimizers.Adam(learning_rate=learning_rate)

        self.model.compile(
            optimizer=optimizer,
            loss=loss,
            metrics=metrics
        )

        logger.info(f"LSTM model compiled with lr={learning_rate}, loss={loss}")

    def train(
        self,
        train_data: Tuple[np.ndarray, np.ndarray],
        validation_data: Optional[Tuple[np.ndarray, np.ndarray]] = None,
        epochs: int = 20,
        batch_size: int = 128,
        callbacks: Optional[list] = None
    ) -> keras.callbacks.History:
        """
        Train the LSTM sequence model.

        Args:
            train_data: Tuple of (sequences, next_products)
                - sequences: [num_samples, sequence_length] - product ID sequences
                - next_products: [num_samples] - next product IDs
            validation_data: Optional validation data in same format
            epochs: Number of training epochs
            batch_size: Batch size for training
            callbacks: List of Keras callbacks

        Returns:
            Training history
        """
        sequences_train, next_products_train = train_data

        # Prepare validation data
        validation_input = None
        if validation_data is not None:
            sequences_val, next_products_val = validation_data
            validation_input = (sequences_val, next_products_val)

        # Default callbacks
        if callbacks is None:
            callbacks = [
                keras.callbacks.EarlyStopping(
                    monitor='val_loss' if validation_data else 'loss',
                    patience=5,
                    restore_best_weights=True,
                    verbose=1
                ),
                keras.callbacks.ReduceLROnPlateau(
                    monitor='val_loss' if validation_data else 'loss',
                    factor=0.5,
                    patience=3,
                    min_lr=1e-7,
                    verbose=1
                )
            ]

        logger.info(f"Starting LSTM training: {len(sequences_train)} samples, {epochs} epochs, batch_size={batch_size}")

        history = self.model.fit(
            sequences_train,
            next_products_train,
            validation_data=validation_input,
            epochs=epochs,
            batch_size=batch_size,
            callbacks=callbacks,
            verbose=1
        )

        logger.info("LSTM training completed")
        return history

    def predict_next(
        self,
        sequences: np.ndarray,
        top_k: int = 10,
        batch_size: int = 128
    ) -> Tuple[np.ndarray, np.ndarray]:
        """
        Predict next products for given sequences.

        Args:
            sequences: [num_samples, sequence_length] - product ID sequences
            top_k: Number of top predictions to return
            batch_size: Batch size for prediction

        Returns:
            Tuple of (top_k_product_ids, top_k_scores)
                - top_k_product_ids: [num_samples, top_k]
                - top_k_scores: [num_samples, top_k]
        """
        # Get predictions (softmax probabilities)
        predictions = self.model.predict(
            sequences,
            batch_size=batch_size,
            verbose=0
        )  # Shape: [num_samples, num_products]

        # Get top-K predictions
        top_k_indices = np.argsort(predictions, axis=1)[:, -top_k:][:, ::-1]  # Descending order
        top_k_scores = np.take_along_axis(predictions, top_k_indices, axis=1)

        return top_k_indices, top_k_scores

    def save(self, filepath: str):
        """Save model to disk."""
        self.model.save(filepath)
        logger.info(f"LSTM model saved to {filepath}")

    def load(self, filepath: str):
        """Load model from disk."""
        self.model = keras.models.load_model(filepath)
        logger.info(f"LSTM model loaded from {filepath}")

    def summary(self):
        """Print model architecture summary."""
        if self.model:
            return self.model.summary()
        return "Model not built yet"

    def get_product_embedding(self, product_id: int) -> np.ndarray:
        """
        Get embedding vector for a specific product.

        Args:
            product_id: Product ID (index)

        Returns:
            Embedding vector (embedding_dim)
        """
        embedding_layer = self.model.get_layer('product_embedding')
        return embedding_layer.get_weights()[0][product_id]
