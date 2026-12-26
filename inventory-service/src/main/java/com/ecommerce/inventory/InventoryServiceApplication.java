package com.ecommerce.inventory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.data.mongodb.config.EnableMongoAuditing;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Main Spring Boot Application for Inventory Service
 *
 * Features:
 * - Real-time stock tracking with MongoDB
 * - Redis caching for performance
 * - Automated reordering system
 * - Scheduled stock monitoring
 * - Supplier management
 * - Integration with Product, Order, and Notification services
 *
 * Port: 8088
 * Database: MongoDB (inventory database)
 * Cache: Redis
 * Service Discovery: Eureka
 * Monitoring: Prometheus + Actuator
 */
@SpringBootApplication
@EnableMongoRepositories
@EnableMongoAuditing
@EnableCaching
@EnableScheduling
@EnableAsync
@EnableFeignClients
public class InventoryServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(InventoryServiceApplication.class, args);
    }
}
