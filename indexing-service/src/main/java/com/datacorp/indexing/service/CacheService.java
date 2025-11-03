package com.datacorp.indexing.service;

import com.datacorp.indexing.entity.Product;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class CacheService {

    private static final Logger logger = LoggerFactory.getLogger(CacheService.class);
    private static final String PRODUCT_PREFIX = "product:";
    private static final String SEARCH_PREFIX = "search:";
    private static final Duration PRODUCT_TTL = Duration.ofHours(2);
    private static final Duration SEARCH_TTL = Duration.ofHours(2);
    private static final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    public void saveProduct(Product product) {
        try {
            String key = PRODUCT_PREFIX + product.getProductId();
            String json = objectMapper.writeValueAsString(product);
            redisTemplate.opsForValue().set(key, json, PRODUCT_TTL);
        } catch (Exception e) {
            logger.warn("Error guardando producto {} en cache: {}", product.getProductId(), e.getMessage());
        }
    }

    public void saveProducts(List<Product> products) {
        products.forEach(this::saveProduct);
    }

    public Product getProduct(int productId) {
        try {
            String key = PRODUCT_PREFIX + productId;
            String json = redisTemplate.opsForValue().get(key);

            if (json != null) {
                return objectMapper.readValue(json, Product.class);
            }
        } catch (Exception e) {
            logger.warn("Error obteniendo producto {} del cache: {}", productId, e.getMessage());
        }
        return null;
    }

    public List<Product> getProducts(List<Integer> productIds) {
        return productIds.stream()
                .map(this::getProduct)
                .filter(p -> p != null)
                .collect(Collectors.toList());
    }

    public void saveSearchResults(String query, List<Product> results) {
        try {
            String key = normalizeSearchKey(query);
            String idsValue = results.stream()
                    .map(p -> String.valueOf(p.getProductId()))
                    .collect(Collectors.joining(","));

            redisTemplate.opsForValue().set(key, idsValue, SEARCH_TTL);

            // Cachear también los productos individuales
            saveProducts(results);

            logger.info("Búsqueda '{}' cacheada en Redis con {} productos", query, results.size());
        } catch (Exception e) {
            logger.warn("Error cacheando búsqueda: {}", e.getMessage());
        }
    }

    public List<Integer> getSearchResultIds(String query) {
        try {
            String key = normalizeSearchKey(query);
            String cachedIds = redisTemplate.opsForValue().get(key);

            if (cachedIds != null && !cachedIds.isEmpty()) {
                return parseIds(cachedIds);
            }
        } catch (Exception e) {
            logger.warn("Error obteniendo búsqueda del cache: {}", e.getMessage());
        }
        return null;
    }

    public boolean hasSearch(String query) {
        String key = normalizeSearchKey(query);
        Boolean exists = redisTemplate.hasKey(key);
        return exists != null && exists;
    }

    public void clearAll() {
        logger.info("Limpiando todo el cache de Redis");

        clearByPattern(PRODUCT_PREFIX + "*");
        clearByPattern(SEARCH_PREFIX + "*");

        logger.info("Cache limpiado");
    }

    public void clearSearches() {
        logger.info("Limpiando cache de búsquedas");
        clearByPattern(SEARCH_PREFIX + "*");
    }

    public void clearProducts() {
        logger.info("Limpiando cache de productos");
        clearByPattern(PRODUCT_PREFIX + "*");
    }

    public CacheStats getStats() {
        try {
            java.util.Set<String> productKeys = redisTemplate.keys(PRODUCT_PREFIX + "*");
            java.util.Set<String> searchKeys = redisTemplate.keys(SEARCH_PREFIX + "*");

            int productCount = productKeys != null ? productKeys.size() : 0;
            int searchCount = searchKeys != null ? searchKeys.size() : 0;

            return new CacheStats(productCount, searchCount, productCount + searchCount);
        } catch (Exception e) {
            logger.warn("Error obteniendo estadísticas: {}", e.getMessage());
            return new CacheStats(0, 0, 0);
        }
    }

    public void clearDatabase() {
        logger.warn("LIMPIANDO TODA LA BASE DE DATOS");
        clearAll();
    }

    private String normalizeSearchKey(String query) {
        return SEARCH_PREFIX + query.toLowerCase().trim();
    }

    private List<Integer> parseIds(String idsValue) {
        List<Integer> ids = new ArrayList<>();
        try {
            String[] parts = idsValue.split(",");
            for (String part : parts) {
                ids.add(Integer.parseInt(part.trim()));
            }
        } catch (NumberFormatException e) {
            logger.warn("Error parseando IDs: {}", e.getMessage());
        }
        return ids;
    }

    private void clearByPattern(String pattern) {
        try {
            java.util.Set<String> keys = redisTemplate.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                logger.info("Borradas {} keys con patrón {}", keys.size(), pattern);
            }
        } catch (Exception e) {
            logger.warn("Error limpiando patrón {}: {}", pattern, e.getMessage());
        }
    }

    public static class CacheStats {
        public final int productCount;
        public final int searchCount;
        public final int totalKeys;

        public CacheStats(int productCount, int searchCount, int totalKeys) {
            this.productCount = productCount;
            this.searchCount = searchCount;
            this.totalKeys = totalKeys;
        }

        @Override
        public String toString() {
            return String.format("Cache Stats - Productos: %d, Búsquedas: %d, Total: %d",
                    productCount, searchCount, totalKeys);
        }
    }
}