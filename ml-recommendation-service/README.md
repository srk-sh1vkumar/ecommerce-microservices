# ML Recommendation Service

Advanced ML-based product recommendations with 8 ML components (ECOM-033).

## Overview

This Python/FastAPI microservice enhances ECOM-031's rule-based recommendation engine with deep learning models and advanced ML capabilities.

## Features

- **Neural Collaborative Filtering (NCF)**: Deep learning user-item interactions
- **Sequence Models (LSTM/GRU)**: Predict next product from browsing history
- **Image Similarity Search**: Visual product recommendations
- **Customer Segmentation**: K-Means/DBSCAN clustering
- **Churn Prediction**: XGBoost model for at-risk users
- **Dynamic Pricing**: Multi-Armed Bandit optimization
- **A/B Testing Framework**: Compare model versions in production
- **Model Serving**: REST API with caching and monitoring

## Architecture

- **Framework**: FastAPI (async)
- **ML Libraries**: TensorFlow 2.15, Scikit-learn, XGBoost
- **Databases**: MongoDB (shared), Redis (caching)
- **Port**: 8089
- **Integration**: REST API calls from product-service

## Quick Start

### Development

```bash
# Install dependencies
pip install -r requirements.txt

# Set environment variables
cp .env.example .env
# Edit .env with your configuration

# Run development server
uvicorn app.main:app --reload --host 0.0.0.0 --port 8089
```

### Production (Docker)

```bash
# Build image
docker build -t ml-recommendation-service .

# Run container
docker run -d \
  -p 8089:8089 \
  -e MONGODB_URI="mongodb://admin:${MONGO_ROOT_PASSWORD}@mongodb:27017/ecommerce?authSource=admin" \
  -e REDIS_URL=redis://redis:6379/1 \
  ml-recommendation-service
```

### Docker Compose

```bash
# From ecommerce-microservices root
docker-compose up -d ml-recommendation-service
```

## API Endpoints

### Health Checks
- `GET /health` - Basic health check
- `GET /health/ready` - Readiness probe (K8s)
- `GET /health/live` - Liveness probe (K8s)
- `GET /health/stats` - Service statistics

### ML APIs (Phase 2-7)
- `POST /api/v1/ncf/predict` - Neural collaborative filtering
- `POST /api/v1/sequence/predict` - Sequence-based recommendations
- `POST /api/v1/visual/search` - Image similarity search
- `POST /api/v1/segmentation/predict` - Customer segment
- `POST /api/v1/churn/predict` - Churn probability
- `POST /api/v1/pricing/recommend` - Dynamic pricing
- `POST /api/v1/ab-testing/create-experiment` - A/B test setup
- `GET /api/v1/ab-testing/results/{id}` - A/B test results

### Documentation
- `/docs` - Swagger UI
- `/redoc` - ReDoc
- `/metrics` - Prometheus metrics

## Configuration

Environment variables (see `.env.example`):
- `MONGODB_URI` - MongoDB connection string
- `REDIS_URL` - Redis connection URL
- `MODEL_PATH` - Directory for saved models
- `LOG_LEVEL` - Logging level (INFO, DEBUG, ERROR)

## Testing

```bash
# Unit tests
pytest tests/unit

# Integration tests
pytest tests/integration

# Load tests
locust -f tests/load/locustfile.py
```

## Performance Targets

- **Latency**: P95 < 200ms, P99 < 500ms
- **Throughput**: 100 req/s sustained
- **Cache Hit Rate**: >60%
- **Model Accuracy**: Better than ECOM-031 baseline

## Development Status

- [x] Phase 1: Foundation (MongoDB, Redis, FastAPI)
- [ ] Phase 2: Neural Collaborative Filtering
- [ ] Phase 3: Sequence Models (LSTM/GRU)
- [ ] Phase 4: Image Similarity Search
- [ ] Phase 5: Customer Segmentation & Churn
- [ ] Phase 6: Dynamic Pricing
- [ ] Phase 7: A/B Testing Framework
- [ ] Phase 8: Production Readiness

## License

Part of E-commerce Microservices Platform
