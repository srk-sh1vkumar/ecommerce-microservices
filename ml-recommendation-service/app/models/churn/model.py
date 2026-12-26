"""
Customer Churn Prediction using XGBoost.

Predicts probability that a customer will churn (stop purchasing).
"""

import numpy as np
import pickle
from pathlib import Path
from typing import Dict, List, Optional, Tuple
from xgboost import XGBClassifier
from sklearn.preprocessing import StandardScaler
import logging

logger = logging.getLogger(__name__)


class ChurnPredictor:
    """
    XGBoost-based churn prediction model.

    Predicts churn based on:
    - Recency (days since last purchase)
    - Purchase frequency trend
    - Cart abandonment rate
    - Engagement metrics

    Definition: Customer is churned if no purchase in last 90 days
    """

    def __init__(
        self,
        churn_threshold_days: int = 90,
        random_state: int = 42
    ):
        """
        Initialize churn prediction model.

        Args:
            churn_threshold_days: Days without purchase = churned (default: 90)
            random_state: Random seed
        """
        self.churn_threshold_days = churn_threshold_days
        self.random_state = random_state

        # XGBoost model
        self.model = XGBClassifier(
            n_estimators=100,
            max_depth=5,
            learning_rate=0.1,
            subsample=0.8,
            colsample_bytree=0.8,
            random_state=random_state,
            eval_metric='logloss'
        )

        # Scaler
        self.scaler = StandardScaler()

        # Feature names (most predictive for churn)
        self.feature_names = [
            "days_since_last_purchase",
            "purchase_frequency",
            "purchase_trend",
            "cart_abandonment_rate",
            "view_to_purchase_rate",
            "recent_order_count",
            "previous_order_count",
            "average_order_value",
            "total_orders",
            "tenure_days"
        ]

        # Risk thresholds
        self.risk_thresholds = {
            "low": 0.3,
            "medium": 0.6,
            "high": 0.8
        }

        self.is_fitted = False

    def fit(
        self,
        features: np.ndarray,
        labels: np.ndarray,
        eval_set: Optional[Tuple[np.ndarray, np.ndarray]] = None
    ):
        """
        Fit the churn prediction model.

        Args:
            features: Feature matrix (n_samples, n_features)
            labels: Churn labels (0 = active, 1 = churned)
            eval_set: Optional (X_val, y_val) for early stopping
        """
        logger.info(f"Fitting churn model with {len(features)} users")
        logger.info(f"Churn rate: {labels.mean():.1%}")

        # Scale features
        features_scaled = self.scaler.fit_transform(features)

        # Prepare evaluation set
        eval_list = None
        if eval_set is not None:
            X_val, y_val = eval_set
            X_val_scaled = self.scaler.transform(X_val)
            eval_list = [(X_val_scaled, y_val)]

        # Fit XGBoost
        self.model.fit(
            features_scaled,
            labels,
            eval_set=eval_list,
            verbose=False
        )

        self.is_fitted = True
        logger.info("Churn model fitted successfully")

        # Log feature importance
        self._log_feature_importance()

    def predict_proba(self, features: np.ndarray) -> np.ndarray:
        """
        Predict churn probability.

        Args:
            features: Feature matrix (n_samples, n_features)

        Returns:
            Churn probabilities (n_samples,) - probability of churning
        """
        if not self.is_fitted:
            raise ValueError("Model must be fitted before prediction")

        features_scaled = self.scaler.transform(features)
        # Return probability of class 1 (churned)
        return self.model.predict_proba(features_scaled)[:, 1]

    def predict(self, features: np.ndarray) -> np.ndarray:
        """
        Predict churn labels (0 or 1).

        Args:
            features: Feature matrix (n_samples, n_features)

        Returns:
            Churn labels (n_samples,)
        """
        if not self.is_fitted:
            raise ValueError("Model must be fitted before prediction")

        features_scaled = self.scaler.transform(features)
        return self.model.predict(features_scaled)

    def predict_single(
        self,
        features: Dict[str, float]
    ) -> Dict:
        """
        Predict churn for a single user.

        Args:
            features: Dictionary of user features

        Returns:
            Dictionary with churn probability, risk level, and recommendations
        """
        if not self.is_fitted:
            raise ValueError("Model must be fitted before prediction")

        # Extract features in correct order
        feature_array = np.array([
            features.get(name, 0.0) for name in self.feature_names
        ]).reshape(1, -1)

        # Predict
        churn_prob = float(self.predict_proba(feature_array)[0])
        will_churn = bool(self.predict(feature_array)[0])

        # Determine risk level
        risk_level = self._get_risk_level(churn_prob)

        # Get recommendations
        recommendations = self._get_recommendations(features, churn_prob, risk_level)

        # Get key risk factors
        risk_factors = self._get_risk_factors(features)

        return {
            "churn_probability": churn_prob,
            "will_churn": will_churn,
            "risk_level": risk_level,
            "risk_factors": risk_factors,
            "recommendations": recommendations
        }

    def _get_risk_level(self, churn_prob: float) -> str:
        """Determine risk level from probability."""
        if churn_prob >= self.risk_thresholds["high"]:
            return "high"
        elif churn_prob >= self.risk_thresholds["medium"]:
            return "medium"
        elif churn_prob >= self.risk_thresholds["low"]:
            return "low"
        else:
            return "very_low"

    def _get_risk_factors(self, features: Dict[str, float]) -> List[str]:
        """Identify key churn risk factors for a user."""
        factors = []

        # Recency risk
        days_since_last = features.get("days_since_last_purchase", 0)
        if days_since_last > 60:
            factors.append(f"No purchase in {days_since_last:.0f} days")

        # Frequency decline
        trend = features.get("purchase_trend", 0)
        if trend < -0.5:
            factors.append("Purchase frequency declining")

        # Cart abandonment
        abandonment = features.get("cart_abandonment_rate", 0)
        if abandonment > 0.7:
            factors.append(f"High cart abandonment ({abandonment:.0%})")

        # Low engagement
        conversion = features.get("view_to_purchase_rate", 0)
        if conversion < 0.1:
            factors.append("Low engagement (browsing but not buying)")

        # Recent activity
        recent_orders = features.get("recent_order_count", 0)
        if recent_orders == 0:
            factors.append("No recent orders (last 30 days)")

        return factors if factors else ["No significant risk factors"]

    def _get_recommendations(
        self,
        features: Dict[str, float],
        churn_prob: float,
        risk_level: str
    ) -> List[str]:
        """Generate retention recommendations based on churn risk."""
        recommendations = []

        if risk_level in ["high", "medium"]:
            # High-value customer interventions
            aov = features.get("average_order_value", 0)
            if aov > 100:
                recommendations.append("Send personalized offer to high-value customer")

            # Re-engagement campaign
            days_since_last = features.get("days_since_last_purchase", 0)
            if days_since_last > 30:
                recommendations.append("Launch win-back email campaign")

            # Cart abandonment recovery
            abandonment = features.get("cart_abandonment_rate", 0)
            if abandonment > 0.5:
                recommendations.append("Send cart abandonment reminder emails")

            # Loyalty program
            total_orders = features.get("total_orders", 0)
            if total_orders > 5:
                recommendations.append("Enroll in VIP loyalty program")

        elif risk_level == "low":
            recommendations.append("Maintain regular engagement with personalized content")
            recommendations.append("Recommend products based on past purchases")

        else:  # very_low
            recommendations.append("Continue current engagement strategy")

        return recommendations

    def _log_feature_importance(self):
        """Log feature importance from trained model."""
        importance = self.model.feature_importances_

        logger.info("Top 5 churn prediction features:")
        sorted_idx = np.argsort(importance)[::-1]
        for i in range(min(5, len(sorted_idx))):
            idx = sorted_idx[i]
            logger.info(f"  {self.feature_names[idx]}: {importance[idx]:.3f}")

    def get_feature_importance(self) -> Dict[str, float]:
        """
        Get feature importance scores.

        Returns:
            Dictionary mapping feature name -> importance score
        """
        if not self.is_fitted:
            raise ValueError("Model must be fitted")

        importance = self.model.feature_importances_
        return dict(zip(self.feature_names, importance.tolist()))

    def save(self, model_path: str):
        """
        Save model to disk.

        Args:
            model_path: Path to save model
        """
        if not self.is_fitted:
            raise ValueError("Cannot save unfitted model")

        path = Path(model_path)
        path.parent.mkdir(parents=True, exist_ok=True)

        model_data = {
            "model": self.model,
            "scaler": self.scaler,
            "feature_names": self.feature_names,
            "risk_thresholds": self.risk_thresholds,
            "churn_threshold_days": self.churn_threshold_days,
            "is_fitted": self.is_fitted
        }

        with open(path, 'wb') as f:
            pickle.dump(model_data, f)

        logger.info(f"Churn model saved to {path}")

    def load(self, model_path: str):
        """
        Load model from disk.

        Args:
            model_path: Path to model file
        """
        path = Path(model_path)

        if not path.exists():
            raise FileNotFoundError(f"Model not found at {path}")

        with open(path, 'rb') as f:
            model_data = pickle.load(f)

        self.model = model_data["model"]
        self.scaler = model_data["scaler"]
        self.feature_names = model_data["feature_names"]
        self.risk_thresholds = model_data["risk_thresholds"]
        self.churn_threshold_days = model_data["churn_threshold_days"]
        self.is_fitted = model_data["is_fitted"]

        logger.info(f"Churn model loaded from {path}")

    def get_stats(self) -> Dict:
        """Get model statistics."""
        if not self.is_fitted:
            return {
                "is_fitted": False,
                "churn_threshold_days": self.churn_threshold_days
            }

        return {
            "is_fitted": True,
            "n_features": len(self.feature_names),
            "feature_names": self.feature_names,
            "churn_threshold_days": self.churn_threshold_days,
            "risk_thresholds": self.risk_thresholds,
            "feature_importance": self.get_feature_importance()
        }


# Global instance (lazy loaded)
_churn_model: Optional[ChurnPredictor] = None


def get_churn_model() -> ChurnPredictor:
    """Get or create global churn prediction model instance."""
    global _churn_model

    if _churn_model is None:
        _churn_model = ChurnPredictor(churn_threshold_days=90)

        # Try to load pre-trained model
        from app.config import settings
        model_path = Path(settings.model_path) / "churn" / "xgboost.pkl"

        if model_path.exists():
            try:
                _churn_model.load(str(model_path))
                logger.info("Loaded pre-trained churn model")
            except Exception as e:
                logger.warning(f"Failed to load churn model: {e}")

    return _churn_model
