"""
Customer Segmentation Module.

Provides K-Means clustering for customer segmentation.
"""

from .kmeans import CustomerSegmentation, get_segmentation_model

__all__ = ['CustomerSegmentation', 'get_segmentation_model']
