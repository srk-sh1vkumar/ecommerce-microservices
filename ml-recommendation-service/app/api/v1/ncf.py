"""
NCF (Neural Collaborative Filtering) REST API Endpoints.

Provides endpoints for NCF-based product recommendations.
"""

from fastapi import APIRouter, HTTPException, Depends
from pydantic import BaseModel, Field
from typing import List, Optional
import logging
import time

from app.models.ncf.predictor import ncf_predictor
from app.db.redis import get_redis
from app.db.mongodb import get_database

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/ncf", tags=["NCF Recommendations"])


# Request/Response Models
class NCFPredictionRequest(BaseModel):
    """Request model for NCF predictions."""
    user_email: str = Field(..., description="User email address")
    candidate_product_ids: Optional[List[str]] = Field(
        None,
        description="Optional list of candidate products (if None, use all products)"
    )
    top_k: int = Field(10, ge=1, le=100, description="Number of recommendations to return")
    use_cache: bool = Field(True, description="Whether to use Redis cache")

    class Config:
        json_schema_extra = {
            "example": {
                "user_email": "user@example.com",
                "candidate_product_ids": ["prod1", "prod2", "prod3"],
                "top_k": 10,
                "use_cache": True
            }
        }


class RecommendedItem(BaseModel):
    """A single recommended product with score."""
    product_id: str = Field(..., description="Product ID")
    score: float = Field(..., ge=0.0, le=1.0, description="Prediction score (0-1)")
    reason: str = Field(..., description="Explanation of why this was recommended")


class NCFPredictionResponse(BaseModel):
    """Response model for NCF predictions."""
    recommendations: List[RecommendedItem] = Field(..., description="List of recommended products")
    model_version: str = Field(..., description="NCF model version")
    latency_ms: float = Field(..., description="Request latency in milliseconds")
    cache_hit: bool = Field(..., description="Whether response was served from cache")

    class Config:
        json_schema_extra = {
            "example": {
                "recommendations": [
                    {
                        "product_id": "prod123",
                        "score": 0.89,
                        "reason": "NCF prediction (v1.0)"
                    }
                ],
                "model_version": "v1.0",
                "latency_ms": 45.2,
                "cache_hit": False
            }
        }


class NCFScoreRequest(BaseModel):
    """Request for predicting score of a specific user-product pair."""
    user_email: str = Field(..., description="User email address")
    product_id: str = Field(..., description="Product ID")


class NCFScoreResponse(BaseModel):
    """Response for single score prediction."""
    user_email: str
    product_id: str
    score: float = Field(..., ge=0.0, le=1.0, description="Prediction score")
    model_version: str


@router.post("/predict", response_model=NCFPredictionResponse)
async def predict_recommendations(
    request: NCFPredictionRequest,
    redis_cache = Depends(get_redis),
    db = Depends(get_database)
):
    """
    Get NCF-based product recommendations for a user.

    **Algorithm:** Neural Collaborative Filtering with dual-path architecture (GMF + MLP)

    **Use case:** Personalized product recommendations based on collaborative filtering

    **Returns:** Top-K products ranked by predicted interaction probability
    """
    start_time = time.time()

    # Ensure predictor is initialized with dependencies
    if ncf_predictor.redis_cache is None:
        ncf_predictor.redis_cache = redis_cache

    # Lazy load model on first request
    if not ncf_predictor.model_loaded:
        logger.info("NCF model not loaded, attempting to load...")
        success = ncf_predictor.load_model()
        if not success:
            raise HTTPException(
                status_code=503,
                detail="NCF model not available. Please train the model first."
            )

    # Get recommendations
    try:
        recommendations = await ncf_predictor.predict_top_k(
            user_email=request.user_email,
            candidate_product_ids=request.candidate_product_ids,
            top_k=request.top_k,
            use_cache=request.use_cache
        )
    except Exception as e:
        logger.error(f"NCF prediction failed: {e}")
        raise HTTPException(status_code=500, detail=f"Prediction failed: {str(e)}")

    if not recommendations:
        # Handle cold start or no valid candidates
        raise HTTPException(
            status_code=404,
            detail=f"No recommendations found for user {request.user_email}. User may not be in training data."
        )

    latency_ms = (time.time() - start_time) * 1000

    # Check if response was cached (if latency < 10ms, likely cached)
    cache_hit = latency_ms < 10.0 and request.use_cache

    response = NCFPredictionResponse(
        recommendations=[RecommendedItem(**item) for item in recommendations],
        model_version=ncf_predictor.model_version,
        latency_ms=round(latency_ms, 2),
        cache_hit=cache_hit
    )

    logger.info(
        f"NCF prediction: user={request.user_email}, "
        f"results={len(recommendations)}, "
        f"latency={latency_ms:.1f}ms, "
        f"cache_hit={cache_hit}"
    )

    return response


@router.post("/score", response_model=NCFScoreResponse)
async def predict_score(
    request: NCFScoreRequest,
    redis_cache = Depends(get_redis)
):
    """
    Predict interaction score for a specific user-product pair.

    **Use case:** Evaluate likelihood of user interacting with a specific product

    **Returns:** Prediction score (0-1) where higher = more likely to interact
    """
    # Ensure predictor is initialized
    if ncf_predictor.redis_cache is None:
        ncf_predictor.redis_cache = redis_cache

    if not ncf_predictor.model_loaded:
        ncf_predictor.load_model()
        if not ncf_predictor.model_loaded:
            raise HTTPException(status_code=503, detail="NCF model not available")

    # Predict score
    score = await ncf_predictor.predict_score(
        user_email=request.user_email,
        product_id=request.product_id
    )

    if score is None:
        raise HTTPException(
            status_code=404,
            detail=f"User or product not found in training data"
        )

    return NCFScoreResponse(
        user_email=request.user_email,
        product_id=request.product_id,
        score=score,
        model_version=ncf_predictor.model_version
    )


@router.get("/similar/{product_id}")
async def get_similar_products(
    product_id: str,
    top_k: int = 10
):
    """
    Find similar products based on NCF product embeddings.

    **Algorithm:** Cosine similarity of product embeddings

    **Use case:** "Customers who liked this also liked..." recommendations
    """
    if not ncf_predictor.model_loaded:
        ncf_predictor.load_model()
        if not ncf_predictor.model_loaded:
            raise HTTPException(status_code=503, detail="NCF model not available")

    similar = ncf_predictor.get_similar_products(product_id, top_k)

    if not similar:
        raise HTTPException(
            status_code=404,
            detail=f"Product {product_id} not found in training data"
        )

    return {
        "product_id": product_id,
        "similar_products": [
            {"product_id": pid, "similarity_score": score}
            for pid, score in similar
        ],
        "model_version": ncf_predictor.model_version
    }


@router.get("/stats")
async def get_ncf_stats():
    """
    Get NCF model statistics.

    **Returns:** Model metadata, number of users/products, cache status
    """
    stats = ncf_predictor.get_stats()
    return {
        "ncf_stats": stats,
        "status": "ready" if stats["model_loaded"] else "not_loaded"
    }


@router.post("/reload")
async def reload_model():
    """
    Reload NCF model from disk.

    **Use case:** Reload model after retraining without restarting service
    """
    logger.info("Reloading NCF model...")
    success = ncf_predictor.load_model()

    if success:
        return {
            "status": "success",
            "message": "NCF model reloaded successfully",
            "stats": ncf_predictor.get_stats()
        }
    else:
        raise HTTPException(
            status_code=503,
            detail="Failed to reload NCF model. Check logs for details."
        )
