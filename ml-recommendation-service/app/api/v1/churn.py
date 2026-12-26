"""
Customer Churn Prediction REST API Endpoints.

Provides churn risk prediction and retention recommendations.
"""

from fastapi import APIRouter, HTTPException, Depends
from pydantic import BaseModel, Field
from typing import List, Dict, Optional
import logging
import time

from app.models.churn.model import get_churn_model
from app.data.transformers.user_features import UserFeatureExtractor
from app.db.mongodb import get_database

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/churn", tags=["Churn Prediction"])


# Request/Response Models
class ChurnPredictionRequest(BaseModel):
    """Request model for churn prediction."""
    user_email: str = Field(..., description="User email")

    class Config:
        json_schema_extra = {
            "example": {
                "user_email": "user@example.com"
            }
        }


class BatchChurnPredictionRequest(BaseModel):
    """Request model for batch churn prediction."""
    user_emails: List[str] = Field(..., description="List of user emails", max_length=100)
    min_risk_level: Optional[str] = Field(
        None,
        description="Filter results by minimum risk level (low, medium, high)"
    )

    class Config:
        json_schema_extra = {
            "example": {
                "user_emails": ["user1@example.com", "user2@example.com"],
                "min_risk_level": "medium"
            }
        }


class ChurnPredictionResponse(BaseModel):
    """Response model for churn prediction."""
    user_email: str
    churn_probability: float = Field(..., ge=0.0, le=1.0, description="Probability of churning (0-1)")
    will_churn: bool = Field(..., description="Binary churn prediction")
    risk_level: str = Field(..., description="Risk level (very_low, low, medium, high)")
    risk_factors: List[str] = Field(..., description="Key factors contributing to churn risk")
    recommendations: List[str] = Field(..., description="Retention recommendations")
    user_features: Dict[str, float] = Field(..., description="User's feature values")
    latency_ms: float

    class Config:
        json_schema_extra = {
            "example": {
                "user_email": "user@example.com",
                "churn_probability": 0.72,
                "will_churn": True,
                "risk_level": "high",
                "risk_factors": [
                    "No purchase in 75 days",
                    "Purchase frequency declining",
                    "High cart abandonment (80%)"
                ],
                "recommendations": [
                    "Send personalized offer to high-value customer",
                    "Launch win-back email campaign"
                ],
                "user_features": {
                    "days_since_last_purchase": 75,
                    "purchase_trend": -0.6
                },
                "latency_ms": 38.5
            }
        }


class BatchChurnPredictionResponse(BaseModel):
    """Response model for batch churn prediction."""
    results: List[Dict] = Field(..., description="Churn predictions for each user")
    total_users: int = Field(..., description="Total users processed")
    high_risk_count: int = Field(..., description="Number of high-risk users")
    medium_risk_count: int = Field(..., description="Number of medium-risk users")
    low_risk_count: int = Field(..., description="Number of low-risk users")
    latency_ms: float


class AtRiskUsersResponse(BaseModel):
    """Response model for at-risk users list."""
    at_risk_users: List[Dict] = Field(..., description="List of at-risk users")
    total_count: int = Field(..., description="Total at-risk users found")
    min_risk_level: str = Field(..., description="Minimum risk level filter applied")


class ModelStatsResponse(BaseModel):
    """Response model for model statistics."""
    is_fitted: bool
    n_features: Optional[int] = None
    feature_names: Optional[List[str]] = None
    churn_threshold_days: int
    risk_thresholds: Optional[Dict[str, float]] = None
    feature_importance: Optional[Dict[str, float]] = None


@router.post("/predict", response_model=ChurnPredictionResponse)
async def predict_churn_risk(
    request: ChurnPredictionRequest,
    db = Depends(get_database)
):
    """
    Predict churn risk for a customer.

    **Algorithm:** XGBoost classification on behavioral features

    **Use case:** "Is this customer at risk of churning?"

    **Returns:** Churn probability, risk level, risk factors, and retention recommendations
    """
    start_time = time.time()

    # Get churn model
    model = get_churn_model()

    if not model.is_fitted:
        raise HTTPException(
            status_code=503,
            detail="Churn model not trained. Run training pipeline first."
        )

    try:
        # Extract user features
        extractor = UserFeatureExtractor(db)
        features = await extractor.extract_features(request.user_email)

        # Predict churn
        prediction = model.predict_single(features)

        latency_ms = (time.time() - start_time) * 1000

        response = ChurnPredictionResponse(
            user_email=request.user_email,
            churn_probability=prediction["churn_probability"],
            will_churn=prediction["will_churn"],
            risk_level=prediction["risk_level"],
            risk_factors=prediction["risk_factors"],
            recommendations=prediction["recommendations"],
            user_features=features,
            latency_ms=round(latency_ms, 2)
        )

        logger.info(
            f"Churn prediction for {request.user_email}: "
            f"{prediction['churn_probability']:.2%} ({prediction['risk_level']}) "
            f"in {latency_ms:.1f}ms"
        )

        return response

    except Exception as e:
        logger.error(f"Churn prediction failed for {request.user_email}: {e}")
        raise HTTPException(status_code=500, detail=f"Churn prediction failed: {str(e)}")


