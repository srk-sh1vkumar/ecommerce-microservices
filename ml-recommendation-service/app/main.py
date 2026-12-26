"""
ML Recommendation Service - FastAPI Application
Main entry point for the microservice.
"""
from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
from prometheus_client import make_asgi_app
from contextlib import asynccontextmanager
import time
import logging

from app.config import settings
from app.db.mongodb import mongodb
from app.db.redis import redis_cache
from app.api.v1 import health, ncf, sequence, visual, segmentation, churn

# Configure logging
logging.basicConfig(
    level=getattr(logging, settings.log_level),
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)


# Lifespan context manager for startup/shutdown
@asynccontextmanager
async def lifespan(app: FastAPI):
    """Manage application lifecycle."""
    # Startup
    logger.info(f"Starting {settings.app_name} v{settings.app_version}")

    try:
        # Connect to databases
        await mongodb.connect()
        await redis_cache.connect()
        logger.info("Database connections established")

        # TODO: Load ML models (lazy or eager based on config)
        if settings.model_loading_strategy == "eager":
            logger.info("Loading ML models...")
            # Load models here
            pass

        logger.info(f"{settings.app_name} started successfully on port {settings.port}")

    except Exception as e:
        logger.error(f"Startup failed: {e}")
        raise

    yield  # Application is running

    # Shutdown
    logger.info("Shutting down...")
    await mongodb.disconnect()
    await redis_cache.disconnect()
    logger.info("Shutdown complete")


# Create FastAPI application
app = FastAPI(
    title=settings.app_name,
    version=settings.app_version,
    description="Advanced ML-based product recommendations with 8 ML components",
    docs_url="/docs",
    redoc_url="/redoc",
    lifespan=lifespan
)

# CORS middleware
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],  # Configure appropriately in production
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


# Request timing middleware
@app.middleware("http")
async def add_process_time_header(request: Request, call_next):
    """Add processing time to response headers."""
    start_time = time.time()
    response = await call_next(request)
    process_time = (time.time() - start_time) * 1000  # Convert to ms
    response.headers["X-Process-Time-Ms"] = str(round(process_time, 2))
    return response


# Exception handler
@app.exception_handler(Exception)
async def global_exception_handler(request: Request, exc: Exception):
    """Global exception handler."""
    logger.error(f"Unhandled exception: {exc}", exc_info=True)
    return JSONResponse(
        status_code=500,
        content={
            "error": "Internal Server Error",
            "message": str(exc) if settings.debug else "An error occurred"
        }
    )


# Include routers
app.include_router(health.router, prefix="/api/v1", tags=["Health"])

# Phase 2: NCF (Neural Collaborative Filtering) - IMPLEMENTED
app.include_router(ncf.router, prefix="/api/v1", tags=["NCF"])

# Phase 3: Sequence Models (LSTM/GRU) - IMPLEMENTED
app.include_router(sequence.router, prefix="/api/v1", tags=["Sequence"])

# Phase 4: Visual Search (MobileNetV2) - IMPLEMENTED
app.include_router(visual.router, prefix="/api/v1", tags=["Visual Search"])

# Phase 5: Customer Segmentation (K-Means) - IMPLEMENTED
app.include_router(segmentation.router, prefix="/api/v1", tags=["Segmentation"])

# Phase 5: Churn Prediction (XGBoost) - IMPLEMENTED
app.include_router(churn.router, prefix="/api/v1", tags=["Churn Prediction"])

# TODO: Include other routers as they are implemented
# from app.api.v1 import pricing, ab_testing
# app.include_router(pricing.router, prefix="/api/v1/pricing", tags=["Pricing"])
# app.include_router(ab_testing.router, prefix="/api/v1/ab-testing", tags=["A/B Testing"])


# Prometheus metrics endpoint
if settings.prometheus_enabled:
    metrics_app = make_asgi_app()
    app.mount("/metrics", metrics_app)


# Root endpoint
@app.get("/")
async def root():
    """Root endpoint."""
    return {
        "service": settings.app_name,
        "version": settings.app_version,
        "status": "running",
        "docs": "/docs",
        "health": "/health"
    }


if __name__ == "__main__":
    import uvicorn
    uvicorn.run(
        "app.main:app",
        host=settings.host,
        port=settings.port,
        reload=settings.debug
    )
