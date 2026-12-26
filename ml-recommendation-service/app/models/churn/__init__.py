"""
Customer Churn Prediction Module.

Provides XGBoost-based churn prediction.
"""

from .model import ChurnPredictor, get_churn_model

__all__ = ['ChurnPredictor', 'get_churn_model']
