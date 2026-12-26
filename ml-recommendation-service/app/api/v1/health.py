"""
Health check endpoints for monitoring and service discovery.
"""
from fastapi import APIRouter, Depends
from datetime import datetime
from typing import Dict, Any
import psutil
import logging

from app.config import settings
from app.db.mongodb import get_mongodb, MongoDB
from app.db.redis import get_redis, RedisCache

router = APIRouter()
logger = logging.getLogger(__name__)

# Service start time
START_TIME = datetime.now()


@router.get("/health")
async def health_check(
    mongodb: MongoDB = Depends(get_mongodb),
    redis_cache: RedisCache = Depends(get_redis)
) -> Dict[str, Any]:
    """
    Basic health check endpoint.
    Returns 200 if service is healthy.
    """
    status = "healthy"
    checks = {}

    # MongoDB health
    try:
        if mongodb.db:
            await mongodb.db.command('ping')
            checks["mongodb"] = "connected"
        else:
            checks["mongodb"] = "not_connected"
            status = "degraded"
    except Exception as e:
        checks["mongodb"] = f"error: {str(e)}"
        status = "degraded"

    # Redis health
    try:
        if redis_cache.client:
            await redis_cache.client.ping()
            checks["redis"] = "connected"
        else:
            checks["redis"] = "not_connected"
            status = "degraded"
    except Exception as e:
        checks["redis"] = f"error: {str(e)}"
        status = "degraded"

    # TODO: Check model loading status
    checks["models_loaded"] = {
        "ncf": "not_loaded",  # TODO: Update when models are implemented
        "sequence": "not_loaded",
        "visual": "not_loaded",
        "churn": "not_loaded"
    }

    return {
        "status": status,
        "service": settings.app_name,
        "version": settings.app_version,
        "timestamp": datetime.now().isoformat(),
        "checks": checks
    }


@router.get("/health/ready")
async def readiness_check(
    mongodb: MongoDB = Depends(get_mongodb),
    redis_cache: RedisCache = Depends(get_redis)
) -> Dict[str, Any]:
    """
    Kubernetes readiness probe.
    Returns 200 only if service is ready to accept traffic.
    """
    ready = True
    checks = {}

    # MongoDB must be connected
    try:
        if mongodb.db:
            await mongodb.db.command('ping')
            checks["mongodb"] = "ready"
        else:
            checks["mongodb"] = "not_ready"
            ready = False
    except Exception as e:
        checks["mongodb"] = f"error: {str(e)}"
        ready = False

    # Redis must be connected
    try:
        if redis_cache.client:
            await redis_cache.client.ping()
            checks["redis"] = "ready"
        else:
            checks["redis"] = "not_ready"
            ready = False
    except Exception as e:
        checks["redis"] = f"error: {str(e)}"
        ready = False

    status_code = 200 if ready else 503

    return {
        "ready": ready,
        "checks": checks,
        "timestamp": datetime.now().isoformat()
    }


@router.get("/health/live")
async def liveness_check() -> Dict[str, Any]:
    """
    Kubernetes liveness probe.
    Returns 200 if service is alive (basic process check).
    """
    uptime_seconds = (datetime.now() - START_TIME).total_seconds()

    return {
        "alive": True,
        "uptime_seconds": round(uptime_seconds, 2),
        "timestamp": datetime.now().isoformat()
    }


@router.get("/health/stats")
async def service_stats() -> Dict[str, Any]:
    """
    Service statistics and resource usage.
    """
    process = psutil.Process()
    memory_info = process.memory_info()

    uptime_seconds = (datetime.now() - START_TIME).total_seconds()

    return {
        "service": settings.app_name,
        "version": settings.app_version,
        "uptime_seconds": round(uptime_seconds, 2),
        "uptime_human": str(datetime.now() - START_TIME),
        "memory": {
            "rss_mb": round(memory_info.rss / 1024 / 1024, 2),
            "vms_mb": round(memory_info.vms / 1024 / 1024, 2)
        },
        "cpu_percent": process.cpu_percent(interval=0.1),
        "num_threads": process.num_threads(),
        "timestamp": datetime.now().isoformat()
    }
