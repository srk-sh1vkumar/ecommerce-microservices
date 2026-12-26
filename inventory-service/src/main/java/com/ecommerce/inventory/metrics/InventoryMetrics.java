package com.ecommerce.inventory.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Prometheus metrics for inventory operations
 */
@Component
public class InventoryMetrics {

    private final Counter stockReservations;
    private final Counter stockReleases;
    private final Counter stockAdjustments;
    private final Counter reordersTriggered;
    private final Counter purchaseOrdersCreated;

    private final AtomicInteger lowStockCount = new AtomicInteger(0);
    private final AtomicInteger criticalStockCount = new AtomicInteger(0);
    private final AtomicInteger outOfStockCount = new AtomicInteger(0);

    public InventoryMetrics(MeterRegistry registry) {
        // Counters
        this.stockReservations = Counter.builder("inventory_stock_reservations_total")
                .description("Total number of stock reservations")
                .register(registry);

        this.stockReleases = Counter.builder("inventory_stock_releases_total")
                .description("Total number of stock releases")
                .register(registry);

        this.stockAdjustments = Counter.builder("inventory_stock_adjustments_total")
                .description("Total number of manual stock adjustments")
                .register(registry);

        this.reordersTriggered = Counter.builder("inventory_reorders_triggered_total")
                .description("Total number of automatic reorders triggered")
                .register(registry);

        this.purchaseOrdersCreated = Counter.builder("inventory_purchase_orders_created_total")
                .description("Total number of purchase orders created")
                .register(registry);

        // Gauges for stock levels
        Gauge.builder("inventory_low_stock_items", lowStockCount, AtomicInteger::get)
                .description("Number of items with low stock")
                .register(registry);

        Gauge.builder("inventory_critical_stock_items", criticalStockCount, AtomicInteger::get)
                .description("Number of items with critical stock")
                .register(registry);

        Gauge.builder("inventory_out_of_stock_items", outOfStockCount, AtomicInteger::get)
                .description("Number of items out of stock")
                .register(registry);
    }

    public void incrementStockReservations() {
        stockReservations.increment();
    }

    public void incrementStockReleases() {
        stockReleases.increment();
    }

    public void incrementStockAdjustments() {
        stockAdjustments.increment();
    }

    public void incrementReordersTriggered() {
        reordersTriggered.increment();
    }

    public void incrementPurchaseOrdersCreated() {
        purchaseOrdersCreated.increment();
    }

    public void updateStockLevels(int lowStock, int criticalStock, int outOfStock) {
        lowStockCount.set(lowStock);
        criticalStockCount.set(criticalStock);
        outOfStockCount.set(outOfStock);
    }
}
