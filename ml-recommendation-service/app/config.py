"""
Configuration management for ML Recommendation Service.
Uses pydantic-settings for environment variable management.
"""
from pydantic_settings import BaseSettings
from typing import Optional


class Settings(BaseSettings):
    """Application settings from environment variables."""

    # Application
    app_name: str = "ML Recommendation Service"
    app_version: str = "1.0.0"
    debug: bool = False
    log_level: str = "INFO"

    # Server
    host: str = "0.0.0.0"
    port: int = 8089
    workers: int = 4

    # MongoDB
    mongodb_uri: str  # Required: contains credentials, so it has no default
    mongodb_database: str = "ecommerce"
    mongodb_max_pool_size: int = 50
    mongodb_min_pool_size: int = 10

    # Redis
    redis_url: str = "redis://localhost:6379/1"  # DB 1 for ML predictions
    redis_max_connections: int = 50
    redis_cache_ttl: int = 86400  # 24 hours

    # Model Settings
    model_path: str = "./models"
    model_loading_strategy: str = "lazy"  # lazy or eager
    default_top_k: int = 10

    # NCF Model
    ncf_embedding_dim: int = 128
    ncf_mlp_layers: list = [256, 128, 64, 32]
    ncf_dropout: float = 0.2

    # Sequence Model
    sequence_max_length: int = 20
    sequence_embedding_dim: int = 128
    sequence_lstm_units: list = [256, 128]

    # Visual Model
    visual_embedding_dim: int = 512
    visual_model_name: str = "MobileNetV2"  # or ResNet50
    visual_image_size: int = 224

    # Segmentation
    kmeans_n_clusters: int = 6
    segmentation_features: list = [
        "total_purchases_30d",
        "total_purchases_90d",
        "avg_order_value",
        "days_since_last_purchase",
        "price_sensitivity",
        "session_frequency"
    ]

    # Churn Prediction
    churn_threshold_days: int = 90
    churn_model_type: str = "xgboost"  # xgboost or lightgbm

    # Performance
    batch_inference_size: int = 100
    max_concurrent_requests: int = 50
    request_timeout: int = 120  # seconds

    # A/B Testing
    ab_testing_enabled: bool = True
    ab_testing_default_split: float = 0.1  # 10% to variant

    # Training Schedule
    training_cron_enabled: bool = False  # Enable in production
    ncf_training_schedule: str = "0 2 * * 0"  # Sunday 2 AM
    churn_training_schedule: str = "0 3 * * *"  # Daily 3 AM
    segmentation_training_schedule: str = "0 4 * * 0"  # Sunday 4 AM

    # Monitoring
    prometheus_enabled: bool = True
    opentelemetry_enabled: bool = True

    # Eureka (Service Discovery - optional)
    eureka_enabled: bool = False
    eureka_server: Optional[str] = "http://localhost:8761/eureka/"

    class Config:
        env_file = ".env"
        env_file_encoding = "utf-8"
        case_sensitive = False


# Global settings instance
settings = Settings()
