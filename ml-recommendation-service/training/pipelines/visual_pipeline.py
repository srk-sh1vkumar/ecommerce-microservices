"""
Visual Embedding Pre-Computation Pipeline.

Batch-processes all products to generate and store image embeddings.
Enables fast visual similarity search without on-the-fly encoding.

Usage:
    python -m training.pipelines.visual_pipeline --batch-size 32 --limit 1000
"""

import asyncio
import argparse
import logging
from pathlib import Path
from datetime import datetime
import json

from motor.motor_asyncio import AsyncIOMotorClient
from tqdm import tqdm

from app.config import settings
from app.models.visual.image_encoder import ImageEncoder
from app.models.visual.similarity import VisualSimilaritySearch

logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)


async def precompute_visual_embeddings(
    batch_size: int = 32,
    limit: Optional[int] = None,
    skip_existing: bool = True,
    image_field: str = "imageUrl"
):
    """
    Pre-compute visual embeddings for all products.

    Args:
        batch_size: Number of products to process in parallel
        limit: Maximum number of products to process (None = all)
        skip_existing: Skip products that already have embeddings
        image_field: Field name for product image URL in MongoDB
    """
    logger.info("=" * 80)
    logger.info("Visual Embedding Pre-Computation Pipeline Starting")
    logger.info("=" * 80)
    logger.info(f"Configuration:")
    logger.info(f"  Batch size: {batch_size}")
    logger.info(f"  Limit: {limit if limit else 'All products'}")
    logger.info(f"  Skip existing: {skip_existing}")
    logger.info(f"  Image field: {image_field}")
    logger.info("")

    # Connect to MongoDB
    logger.info(f"Connecting to MongoDB database: {settings.mongodb_database}")
    client = AsyncIOMotorClient(settings.mongodb_uri)
    db = client[settings.mongodb_database]

    try:
        # Initialize encoder and similarity search
        logger.info("Loading MobileNetV2 image encoder...")
        encoder = ImageEncoder()

        similarity_search = VisualSimilaritySearch(db, encoder)

        # Get products with images
        logger.info("\n" + "=" * 80)
        logger.info("Step 1: Fetching Products")
        logger.info("=" * 80)

        query = {image_field: {"$exists": True, "$ne": None, "$ne": ""}}

        # If skipping existing, exclude products that already have embeddings
        if skip_existing:
            existing_product_ids = []
            cursor = similarity_search.collection.find({}, {"product_id": 1})
            async for doc in cursor:
                existing_product_ids.append(doc["product_id"])

            if existing_product_ids:
                query["_id"] = {"$nin": existing_product_ids}
                logger.info(f"Skipping {len(existing_product_ids)} products with existing embeddings")

        # Fetch products
        products_cursor = db.products.find(query)

        if limit:
            products_cursor = products_cursor.limit(limit)

        products = await products_cursor.to_list(length=None)

        if not products:
            logger.warning("No products found to process!")
            return

        logger.info(f"Found {len(products)} products to process")

        # Process products in batches
        logger.info("\n" + "=" * 80)
        logger.info("Step 2: Generating Embeddings")
        logger.info("=" * 80)

        success_count = 0
        error_count = 0
        skipped_count = 0

        # Use tqdm for progress bar
        pbar = tqdm(total=len(products), desc="Processing products")

        for i in range(0, len(products), batch_size):
            batch = products[i:i + batch_size]

            # Process batch
            tasks = [
                process_product(product, encoder, similarity_search, image_field)
                for product in batch
            ]

            results = await asyncio.gather(*tasks, return_exceptions=True)

            for result in results:
                if result is True:
                    success_count += 1
                elif result is False:
                    skipped_count += 1
                else:
                    error_count += 1

            pbar.update(len(batch))

        pbar.close()

        # Summary
        logger.info("\n" + "=" * 80)
        logger.info("Pre-Computation Complete - Summary")
        logger.info("=" * 80)
        logger.info(f"✅ Total products processed: {len(products)}")
        logger.info(f"✅ Successfully embedded: {success_count}")
        logger.info(f"⚠️  Skipped (no image): {skipped_count}")
        logger.info(f"❌ Errors: {error_count}")

        # Get final stats
        stats = await similarity_search.get_stats()
        logger.info(f"\n📊 Total embeddings in database: {stats['total_embeddings']}")
        logger.info(f"📊 Embedding dimension: {stats['embedding_dim']}")
        logger.info("")

        # Save metadata
        metadata = {
            "pipeline": "visual_embedding_precomputation",
            "total_processed": len(products),
            "success_count": success_count,
            "error_count": error_count,
            "skipped_count": skipped_count,
            "total_embeddings": stats['total_embeddings'],
            "embedding_dim": stats['embedding_dim'],
            "batch_size": batch_size,
            "completed_at": datetime.utcnow().isoformat()
        }

        metadata_path = Path(settings.model_path) / "visual" / "metadata.json"
        metadata_path.parent.mkdir(parents=True, exist_ok=True)
        with open(metadata_path, 'w') as f:
            json.dump(metadata, f, indent=2)

        logger.info(f"✅ Metadata saved to: {metadata_path}")
        logger.info("")
        logger.info("Next steps:")
        logger.info("  1. Start the ML service: uvicorn app.main:app --reload")
        logger.info("  2. Test visual search: POST /api/v1/visual/search/by-url")
        logger.info("  3. Upload image search: POST /api/v1/visual/search/by-upload")
        logger.info("")

    except Exception as e:
        logger.error(f"❌ Pipeline failed: {e}", exc_info=True)
        raise

    finally:
        # Cleanup
        client.close()
        logger.info("MongoDB connection closed")


