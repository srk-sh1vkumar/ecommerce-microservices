"""
User Feature Extraction for Segmentation and Churn Prediction.

Extracts behavioral features from user purchase history and interactions.
"""

import numpy as np
from typing import Dict, List, Optional
from datetime import datetime, timedelta
from motor.motor_asyncio import AsyncIOMotorDatabase
import logging

logger = logging.getLogger(__name__)


class UserFeatureExtractor:
    """
    Extract user behavioral features for ML models.

    Features extracted:
    - Purchase frequency (orders per month)
    - Average order value (AOV)
    - Total revenue (lifetime value)
    - Recency (days since last purchase)
    - Category preferences (top 3 categories)
    - Cart abandonment rate
    - Average items per order
    - Days as customer (tenure)
    - Purchase trend (increasing/decreasing)
    """

    def __init__(self, db: AsyncIOMotorDatabase):
        """
        Initialize feature extractor.

        Args:
            db: MongoDB database instance
        """
        self.db = db
        self.orders_collection = db.orders
        self.behaviors_collection = db.user_behaviors
        self.products_collection = db.products

    async def extract_features(
        self,
        user_email: str,
        reference_date: Optional[datetime] = None
    ) -> Dict[str, float]:
        """
        Extract all features for a user.

        Args:
            user_email: User email
            reference_date: Date to compute features relative to (default: now)

        Returns:
            Dictionary of feature name -> value
        """
        if reference_date is None:
            reference_date = datetime.utcnow()

        # Get user's order history
        orders = await self.orders_collection.find(
            {"userEmail": user_email}
        ).to_list(length=None)

        if not orders:
            # User has no orders - return default features for cold start
            return self._get_default_features()

        # Get user behaviors (cart adds, views)
        behaviors = await self.behaviors_collection.find(
            {"userEmail": user_email}
        ).to_list(length=None)

        # Extract features
        features = {}

        # Purchase features
        features.update(self._extract_purchase_features(orders, reference_date))

        # Recency features
        features.update(self._extract_recency_features(orders, reference_date))

        # Category preference features
        features.update(await self._extract_category_features(orders))

        # Behavioral features
        features.update(self._extract_behavior_features(behaviors, orders))

        # Trend features
        features.update(self._extract_trend_features(orders, reference_date))

        return features

    def _extract_purchase_features(
        self,
        orders: List[Dict],
        reference_date: datetime
    ) -> Dict[str, float]:
        """Extract purchase-related features."""
        total_orders = len(orders)

        # Calculate total revenue
        total_revenue = sum(order.get("totalAmount", 0) for order in orders)

        # Average order value
        aov = total_revenue / total_orders if total_orders > 0 else 0

        # Calculate tenure (days as customer)
        order_dates = [order.get("createdAt") for order in orders if order.get("createdAt")]
        if order_dates:
            first_order = min(order_dates)
            tenure_days = (reference_date - first_order).days
        else:
            tenure_days = 0

        # Purchase frequency (orders per month)
        if tenure_days > 0:
            purchase_frequency = (total_orders / tenure_days) * 30
        else:
            purchase_frequency = 0

        # Average items per order
        total_items = sum(len(order.get("items", [])) for order in orders)
        avg_items_per_order = total_items / total_orders if total_orders > 0 else 0

        return {
            "total_orders": float(total_orders),
            "total_revenue": float(total_revenue),
            "average_order_value": float(aov),
            "purchase_frequency": float(purchase_frequency),
            "avg_items_per_order": float(avg_items_per_order),
            "tenure_days": float(tenure_days)
        }

    def _extract_recency_features(
        self,
        orders: List[Dict],
        reference_date: datetime
    ) -> Dict[str, float]:
        """Extract recency-related features."""
        order_dates = [order.get("createdAt") for order in orders if order.get("createdAt")]

        if not order_dates:
            return {
                "days_since_last_purchase": 999.0,
                "days_since_first_purchase": 0.0
            }

        last_purchase = max(order_dates)
        first_purchase = min(order_dates)

        days_since_last = (reference_date - last_purchase).days
        days_since_first = (reference_date - first_purchase).days

        return {
            "days_since_last_purchase": float(days_since_last),
            "days_since_first_purchase": float(days_since_first)
        }

    async def _extract_category_features(
        self,
        orders: List[Dict]
    ) -> Dict[str, float]:
        """Extract category preference features."""
        # Count purchases by category
        category_counts = {}

        for order in orders:
            items = order.get("items", [])
            for item in items:
                product_id = item.get("productId")
                if product_id:
                    # Fetch product to get category
                    product = await self.products_collection.find_one({"_id": product_id})
                    if product:
                        category = product.get("category", "Unknown")
                        category_counts[category] = category_counts.get(category, 0) + 1

        # Get top 3 categories
        top_categories = sorted(category_counts.items(), key=lambda x: x[1], reverse=True)[:3]

        # One-hot encode top categories (simplified - in production, use proper encoding)
        features = {
            "category_diversity": float(len(category_counts)),
            "top_category_count": float(top_categories[0][1]) if top_categories else 0.0
        }

        return features

    def _extract_behavior_features(
        self,
        behaviors: List[Dict],
        orders: List[Dict]
    ) -> Dict[str, float]:
        """Extract behavioral features (cart abandonment, etc.)."""
        # Count behavior types
        view_count = sum(1 for b in behaviors if b.get("action") == "VIEW")
        cart_add_count = sum(1 for b in behaviors if b.get("action") == "ADD_TO_CART")
        purchase_count = len(orders)

        # Cart abandonment rate
        if cart_add_count > 0:
            abandonment_rate = 1 - (purchase_count / cart_add_count)
        else:
            abandonment_rate = 0

        # View to purchase conversion rate
        if view_count > 0:
            conversion_rate = purchase_count / view_count
        else:
            conversion_rate = 0

        return {
            "view_count": float(view_count),
            "cart_add_count": float(cart_add_count),
            "cart_abandonment_rate": float(max(0, min(1, abandonment_rate))),
            "view_to_purchase_rate": float(max(0, min(1, conversion_rate)))
        }

    def _extract_trend_features(
        self,
        orders: List[Dict],
        reference_date: datetime
    ) -> Dict[str, float]:
        """Extract purchase trend features."""
        # Split orders into recent (last 30 days) and previous (30-60 days)
        recent_cutoff = reference_date - timedelta(days=30)
        previous_cutoff = reference_date - timedelta(days=60)

        recent_orders = [
            o for o in orders
            if o.get("createdAt") and o["createdAt"] >= recent_cutoff
        ]
        previous_orders = [
            o for o in orders
            if o.get("createdAt") and previous_cutoff <= o["createdAt"] < recent_cutoff
        ]

        recent_count = len(recent_orders)
        previous_count = len(previous_orders)

        # Purchase trend (positive = increasing, negative = decreasing)
        if previous_count > 0:
            trend = (recent_count - previous_count) / previous_count
        else:
            trend = 0

        return {
            "recent_order_count": float(recent_count),
            "previous_order_count": float(previous_count),
            "purchase_trend": float(trend)
        }

    def _get_default_features(self) -> Dict[str, float]:
        """Return default features for users with no history."""
        return {
            "total_orders": 0.0,
            "total_revenue": 0.0,
            "average_order_value": 0.0,
            "purchase_frequency": 0.0,
            "avg_items_per_order": 0.0,
            "tenure_days": 0.0,
            "days_since_last_purchase": 999.0,
            "days_since_first_purchase": 0.0,
            "category_diversity": 0.0,
            "top_category_count": 0.0,
            "view_count": 0.0,
            "cart_add_count": 0.0,
            "cart_abandonment_rate": 0.0,
            "view_to_purchase_rate": 0.0,
            "recent_order_count": 0.0,
            "previous_order_count": 0.0,
            "purchase_trend": 0.0
        }

    async def extract_batch_features(
        self,
        user_emails: List[str],
        reference_date: Optional[datetime] = None
    ) -> Dict[str, Dict[str, float]]:
        """
        Extract features for multiple users in batch.

        Args:
            user_emails: List of user emails
            reference_date: Reference date for feature extraction

        Returns:
            Dictionary mapping user_email -> features
        """
        results = {}

        for user_email in user_emails:
            try:
                features = await self.extract_features(user_email, reference_date)
                results[user_email] = features
            except Exception as e:
                logger.error(f"Failed to extract features for {user_email}: {e}")
                results[user_email] = self._get_default_features()

        return results

    def features_to_array(
        self,
        features: Dict[str, float],
        feature_names: Optional[List[str]] = None
    ) -> np.ndarray:
        """
        Convert feature dictionary to numpy array.

        Args:
            features: Dictionary of features
            feature_names: Ordered list of feature names (optional)

        Returns:
            Numpy array of feature values
        """
        if feature_names is None:
            # Use default order
            feature_names = [
                "total_orders",
                "total_revenue",
                "average_order_value",
                "purchase_frequency",
                "avg_items_per_order",
                "tenure_days",
                "days_since_last_purchase",
                "days_since_first_purchase",
                "category_diversity",
                "top_category_count",
                "view_count",
                "cart_add_count",
                "cart_abandonment_rate",
                "view_to_purchase_rate",
                "recent_order_count",
                "previous_order_count",
                "purchase_trend"
            ]

        return np.array([features.get(name, 0.0) for name in feature_names])
