"""
Visual Search REST API Endpoints.

Provides image-based product recommendations using CNN embeddings.
"""

from fastapi import APIRouter, HTTPException, Depends, UploadFile, File
from pydantic import BaseModel, Field, HttpUrl
from typing import List, Optional, Dict
import logging
import time

from app.models.visual.image_encoder import image_encoder
from app.models.visual.similarity import create_similarity_search
from app.db.mongodb import get_database

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/visual", tags=["Visual Search"])


# Request/Response Models
class VisualSearchByURLRequest(BaseModel):
    """Request model for visual search by image URL."""
    image_url: HttpUrl = Field(..., description="URL of the query image")
    top_k: int = Field(10, ge=1, le=50, description="Number of similar products to return")
    category_filter: Optional[str] = Field(None, description="Optional category filter")

    class Config:
        json_schema_extra = {
            "example": {
                "image_url": "https://example.com/product-image.jpg",
                "top_k": 10,
                "category_filter": "Electronics"
            }
        }


class VisualSearchByProductRequest(BaseModel):
    """Request model for visual search by product ID."""
    product_id: str = Field(..., description="Product ID to find similar products")
    top_k: int = Field(10, ge=1, le=50, description="Number of similar products to return")
    category_filter: Optional[str] = Field(None, description="Optional category filter")

    class Config:
        json_schema_extra = {
            "example": {
                "product_id": "prod123",
                "top_k": 10,
                "category_filter": None
            }
        }


class SimilarProduct(BaseModel):
    """A single similar product with similarity score."""
    product_id: str = Field(..., description="Product ID")
    similarity_score: float = Field(..., ge=0.0, le=1.0, description="Cosine similarity score (0-1)")
    image_url: Optional[str] = Field(None, description="Product image URL")
    metadata: Dict = Field(default_factory=dict, description="Product metadata")


class VisualSearchResponse(BaseModel):
    """Response model for visual search."""
    similar_products: List[SimilarProduct] = Field(..., description="List of visually similar products")
    total_results: int = Field(..., description="Number of results found")
    latency_ms: float = Field(..., description="Request latency in milliseconds")
    query_type: str = Field(..., description="Type of query (url, product_id, or upload)")

    class Config:
        json_schema_extra = {
            "example": {
                "similar_products": [
                    {
                        "product_id": "prod456",
                        "similarity_score": 0.92,
                        "image_url": "https://example.com/similar-product.jpg",
                        "metadata": {"category": "Electronics"}
                    }
                ],
                "total_results": 10,
                "latency_ms": 125.3,
                "query_type": "url"
            }
        }


class EmbeddingStatsResponse(BaseModel):
    """Response model for embedding statistics."""
    total_embeddings: int
    collection_name: str
    embedding_dim: int
    status: str


@router.post("/search/by-url", response_model=VisualSearchResponse)
async def search_by_image_url(
    request: VisualSearchByURLRequest,
    db = Depends(get_database)
):
    """
    Find visually similar products by image URL.

    **Algorithm:** MobileNetV2 CNN embeddings + cosine similarity

    **Use case:** "Find products that look like this image"

    **Input:** Image URL

    **Returns:** Top-K visually similar products
    """
    start_time = time.time()

    # Create similarity search instance
    similarity_search = create_similarity_search(db, image_encoder)

    # Build metadata filter
    filter_metadata = {}
    if request.category_filter:
        filter_metadata["category"] = request.category_filter

    # Search similar products
    try:
        results = await similarity_search.search_similar_by_image_url(
            image_url=str(request.image_url),
            top_k=request.top_k,
            filter_metadata=filter_metadata if filter_metadata else None
        )
    except Exception as e:
        logger.error(f"Visual search failed: {e}")
        raise HTTPException(status_code=500, detail=f"Visual search failed: {str(e)}")

    if not results:
        raise HTTPException(
            status_code=404,
            detail="No similar products found. Image may not be processable or no embeddings exist."
        )

    latency_ms = (time.time() - start_time) * 1000

    response = VisualSearchResponse(
        similar_products=[SimilarProduct(**item) for item in results],
        total_results=len(results),
        latency_ms=round(latency_ms, 2),
        query_type="url"
    )

    logger.info(f"Visual search by URL: {len(results)} results in {latency_ms:.1f}ms")

    return response


