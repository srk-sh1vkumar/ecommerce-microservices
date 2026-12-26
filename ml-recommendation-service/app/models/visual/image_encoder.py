"""
Image Encoder for Visual Product Search.

Uses pre-trained MobileNetV2 CNN to extract visual features from product images.
Creates 1280-dimensional embeddings for similarity search.

Use case: "Find visually similar products" or "Upload image to find matching products"
"""

import tensorflow as tf
from tensorflow.keras.applications import MobileNetV2
from tensorflow.keras.applications.mobilenet_v2 import preprocess_input
from tensorflow.keras.preprocessing import image as keras_image
import numpy as np
from typing import Optional, Union
from pathlib import Path
import logging
from PIL import Image
import io
import requests

logger = logging.getLogger(__name__)


class ImageEncoder:
    """
    Image encoder using pre-trained MobileNetV2.

    Architecture:
    - Pre-trained MobileNetV2 (ImageNet weights)
    - Remove final classification layer
    - Extract 1280-dim feature vectors
    - L2 normalization for cosine similarity

    Input: Product image (URL or file path)
    Output: 1280-dimensional embedding vector
    """

    def __init__(
        self,
        model_name: str = "MobileNetV2",
        input_shape: tuple = (224, 224, 3),
        pooling: str = "avg"
    ):
        """
        Initialize image encoder with pre-trained CNN.

        Args:
            model_name: Pre-trained model name (default: MobileNetV2)
            input_shape: Input image shape (default: 224x224x3)
            pooling: Pooling mode ("avg" or "max")
        """
        self.model_name = model_name
        self.input_shape = input_shape
        self.pooling = pooling
        self.embedding_dim = 1280  # MobileNetV2 output dimension

        self.model: Optional[tf.keras.Model] = None
        self._load_model()

    def _load_model(self):
        """Load pre-trained MobileNetV2 model."""
        try:
            # Load MobileNetV2 without top classification layer
            base_model = MobileNetV2(
                weights='imagenet',
                include_top=False,  # Remove final classification layer
                input_shape=self.input_shape,
                pooling=self.pooling  # Global average pooling
            )

            # Freeze all layers (we're using as feature extractor)
            base_model.trainable = False

            # Create functional model
            inputs = tf.keras.Input(shape=self.input_shape)
            x = preprocess_input(inputs)  # MobileNetV2 preprocessing
            x = base_model(x)

            # L2 normalization for cosine similarity
            outputs = tf.keras.layers.Lambda(
                lambda x: tf.nn.l2_normalize(x, axis=-1),
                name='l2_normalize'
            )(x)

            self.model = tf.keras.Model(inputs=inputs, outputs=outputs, name='ImageEncoder')

            logger.info(f"Image encoder loaded: {self.model_name}, embedding_dim={self.embedding_dim}")

        except Exception as e:
            logger.error(f"Failed to load image encoder: {e}")
            raise

    def load_image_from_url(self, image_url: str, target_size: tuple = None) -> np.ndarray:
        """
        Load image from URL.

        Args:
            image_url: URL of the image
            target_size: Target size (width, height), default: input_shape[:2]

        Returns:
            Image array (H, W, 3)
        """
        if target_size is None:
            target_size = (self.input_shape[0], self.input_shape[1])

        try:
            # Download image
            response = requests.get(image_url, timeout=10)
            response.raise_for_status()

            # Load image from bytes
            img = Image.open(io.BytesIO(response.content))

            # Convert to RGB if needed
            if img.mode != 'RGB':
                img = img.convert('RGB')

            # Resize to target size
            img = img.resize(target_size, Image.Resampling.LANCZOS)

            # Convert to numpy array
            img_array = keras_image.img_to_array(img)

            return img_array

        except Exception as e:
            logger.error(f"Failed to load image from URL {image_url}: {e}")
            raise

    def load_image_from_path(self, image_path: str, target_size: tuple = None) -> np.ndarray:
        """
        Load image from file path.

        Args:
            image_path: Path to image file
            target_size: Target size (width, height), default: input_shape[:2]

        Returns:
            Image array (H, W, 3)
        """
        if target_size is None:
            target_size = (self.input_shape[0], self.input_shape[1])

        try:
            # Load and resize image
            img = keras_image.load_img(image_path, target_size=target_size)

            # Convert to numpy array
            img_array = keras_image.img_to_array(img)

            return img_array

        except Exception as e:
            logger.error(f"Failed to load image from path {image_path}: {e}")
            raise

    def encode_image(self, img_array: np.ndarray) -> np.ndarray:
        """
        Encode image to embedding vector.

        Args:
            img_array: Image array (H, W, 3)

        Returns:
            Embedding vector (1280-dim, L2-normalized)
        """
        # Add batch dimension
        img_batch = np.expand_dims(img_array, axis=0)

        # Generate embedding
        embedding = self.model.predict(img_batch, verbose=0)

        # Remove batch dimension
        embedding = embedding[0]

        return embedding

    def encode_from_url(self, image_url: str) -> np.ndarray:
        """
        Encode image from URL.

        Args:
            image_url: URL of the image

        Returns:
            Embedding vector (1280-dim, L2-normalized)
        """
        img_array = self.load_image_from_url(image_url)
        return self.encode_image(img_array)

    def encode_from_path(self, image_path: str) -> np.ndarray:
        """
        Encode image from file path.

        Args:
            image_path: Path to image file

        Returns:
            Embedding vector (1280-dim, L2-normalized)
        """
        img_array = self.load_image_from_path(image_path)
        return self.encode_image(img_array)

    def encode_batch(self, img_arrays: list) -> np.ndarray:
        """
        Encode batch of images.

        Args:
            img_arrays: List of image arrays

        Returns:
            Embedding matrix (batch_size, 1280)
        """
        # Stack images into batch
        img_batch = np.stack(img_arrays, axis=0)

        # Generate embeddings
        embeddings = self.model.predict(img_batch, verbose=0)

        return embeddings

    def compute_similarity(
        self,
        embedding1: np.ndarray,
        embedding2: np.ndarray
    ) -> float:
        """
        Compute cosine similarity between two embeddings.

        Args:
            embedding1: First embedding (L2-normalized)
            embedding2: Second embedding (L2-normalized)

        Returns:
            Cosine similarity (0-1, where 1 = identical)
        """
        # Since embeddings are L2-normalized, dot product = cosine similarity
        similarity = np.dot(embedding1, embedding2)
        return float(similarity)

    def get_embedding_dim(self) -> int:
        """Get embedding dimension."""
        return self.embedding_dim


# Global encoder instance (singleton)
image_encoder = ImageEncoder()