async def process_product(
    product: dict,
    encoder: ImageEncoder,
    similarity_search: VisualSimilaritySearch,
    image_field: str
) -> bool:
    """
    Process a single product to generate and store embedding.

    Args:
        product: Product document
        encoder: Image encoder
        similarity_search: Similarity search instance
        image_field: Field name for image URL

    Returns:
        True if success, False if skipped, raises exception on error
    """
    product_id = str(product["_id"])
    image_url = product.get(image_field)

    if not image_url:
        logger.debug(f"Product {product_id}: No image URL")
        return False

    try:
        # Encode image
        embedding = encoder.encode_from_url(image_url)

        # Store embedding
        metadata = {
            "category": product.get("category"),
            "name": product.get("name"),
            "price": product.get("price")
        }

        await similarity_search.store_embedding(
            product_id=product_id,
            embedding=embedding,
            image_url=image_url,
            metadata=metadata
        )

        logger.debug(f"Product {product_id}: Embedding stored")
        return True

    except Exception as e:
        logger.error(f"Product {product_id}: Failed to process - {e}")
        raise


def main():
    """Command-line interface for visual embedding pre-computation."""
    parser = argparse.ArgumentParser(
        description="Pre-compute visual embeddings for all products",
        formatter_class=argparse.ArgumentDefaultsHelpFormatter
    )

    parser.add_argument(
        "--batch-size",
        type=int,
        default=32,
        help="Number of products to process in parallel"
    )
    parser.add_argument(
        "--limit",
        type=int,
        default=None,
        help="Maximum number of products to process (None = all)"
    )
    parser.add_argument(
        "--skip-existing",
        action="store_true",
        default=True,
        help="Skip products that already have embeddings"
    )
    parser.add_argument(
        "--no-skip-existing",
        dest="skip_existing",
        action="store_false",
        help="Re-process all products even if embeddings exist"
    )
    parser.add_argument(
        "--image-field",
        type=str,
        default="imageUrl",
        help="Field name for product image URL in MongoDB"
    )

    args = parser.parse_args()

    # Run pipeline
    asyncio.run(precompute_visual_embeddings(
        batch_size=args.batch_size,
        limit=args.limit,
        skip_existing=args.skip_existing,
        image_field=args.image_field
    ))


if __name__ == "__main__":
    main()