@router.post("/predict/batch", response_model=BatchChurnPredictionResponse)
async def predict_churn_risk_batch(
    request: BatchChurnPredictionRequest,
    db = Depends(get_database)
):
    """
    Predict churn risk for multiple customers.

    **Algorithm:** XGBoost classification (batch prediction)

    **Use case:** "Find all customers at risk of churning"

    **Returns:** Churn predictions for all users with risk segmentation
    """
    start_time = time.time()

    # Get churn model
    model = get_churn_model()

    if not model.is_fitted:
        raise HTTPException(
            status_code=503,
            detail="Churn model not trained. Run training pipeline first."
        )

    try:
        # Extract features and predict for all users
        extractor = UserFeatureExtractor(db)
        results = []

        high_risk_count = 0
        medium_risk_count = 0
        low_risk_count = 0

        for user_email in request.user_emails:
            try:
                features = await extractor.extract_features(user_email)
                prediction = model.predict_single(features)

                # Count by risk level
                if prediction["risk_level"] == "high":
                    high_risk_count += 1
                elif prediction["risk_level"] == "medium":
                    medium_risk_count += 1
                else:
                    low_risk_count += 1

                # Apply risk level filter if specified
                if request.min_risk_level:
                    risk_levels = ["very_low", "low", "medium", "high"]
                    min_level_idx = risk_levels.index(request.min_risk_level)
                    user_level_idx = risk_levels.index(prediction["risk_level"])

                    if user_level_idx < min_level_idx:
                        continue  # Skip users below minimum risk level

                results.append({
                    "user_email": user_email,
                    "churn_probability": prediction["churn_probability"],
                    "risk_level": prediction["risk_level"],
                    "risk_factors": prediction["risk_factors"],
                    "recommendations": prediction["recommendations"]
                })

            except Exception as e:
                logger.warning(f"Failed to predict churn for {user_email}: {e}")
                # Continue with other users

        latency_ms = (time.time() - start_time) * 1000

        response = BatchChurnPredictionResponse(
            results=results,
            total_users=len(results),
            high_risk_count=high_risk_count,
            medium_risk_count=medium_risk_count,
            low_risk_count=low_risk_count,
            latency_ms=round(latency_ms, 2)
        )

        logger.info(
            f"Batch churn prediction: {len(results)} users "
            f"({high_risk_count} high, {medium_risk_count} medium, {low_risk_count} low) "
            f"in {latency_ms:.1f}ms"
        )

        return response

    except Exception as e:
        logger.error(f"Batch churn prediction failed: {e}")
        raise HTTPException(status_code=500, detail=f"Batch churn prediction failed: {str(e)}")


@router.get("/at-risk", response_model=AtRiskUsersResponse)
async def get_at_risk_users(
    min_risk_level: str = "medium",
    limit: int = 100,
    db = Depends(get_database)
):
    """
    Get list of all at-risk customers.

    **Use case:** "Show me all customers at risk of churning"

    **Returns:** List of at-risk users with churn scores and recommendations
    """
    start_time = time.time()

    # Get churn model
    model = get_churn_model()

    if not model.is_fitted:
        raise HTTPException(
            status_code=503,
            detail="Churn model not trained. Run training pipeline first."
        )

    try:
        # Get all users from database (in production, this should be paginated)
        orders_collection = db.orders
        users = await orders_collection.distinct("userEmail")

        # Limit to specified number
        users = users[:limit]

        # Predict churn for all users
        extractor = UserFeatureExtractor(db)
        at_risk_users = []

        for user_email in users:
            try:
                features = await extractor.extract_features(user_email)
                prediction = model.predict_single(features)

                # Filter by risk level
                risk_levels = ["very_low", "low", "medium", "high"]
                min_level_idx = risk_levels.index(min_risk_level)
                user_level_idx = risk_levels.index(prediction["risk_level"])

                if user_level_idx >= min_level_idx:
                    at_risk_users.append({
                        "user_email": user_email,
                        "churn_probability": prediction["churn_probability"],
                        "risk_level": prediction["risk_level"],
                        "risk_factors": prediction["risk_factors"],
                        "recommendations": prediction["recommendations"]
                    })

            except Exception as e:
                logger.warning(f"Failed to check {user_email}: {e}")

        # Sort by churn probability (descending)
        at_risk_users.sort(key=lambda x: x["churn_probability"], reverse=True)

        latency_ms = (time.time() - start_time) * 1000

        logger.info(
            f"Found {len(at_risk_users)} at-risk users "
            f"(min level: {min_risk_level}) in {latency_ms:.1f}ms"
        )

        return AtRiskUsersResponse(
            at_risk_users=at_risk_users,
            total_count=len(at_risk_users),
            min_risk_level=min_risk_level
        )

    except Exception as e:
        logger.error(f"Failed to get at-risk users: {e}")
        raise HTTPException(status_code=500, detail=f"Failed to get at-risk users: {str(e)}")


@router.get("/stats", response_model=ModelStatsResponse)
async def get_model_stats():
    """
    Get churn model statistics.

    **Returns:** Model info, features used, feature importance
    """
    model = get_churn_model()
    stats = model.get_stats()

    return ModelStatsResponse(**stats)
