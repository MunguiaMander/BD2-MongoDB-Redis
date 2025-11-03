package com.datacorp.indexing.service;

import com.datacorp.indexing.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class MetricsService {

    private static final Logger logger = LoggerFactory.getLogger(MetricsService.class);

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CacheService cacheService;

    public java.util.Map<String, Object> getSystemMetrics() {
        java.util.Map<String, Object> metrics = new java.util.HashMap<>();

        try {
            Runtime runtime = Runtime.getRuntime();
            long totalMemory = runtime.totalMemory();
            long freeMemory = runtime.freeMemory();
            long usedMemory = totalMemory - freeMemory;
            long maxMemory = runtime.maxMemory();

            long mongoDocCount = productRepository.count();
            CacheService.CacheStats cacheStats = cacheService.getStats();

            metrics.put("timestamp", System.currentTimeMillis());

            // RAM
            java.util.Map<String, Object> ram = new java.util.HashMap<>();
            ram.put("usedMB", usedMemory / (1024 * 1024));
            ram.put("totalMB", totalMemory / (1024 * 1024));
            ram.put("maxMB", maxMemory / (1024 * 1024));
            ram.put("freeMB", freeMemory / (1024 * 1024));
            ram.put("percentage", String.format("%.2f%%", (double) usedMemory / maxMemory * 100));
            metrics.put("ram", ram);

            // MONGODB
            java.util.Map<String, Object> mongodb = new java.util.HashMap<>();
            mongodb.put("documentCount", mongoDocCount);
            mongodb.put("sizeMB", (mongoDocCount * 1) / 1024);
            metrics.put("mongodb", mongodb);

            // REDIS
            java.util.Map<String, Object> redis = new java.util.HashMap<>();
            redis.put("productsCached", cacheStats.productCount);
            redis.put("searchesCached", cacheStats.searchCount);
            redis.put("totalKeys", cacheStats.totalKeys);
            redis.put("sizeMB", (cacheStats.totalKeys * 100) / 1024);
            metrics.put("redis", redis);

            logger.info("Metricas: RAM={}MB, MongoDB={} docs, Redis={} keys",
                    usedMemory / (1024 * 1024), mongoDocCount, cacheStats.totalKeys);

        } catch (Exception e) {
            logger.error("Error obteniendo metricas: {}", e.getMessage());
            metrics.put("error", "Error al obtener metricas");
        }

        return metrics;
    }


}
