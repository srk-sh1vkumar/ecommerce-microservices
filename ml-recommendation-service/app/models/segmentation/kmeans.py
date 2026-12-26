"""
Customer Segmentation using K-Means Clustering.

Groups customers into segments based on behavioral features.
"""

import numpy as np
import pickle
from pathlib import Path
from typing import Dict, List, Optional, Tuple
from sklearn.cluster import KMeans
from sklearn.preprocessing import StandardScaler
import logging

logger = logging.getLogger(__name__)


class CustomerSegmentation:
    """
    K-Means customer segmentation model.

    Segments customers into groups based on:
    - Purchase behavior (frequency, AOV, recency)
    - Engagement (cart abandonment, conversion rate)
    - Lifetime value
    """

    def __init__(
        self,
        n_clusters: int = 5,
        random_state: int = 42
    ):
        """
        Initialize segmentation model.

        Args:
            n_clusters: Number of customer segments (default: 5)
            random_state: Random seed for reproducibility
        """
        self.n_clusters = n_clusters
        self.random_state = random_state

        # Models
        self.kmeans = KMeans(
            n_clusters=n_clusters,
            random_state=random_state,
            n_init=10,
            max_iter=300
        )
        self.scaler = StandardScaler()

        # Feature names
        self.feature_names = [
            "total_orders",
            "total_revenue",
            "average_order_value",
            "purchase_frequency",
            "days_since_last_purchase",
            "cart_abandonment_rate",
            "view_to_purchase_rate",
            "purchase_trend"
        ]

        # Segment labels (populated after training)
        self.segment_labels = {}
        self.is_fitted = False

    def fit(self, features: np.ndarray, user_emails: Optional[List[str]] = None):
        """
        Fit the segmentation model.

        Args:
            features: Feature matrix (n_samples, n_features)
            user_emails: Optional list of user emails for debugging
        """
        logger.info(f"Fitting K-Means with {len(features)} users, {self.n_clusters} clusters")

        # Scale features
        features_scaled = self.scaler.fit_transform(features)

        # Fit K-Means
        self.kmeans.fit(features_scaled)

        # Analyze clusters and assign meaningful labels
        self._analyze_clusters(features, features_scaled)

        self.is_fitted = True
        logger.info(f"Segmentation model fitted successfully")
        logger.info(f"Segment distribution: {np.bincount(self.kmeans.labels_)}")

    def predict(self, features: np.ndarray) -> np.ndarray:
        """
        Predict cluster assignments for new users.

        Args:
            features: Feature matrix (n_samples, n_features)

        Returns:
            Cluster labels (n_samples,)
        """
        if not self.is_fitted:
            raise ValueError("Model must be fitted before prediction")

        features_scaled = self.scaler.transform(features)
        return self.kmeans.predict(features_scaled)

    def predict_single(self, features: Dict[str, float]) -> Tuple[int, str, Dict]:
        """
        Predict segment for a single user.

        Args:
            features: Dictionary of user features

        Returns:
            Tuple of (segment_id, segment_label, segment_profile)
        """
        if not self.is_fitted:
            raise ValueError("Model must be fitted before prediction")

        # Extract features in correct order
        feature_array = np.array([
            features.get(name, 0.0) for name in self.feature_names
        ]).reshape(1, -1)

        # Predict
        segment_id = int(self.predict(feature_array)[0])

        # Get segment info
        segment_label = self.segment_labels.get(segment_id, f"Segment {segment_id}")
        segment_profile = self.get_segment_profile(segment_id)

        return segment_id, segment_label, segment_profile

    def _analyze_clusters(self, features: np.ndarray, features_scaled: np.ndarray):
        """
        Analyze cluster centroids and assign meaningful labels.

        Labels are based on RFM (Recency, Frequency, Monetary) analysis.
        """
        centroids_original = self.scaler.inverse_transform(self.kmeans.cluster_centers_)

        for cluster_id in range(self.n_clusters):
            # Get centroid values
            centroid = centroids_original[cluster_id]
            feature_dict = dict(zip(self.feature_names, centroid))

            # Assign label based on key metrics
            label = self._assign_segment_label(feature_dict)
            self.segment_labels[cluster_id] = label

            logger.info(f"Cluster {cluster_id}: {label}")
            logger.info(f"  AOV: ${feature_dict['average_order_value']:.2f}")
            logger.info(f"  Frequency: {feature_dict['purchase_frequency']:.2f} orders/month")
            logger.info(f"  Recency: {feature_dict['days_since_last_purchase']:.0f} days")

    def _assign_segment_label(self, features: Dict[str, float]) -> str:
        """
        Assign meaningful label based on RFM analysis.

        Segments:
        - Champions: High value, frequent, recent
        - Loyal Customers: High frequency, moderate value
        - Potential Loyalists: Recent customers with moderate frequency
        - At Risk: High value but haven't purchased recently
        - Hibernating: Low frequency, high recency
        """
        revenue = features.get("total_revenue", 0)
        frequency = features.get("purchase_frequency", 0)
        recency = features.get("days_since_last_purchase", 999)
        aov = features.get("average_order_value", 0)

        # Define thresholds (these should be calibrated on actual data)
        high_revenue = revenue > 1000
        high_frequency = frequency > 1.0  # > 1 order per month
        recent = recency < 30
        moderate_frequency = 0.3 < frequency <= 1.0

        # Segment logic
        if high_revenue and high_frequency and recent:
            return "Champions"
        elif high_frequency and recent:
            return "Loyal Customers"
        elif recent and moderate_frequency:
            return "Potential Loyalists"
        elif high_revenue and recency > 60:
            return "At Risk"
        elif recency > 90:
            return "Hibernating"
        else:
            return "Need Attention"

    def get_segment_profile(self, segment_id: int) -> Dict:
        """
        Get profile for a segment.

        Args:
            segment_id: Segment ID

        Returns:
            Dictionary with segment characteristics
        """
        if not self.is_fitted:
            raise ValueError("Model must be fitted before getting profiles")

        centroid = self.scaler.inverse_transform(
            self.kmeans.cluster_centers_[segment_id].reshape(1, -1)
        )[0]

        profile = {
            "segment_id": segment_id,
            "segment_label": self.segment_labels.get(segment_id, f"Segment {segment_id}"),
            "characteristics": {}
        }

        for i, feature_name in enumerate(self.feature_names):
            profile["characteristics"][feature_name] = float(centroid[i])

        return profile

    def get_all_segments(self) -> List[Dict]:
        """Get profiles for all segments."""
        if not self.is_fitted:
            raise ValueError("Model must be fitted")

        return [self.get_segment_profile(i) for i in range(self.n_clusters)]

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
            "kmeans": self.kmeans,
            "scaler": self.scaler,
            "feature_names": self.feature_names,
            "segment_labels": self.segment_labels,
            "n_clusters": self.n_clusters,
            "is_fitted": self.is_fitted
        }

        with open(path, 'wb') as f:
            pickle.dump(model_data, f)

        logger.info(f"Segmentation model saved to {path}")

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

        self.kmeans = model_data["kmeans"]
        self.scaler = model_data["scaler"]
        self.feature_names = model_data["feature_names"]
        self.segment_labels = model_data["segment_labels"]
        self.n_clusters = model_data["n_clusters"]
        self.is_fitted = model_data["is_fitted"]

        logger.info(f"Segmentation model loaded from {path}")
        logger.info(f"Model has {self.n_clusters} segments")

    def get_stats(self) -> Dict:
        """Get model statistics."""
        if not self.is_fitted:
            return {
                "is_fitted": False,
                "n_clusters": self.n_clusters
            }

        return {
            "is_fitted": True,
            "n_clusters": self.n_clusters,
            "n_features": len(self.feature_names),
            "feature_names": self.feature_names,
            "segment_labels": self.segment_labels,
            "inertia": float(self.kmeans.inertia_)
        }


# Global instance (lazy loaded)
_segmentation_model: Optional[CustomerSegmentation] = None


def get_segmentation_model() -> CustomerSegmentation:
    """Get or create global segmentation model instance."""
    global _segmentation_model

    if _segmentation_model is None:
        _segmentation_model = CustomerSegmentation(n_clusters=5)

        # Try to load pre-trained model
        from app.config import settings
        model_path = Path(settings.model_path) / "segmentation" / "kmeans.pkl"

        if model_path.exists():
            try:
                _segmentation_model.load(str(model_path))
                logger.info("Loaded pre-trained segmentation model")
            except Exception as e:
                logger.warning(f"Failed to load segmentation model: {e}")

    return _segmentation_model
