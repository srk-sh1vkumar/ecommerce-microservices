"""
Visual Search Module.

Provides image-based product recommendations using CNN embeddings.
"""

from .image_encoder import ImageEncoder, image_encoder
from .similarity import VisualSimilaritySearch, create_similarity_search

__all__ = [
    'ImageEncoder',
    'image_encoder',
    'VisualSimilaritySearch',
    'create_similarity_search'
]
