"""
Neural Collaborative Filtering (NCF) module.

Implements deep learning-based collaborative filtering using:
- User and product embeddings
- GMF (Generalized Matrix Factorization) path
- MLP (Multi-Layer Perceptron) path
- Fusion layer for final predictions
"""

from .model import NCFModel
from .predictor import NCFPredictor

__all__ = ['NCFModel', 'NCFPredictor']
