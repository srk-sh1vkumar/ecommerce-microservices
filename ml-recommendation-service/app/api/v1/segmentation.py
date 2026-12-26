"""
Customer Segmentation REST API Endpoints.

Provides clustering-based customer segmentation for targeted marketing.
"""

from fastapi import APIRouter, HTTPException, Depends
from pydantic import BaseModel, Field
from typing import List, Dict, Optional
import logging
import time

from app.models.segmentation.kmeans import get_segmentation_model
from app.data.transformers.user_features import UserFeatureExtractor
from app.db.mongodb import get_database

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/segmentation", tags=["Customer Segmentation"])


# Request/Response Models
class SegmentationRequest(BaseModel):
    """Request model for customer segmentation."""
    user_email: str = Field(..., description="User email")

    class Config:
        json_schema_extra = {
            "example": {
                "user_email": "user@example.com"
            }
        }


class BatchSegmentationRequest(BaseModel):
    """Request model for batch segmentation."""
    user_emails: List[str] = Field(..., description="List of user emails", max_length=100)

    class Config:
        json_schema_extra = {
            "example": {
                "user_emails": ["user1@example.com", "user2@example.com"]
            }
        }


class SegmentProfile(BaseModel):
    """Profile of a customer segment."""
    segment_id: int = Field(..., description="Segment ID")
    segment_label: str = Field(..., description="Human-readable segment label")
    characteristics: Dict[str, float] = Field(..., description="Average characteristics of segment")


class SegmentationResponse(BaseModel):
    """Response model for segmentation prediction."""
    user_email: str
    segment_id: int = Field(..., description="Assigned segment ID")
    segment_label: str = Field(..., description="Segment label (e.g., 'Champions', 'At Risk')")
    segment_profile: SegmentProfile = Field(..., description="Segment characteristics")
    user_features: Dict[str, float] = Field(..., description="User's feature values")
    latency_ms: float

    class Config:
        json_schema_extra = {
            "example": {
                "user_email": "user@example.com",
                "segment_id": 0,
                "segment_label": "Champions",
                "segment_profile": {
                    "segment_id": 0,
                    "segment_label": "Champions",
                    "characteristics": {
                        "average_order_value": 250.0,
                        "purchase_frequency": 2.5
                    }
                },
                "user_features": {
                    "total_orders": 15,
                    "average_order_value": 280.0
                },
                "latency_ms": 45.2
            }
        }


class BatchSegmentationResponse(BaseModel):
    """Response model for batch segmentation."""
    results: List[Dict] = Field(..., description="Segmentation results for each user")
    total_users: int = Field(..., description="Total users processed")
    latency_ms: float


class AllSegmentsResponse(BaseModel):
    """Response model for all segments."""
    segments: List[SegmentProfile] = Field(..., description="All segment profiles")
    total_segments: int = Field(..., description="Total number of segments")
    model_status: str = Field(..., description="Model status (fitted/unfitted)")


class ModelStatsResponse(BaseModel):
    """Response model for model statistics."""
    is_fitted: bool
    n_clusters: int
    n_features: Optional[int] = None
    feature_names: Optional[List[str]] = None
    segment_labels: Optional[Dict[int, str]] = None


@router.post("/predict", response_model=SegmentationResponse)
async def predict_customer_segment(
    request: SegmentationRequest,
    db = Depends(get_database)
):
    """
    Predict customer segment for a user.

    **Algorithm:** K-Means clustering on behavioral features

    **Use case:** "Which customer segment does this user belong to?"

    **Returns:** Segment ID, label, profile, and user features
    """
    start_time = time.time()

    # Get segmentation model
    model = get_segmentation_model()

    if not model.is_fitted:
        raise HTTPException(
            status_code=503,
            detail="Segmentation model not trained. Run training pipeline first."
        )

    try:
        # Extract user features
        extractor = UserFeatureExtractor(db)
        features = await extractor.extract_features(request.user_email)

        # Predict segment
        segment_id, segment_label, segment_profile = model.predict_single(features)

        latency_ms = (time.time() - start_time) * 1000

        response = SegmentationResponse(
            user_email=request.user_email,
            segment_id=segment_id,
            segment_label=segment_label,
            segment_profile=SegmentProfile(**segment_profile),
            user_features=features,
            latency_ms=round(latency_ms, 2)
        )

        logger.info(f"Segmented user {request.user_email}: {segment_label} in {latency_ms:.1f}ms")

        return response

    except Exception as e:
        logger.error(f"Segmentation failed for {request.user_email}: {e}")
        raise HTTPException(status_code=500, detail=f"Segmentation failed: {str(e)}")


@router.post("/predict/batch", response_model=BatchSegmentationResponse)
async def predict_customer_segments_batch(
    request: BatchSegmentationRequest,
    db = Depends(get_database)
):
    """
    Predict customer segments for multiple users.

    **Algorithm:** K-Means clustering (batch prediction)

    **Use case:** "Segment all my customers for targeted campaigns"

    **Returns:** Segment assignments for all users
    """
    start_time = time.time()

    # Get segmentation model
    model = get_segmentation_model()

    if not model.is_fitted:
        raise HTTPException(
            status_code=503,
            detail="Segmentation model not trained. Run training pipeline first."
        )

    try:
        # Extract features for all users
        extractor = UserFeatureExtractor(db)
        results = []

        for user_email in request.user_emails:
            try:
                features = await extractor.extract_features(user_email)
                segment_id, segment_label, segment_profile = model.predict_single(features)

                results.append({
                    "user_email": user_email,
                    "segment_id": segment_id,
                    "segment_label": segment_label,
                    "segment_profile": segment_profile
                })

            except Exception as e:
                logger.warning(f"Failed to segment {user_email}: {e}")
                # Continue with other users

        latency_ms = (time.time() - start_time) * 1000

        response = BatchSegmentationResponse(
            results=results,
            total_users=len(results),
            latency_ms=round(latency_ms, 2)
        )

        logger.info(f"Batch segmented {len(results)} users in {latency_ms:.1f}ms")

        return response

    except Exception as e:
        logger.error(f"Batch segmentation failed: {e}")
        raise HTTPException(status_code=500, detail=f"Batch segmentation failed: {str(e)}")


@router.get("/segments", response_model=AllSegmentsResponse)
async def get_all_segments():
    """
    Get profiles for all customer segments.

    **Returns:** Characteristics of each segment (Champions, Loyal, At Risk, etc.)
    """
    model = get_segmentation_model()

    if not model.is_fitted:
        raise HTTPException(
            status_code=503,
            detail="Segmentation model not trained. Run training pipeline first."
        )

    try:
        segments = model.get_all_segments()

        return AllSegmentsResponse(
            segments=[SegmentProfile(**seg) for seg in segments],
            total_segments=len(segments),
            model_status="fitted"
        )

    except Exception as e:
        logger.error(f"Failed to get segments: {e}")
        raise HTTPException(status_code=500, detail=f"Failed to get segments: {str(e)}")


@router.get("/stats", response_model=ModelStatsResponse)
async def get_model_stats():
    """
    Get segmentation model statistics.

    **Returns:** Model info, features used, segment labels
    """
    model = get_segmentation_model()
    stats = model.get_stats()

    return ModelStatsResponse(**stats)
