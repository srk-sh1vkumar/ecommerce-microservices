"""
Sequence-Based Recommendations REST API Endpoints.

Provides LSTM/GRU-based next product predictions from browsing sequences.
"""

from fastapi import APIRouter, HTTPException, Depends, Query
from pydantic import BaseModel, Field
from typing import List, Optional
from enum import Enum
import logging
import time

from app.models.sequence.predictor import lstm_predictor, gru_predictor
from app.db.redis import get_redis
from app.db.mongodb import get_database

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/sequence", tags=["Sequence Recommendations"])


# Model type enum
class ModelType(str, Enum):
    LSTM = "lstm"
    GRU = "gru"


# Request/Response Models
class SequencePredictionRequest(BaseModel):
    """Request model for sequence predictions."""
    user_email: str = Field(..., description="User email address")
    product_history: List[str] = Field(
        ...,
        description="List of product IDs in browsing order (most recent last)",
        min_items=1,
        max_items=100
    )
    top_k: int = Field(5, ge=1, le=50, description="Number of recommendations to return")
    model_type: ModelType = Field(ModelType.LSTM, description="Model type: 'lstm' or 'gru'")
    use_cache: bool = Field(True, description="Whether to use Redis cache")

    class Config:
        json_schema_extra = {
            "example": {
                "user_email": "user@example.com",
                "product_history": ["prod1", "prod2", "prod3", "prod4", "prod5"],
                "top_k": 5,
                "model_type": "lstm",
                "use_cache": True
            }
        }


class RecommendedItem(BaseModel):
    """A single recommended product with score."""
    product_id: str = Field(..., description="Product ID")
    score: float = Field(..., ge=0.0, le=1.0, description="Prediction probability")
    reason: str = Field(..., description="Explanation")


class SequencePredictionResponse(BaseModel):
    """Response model for sequence predictions."""
    recommendations: List[RecommendedItem] = Field(..., description="Recommended next products")
    model_type: str = Field(..., description="Model used (lstm/gru)")
    model_version: str = Field(..., description="Model version")
    latency_ms: float = Field(..., description="Request latency in milliseconds")
    sequence_length: int = Field(..., description="Input sequence length")

    class Config:
        json_schema_extra = {
            "example": {
                "recommendations": [
                    {
                        "product_id": "prod123",
                        "score": 0.34,
                        "reason": "LSTM sequence prediction (v1.0)"
                    }
                ],
                "model_type": "lstm",
                "model_version": "v1.0",
                "latency_ms": 12.5,
                "sequence_length": 5
            }
        }


@router.post("/predict", response_model=SequencePredictionResponse)
async def predict_next_products(
    request: SequencePredictionRequest,
    redis_cache = Depends(get_redis),
    db = Depends(get_database)
):
    """
    Predict next products from browsing sequence (LSTM/GRU).

    **Algorithm:** Recurrent neural networks (LSTM or GRU) trained on temporal sequences

    **Use case:** "Users who viewed A, B, C are likely to view D next"

    **Input:** Sequence of recently viewed products (in order)

    **Returns:** Top-K most likely next products
    """
    start_time = time.time()

    # Select predictor
    predictor = lstm_predictor if request.model_type == ModelType.LSTM else gru_predictor

    # Ensure predictor is initialized
    if predictor.redis_cache is None:
        predictor.redis_cache = redis_cache

    # Lazy load model
    if not predictor.model_loaded:
        logger.info(f"Sequence model ({request.model_type}) not loaded, attempting to load...")
        success = predictor.load_model()
        if not success:
            raise HTTPException(
                status_code=503,
                detail=f"Sequence model ({request.model_type}) not available. Please train the model first."
            )

    # Get predictions
    try:
        recommendations = await predictor.predict_next(
            user_email=request.user_email,
            product_history=request.product_history,
            top_k=request.top_k,
            use_cache=request.use_cache
        )
    except Exception as e:
        logger.error(f"Sequence prediction failed: {e}")
        raise HTTPException(status_code=500, detail=f"Prediction failed: {str(e)}")

    if not recommendations:
        raise HTTPException(
            status_code=404,
            detail=f"No recommendations found. Products may not be in training vocabulary."
        )

    latency_ms = (time.time() - start_time) * 1000

    response = SequencePredictionResponse(
        recommendations=[RecommendedItem(**item) for item in recommendations],
        model_type=request.model_type.value,
        model_version=predictor.model_version,
        latency_ms=round(latency_ms, 2),
        sequence_length=len(request.product_history)
    )

    logger.info(
        f"Sequence prediction: model={request.model_type}, "
        f"seq_len={len(request.product_history)}, "
        f"results={len(recommendations)}, "
        f"latency={latency_ms:.1f}ms"
    )

    return response


@router.get("/stats")
async def get_sequence_stats(
    model_type: ModelType = Query(ModelType.LSTM, description="Model type to query")
):
    """
    Get sequence model statistics.

    **Returns:** Model metadata, vocabulary size, sequence length, cache status
    """
    predictor = lstm_predictor if model_type == ModelType.LSTM else gru_predictor
    stats = predictor.get_stats()

    return {
        "sequence_stats": stats,
        "status": "ready" if stats["model_loaded"] else "not_loaded"
    }


@router.post("/reload")
async def reload_model(
    model_type: ModelType = Query(ModelType.LSTM, description="Model type to reload")
):
    """
    Reload sequence model from disk.

    **Use case:** Reload model after retraining without restarting service
    """
    predictor = lstm_predictor if model_type == ModelType.LSTM else gru_predictor

    logger.info(f"Reloading sequence model ({model_type})...")
    success = predictor.load_model()

    if success:
        return {
            "status": "success",
            "message": f"Sequence model ({model_type}) reloaded successfully",
            "stats": predictor.get_stats()
        }
    else:
        raise HTTPException(
            status_code=503,
            detail=f"Failed to reload sequence model ({model_type}). Check logs."
        )


@router.get("/compare")
async def compare_models(
    product_history: List[str] = Query(..., description="Product history sequence"),
    top_k: int = Query(5, ge=1, le=20, description="Number of predictions")
):
    """
    Compare LSTM vs GRU predictions side-by-side.

    **Use case:** Evaluate which model performs better for a given sequence

    **Returns:** Predictions from both models
    """
    # Get LSTM predictions
    lstm_recs = []
    if lstm_predictor.model_loaded:
        try:
            lstm_recs = await lstm_predictor.predict_next(
                user_email="compare",
                product_history=product_history,
                top_k=top_k,
                use_cache=False
            )
        except Exception as e:
            logger.warning(f"LSTM prediction failed: {e}")

    # Get GRU predictions
    gru_recs = []
    if gru_predictor.model_loaded:
        try:
            gru_recs = await gru_predictor.predict_next(
                user_email="compare",
                product_history=product_history,
                top_k=top_k,
                use_cache=False
            )
        except Exception as e:
            logger.warning(f"GRU prediction failed: {e}")

    return {
        "input_sequence": product_history,
        "lstm_predictions": lstm_recs,
        "gru_predictions": gru_recs,
        "lstm_loaded": lstm_predictor.model_loaded,
        "gru_loaded": gru_predictor.model_loaded
    }