@router.post("/search/by-product", response_model=VisualSearchResponse)
async def search_by_product_id(
    request: VisualSearchByProductRequest,
    db = Depends(get_database)
):
    """
    Find visually similar products by product ID.

    **Algorithm:** Pre-computed embeddings + cosine similarity

    **Use case:** "Show me products that look like this one"

    **Input:** Product ID

    **Returns:** Top-K visually similar products
    """
    start_time = time.time()

    # Create similarity search instance
    similarity_search = create_similarity_search(db, image_encoder)

    # Build metadata filter
    filter_metadata = {}
    if request.category_filter:
        filter_metadata["category"] = request.category_filter

    # Search similar products
    try:
        results = await similarity_search.search_similar_by_product(
            product_id=request.product_id,
            top_k=request.top_k,
            filter_metadata=filter_metadata if filter_metadata else None
        )
    except Exception as e:
        logger.error(f"Visual search failed: {e}")
        raise HTTPException(status_code=500, detail=f"Visual search failed: {str(e)}")

    if not results:
        raise HTTPException(
            status_code=404,
            detail=f"No similar products found for product {request.product_id}. Product may not have embedding."
        )

    latency_ms = (time.time() - start_time) * 1000

    response = VisualSearchResponse(
        similar_products=[SimilarProduct(**item) for item in results],
        total_results=len(results),
        latency_ms=round(latency_ms, 2),
        query_type="product_id"
    )

    logger.info(f"Visual search by product: {len(results)} results in {latency_ms:.1f}ms")

    return response


@router.post("/search/by-upload", response_model=VisualSearchResponse)
async def search_by_uploaded_image(
    file: UploadFile = File(..., description="Image file to search"),
    top_k: int = 10,
    category_filter: Optional[str] = None,
    db = Depends(get_database)
):
    """
    Find visually similar products by uploading an image.

    **Algorithm:** MobileNetV2 CNN embeddings + cosine similarity

    **Use case:** "Upload a photo to find matching products"

    **Input:** Image file (JPEG, PNG, etc.)

    **Returns:** Top-K visually similar products
    """
    start_time = time.time()

    # Validate file type
    if not file.content_type or not file.content_type.startswith('image/'):
        raise HTTPException(status_code=400, detail="File must be an image")

    try:
        # Read image bytes
        image_bytes = await file.read()

        # Encode image to embedding
        import io
        from PIL import Image
        import numpy as np
        from tensorflow.keras.preprocessing import image as keras_image

        img = Image.open(io.BytesIO(image_bytes))
        if img.mode != 'RGB':
            img = img.convert('RGB')
        img = img.resize((224, 224), Image.Resampling.LANCZOS)
        img_array = keras_image.img_to_array(img)

        query_embedding = image_encoder.encode_image(img_array)

    except Exception as e:
        logger.error(f"Failed to process uploaded image: {e}")
        raise HTTPException(status_code=400, detail=f"Failed to process image: {str(e)}")

    # Create similarity search instance
    similarity_search = create_similarity_search(db, image_encoder)

    # Build metadata filter
    filter_metadata = {}
    if category_filter:
        filter_metadata["category"] = category_filter

    # Search similar products
    try:
        results = await similarity_search.search_similar_by_embedding(
            query_embedding=query_embedding,
            top_k=top_k,
            filter_metadata=filter_metadata if filter_metadata else None
        )
    except Exception as e:
        logger.error(f"Visual search failed: {e}")
        raise HTTPException(status_code=500, detail=f"Visual search failed: {str(e)}")

    if not results:
        raise HTTPException(
            status_code=404,
            detail="No similar products found. No embeddings may exist in database."
        )

    latency_ms = (time.time() - start_time) * 1000

    response = VisualSearchResponse(
        similar_products=[SimilarProduct(**item) for item in results],
        total_results=len(results),
        latency_ms=round(latency_ms, 2),
        query_type="upload"
    )

    logger.info(f"Visual search by upload: {len(results)} results in {latency_ms:.1f}ms")

    return response


@router.get("/stats", response_model=EmbeddingStatsResponse)
async def get_embedding_stats(db = Depends(get_database)):
    """
    Get visual search statistics.

    **Returns:** Total embeddings stored, collection info, embedding dimension
    """
    similarity_search = create_similarity_search(db, image_encoder)
    stats = await similarity_search.get_stats()

    return EmbeddingStatsResponse(
        **stats,
        status="ready" if stats["total_embeddings"] > 0 else "no_embeddings"
    )


@router.delete("/embeddings/{product_id}")
async def delete_embedding(
    product_id: str,
    db = Depends(get_database)
):
    """
    Delete image embedding for a product.

    **Use case:** Product deleted or image updated
    """
    similarity_search = create_similarity_search(db, image_encoder)
    await similarity_search.delete_embedding(product_id)

    return {
        "status": "success",
        "message": f"Embedding deleted for product {product_id}"
    }
