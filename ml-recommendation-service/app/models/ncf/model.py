"""
Neural Collaborative Filtering (NCF) Model.

Implements the architecture from "Neural Collaborative Filtering" (He et al., 2017):
- Dual-path architecture: GMF (Generalized Matrix Factorization) + MLP
- User and product embeddings
- Fusion layer for final prediction

Reference: https://arxiv.org/abs/1708.05031
"""

import tensorflow as tf
from tensorflow import keras
from tensorflow.keras import layers, Model
import numpy as np
from typing import Dict, Tuple, Optional
import logging

logger = logging.getLogger(__name__)


class NCFModel:
    """
    Neural Collaborative Filtering model for product recommendations.

    Architecture:
    1. Input: user_id, product_id
    2. Embeddings: 128-dimensional vectors for users and products
    3. GMF Path: Element-wise product of user/product embeddings
    4. MLP Path: Concatenation + fully connected layers
    5. Fusion: Concatenate GMF + MLP outputs
    6. Output: Sigmoid prediction (interaction probability)
    """

    def __init__(
        self,
        num_users: int,
        num_products: int,
        embedding_dim: int = 128,
        mlp_layers: Tuple[int, ...] = (256, 128, 64),
        dropout_rate: float = 0.2
    ):
        """
        Initialize NCF model.

        Args:
            num_users: Number of unique users
            num_products: Number of unique products
            embedding_dim: Dimension of embeddings (default: 128)
            mlp_layers: Sizes of MLP hidden layers (default: (256, 128, 64))
            dropout_rate: Dropout rate for regularization (default: 0.2)
        """
        self.num_users = num_users
        self.num_products = num_products
        self.embedding_dim = embedding_dim
        self.mlp_layers = mlp_layers
        self.dropout_rate = dropout_rate

        self.model: Optional[Model] = None
        self._build_model()

    def _build_model(self):
        """Build the NCF model architecture."""

        # Input layers
        user_input = layers.Input(shape=(1,), name='user_input', dtype=tf.int32)
        product_input = layers.Input(shape=(1,), name='product_input', dtype=tf.int32)

        # ===== GMF Path (Generalized Matrix Factorization) =====
        # User embedding for GMF
        gmf_user_embedding = layers.Embedding(
            input_dim=self.num_users,
            output_dim=self.embedding_dim,
            embeddings_initializer='he_normal',
            embeddings_regularizer=keras.regularizers.l2(1e-6),
            name='gmf_user_embedding'
        )(user_input)
        gmf_user_vec = layers.Flatten(name='gmf_user_flatten')(gmf_user_embedding)

        # Product embedding for GMF
        gmf_product_embedding = layers.Embedding(
            input_dim=self.num_products,
            output_dim=self.embedding_dim,
            embeddings_initializer='he_normal',
            embeddings_regularizer=keras.regularizers.l2(1e-6),
            name='gmf_product_embedding'
        )(product_input)
        gmf_product_vec = layers.Flatten(name='gmf_product_flatten')(gmf_product_embedding)

        # Element-wise product (Hadamard product)
        gmf_output = layers.Multiply(name='gmf_multiply')([gmf_user_vec, gmf_product_vec])

        # ===== MLP Path (Multi-Layer Perceptron) =====
        # User embedding for MLP
        mlp_user_embedding = layers.Embedding(
            input_dim=self.num_users,
            output_dim=self.embedding_dim,
            embeddings_initializer='he_normal',
            embeddings_regularizer=keras.regularizers.l2(1e-6),
            name='mlp_user_embedding'
        )(user_input)
        mlp_user_vec = layers.Flatten(name='mlp_user_flatten')(mlp_user_embedding)

        # Product embedding for MLP
        mlp_product_embedding = layers.Embedding(
            input_dim=self.num_products,
            output_dim=self.embedding_dim,
            embeddings_initializer='he_normal',
            embeddings_regularizer=keras.regularizers.l2(1e-6),
            name='mlp_product_embedding'
        )(product_input)
        mlp_product_vec = layers.Flatten(name='mlp_product_flatten')(mlp_product_embedding)

        # Concatenate user and product embeddings
        mlp_concat = layers.Concatenate(name='mlp_concat')([mlp_user_vec, mlp_product_vec])

        # MLP layers with batch normalization and dropout
        mlp_output = mlp_concat
        for idx, layer_size in enumerate(self.mlp_layers):
            mlp_output = layers.Dense(
                layer_size,
                activation='relu',
                kernel_initializer='he_normal',
                kernel_regularizer=keras.regularizers.l2(1e-6),
                name=f'mlp_dense_{idx}'
            )(mlp_output)
            mlp_output = layers.BatchNormalization(name=f'mlp_bn_{idx}')(mlp_output)
            mlp_output = layers.Dropout(self.dropout_rate, name=f'mlp_dropout_{idx}')(mlp_output)

        # ===== Fusion Layer =====
        # Concatenate GMF and MLP outputs
        fusion = layers.Concatenate(name='fusion_concat')([gmf_output, mlp_output])

        # Final prediction layer
        output = layers.Dense(
            1,
            activation='sigmoid',
            kernel_initializer='lecun_normal',
            name='prediction'
        )(fusion)

        # Create model
        self.model = Model(
            inputs=[user_input, product_input],
            outputs=output,
            name='NCF'
        )

        logger.info(f"NCF model built: {self.num_users} users, {self.num_products} products")

    def compile_model(
        self,
        learning_rate: float = 0.001,
        loss: str = 'binary_crossentropy',
        metrics: Optional[list] = None
    ):
        """
        Compile the model with optimizer and loss.

        Args:
            learning_rate: Learning rate for Adam optimizer
            loss: Loss function (default: binary_crossentropy)
            metrics: List of metrics to track (default: ['accuracy', 'AUC'])
        """
        if metrics is None:
            metrics = ['accuracy', tf.keras.metrics.AUC(name='auc')]

        optimizer = keras.optimizers.Adam(learning_rate=learning_rate)

        self.model.compile(
            optimizer=optimizer,
            loss=loss,
            metrics=metrics
        )

        logger.info(f"Model compiled with lr={learning_rate}, loss={loss}")

    def train(
        self,
        train_data: Tuple[np.ndarray, np.ndarray, np.ndarray],
        validation_data: Optional[Tuple[np.ndarray, np.ndarray, np.ndarray]] = None,
        epochs: int = 10,
        batch_size: int = 256,
        callbacks: Optional[list] = None
    ) -> keras.callbacks.History:
        """
        Train the NCF model.

        Args:
            train_data: Tuple of (user_ids, product_ids, labels)
            validation_data: Optional validation data in same format
            epochs: Number of training epochs
            batch_size: Batch size for training
            callbacks: List of Keras callbacks

        Returns:
            Training history
        """
        user_train, product_train, labels_train = train_data

        # Prepare validation data if provided
        validation_input = None
        if validation_data is not None:
            user_val, product_val, labels_val = validation_data
            validation_input = ([user_val, product_val], labels_val)

        # Default callbacks
        if callbacks is None:
            callbacks = [
                keras.callbacks.EarlyStopping(
                    monitor='val_loss' if validation_data else 'loss',
                    patience=3,
                    restore_best_weights=True
                ),
                keras.callbacks.ReduceLROnPlateau(
                    monitor='val_loss' if validation_data else 'loss',
                    factor=0.5,
                    patience=2,
                    min_lr=1e-7
                )
            ]

        logger.info(f"Starting training: {len(user_train)} samples, {epochs} epochs, batch_size={batch_size}")

        history = self.model.fit(
            [user_train, product_train],
            labels_train,
            validation_data=validation_input,
            epochs=epochs,
            batch_size=batch_size,
            callbacks=callbacks,
            verbose=1
        )

        logger.info("Training completed")
        return history

    def predict(
        self,
        user_ids: np.ndarray,
        product_ids: np.ndarray,
        batch_size: int = 256
    ) -> np.ndarray:
        """
        Predict interaction scores for user-product pairs.

        Args:
            user_ids: Array of user IDs
            product_ids: Array of product IDs
            batch_size: Batch size for prediction

        Returns:
            Array of prediction scores (0-1)
        """
        predictions = self.model.predict(
            [user_ids, product_ids],
            batch_size=batch_size,
            verbose=0
        )
        return predictions.flatten()

    def save(self, filepath: str):
        """Save model to disk."""
        self.model.save(filepath)
        logger.info(f"Model saved to {filepath}")

    def load(self, filepath: str):
        """Load model from disk."""
        self.model = keras.models.load_model(filepath)
        logger.info(f"Model loaded from {filepath}")

    def summary(self):
        """Print model architecture summary."""
        if self.model:
            return self.model.summary()
        return "Model not built yet"

    def get_user_embedding(self, user_id: int) -> np.ndarray:
        """
        Get embedding vector for a specific user.

        Args:
            user_id: User ID

        Returns:
            Embedding vector (128-dim)
        """
        embedding_layer = self.model.get_layer('gmf_user_embedding')
        return embedding_layer.get_weights()[0][user_id]

    def get_product_embedding(self, product_id: int) -> np.ndarray:
        """
        Get embedding vector for a specific product.

        Args:
            product_id: Product ID

        Returns:
            Embedding vector (128-dim)
        """
        embedding_layer = self.model.get_layer('gmf_product_embedding')
        return embedding_layer.get_weights()[0][product_id]
