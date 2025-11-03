package com.datacorp.indexing.service;

import com.datacorp.indexing.entity.Product;
import com.datacorp.indexing.exception.IndexingException;
import com.datacorp.indexing.exception.SearchException;
import com.datacorp.indexing.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class IndexingService {

    private static final Logger logger = LoggerFactory.getLogger(IndexingService.class);
    private static final int BATCH_SIZE = 10000;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CacheService cacheService;


    public void indexProducts(List<Product> products) throws IndexingException {
        logger.info("Iniciando carga de {} productos a MongoDB", products.size());
        long startTime = System.currentTimeMillis();

        try {
            cacheService.clearAll();
            saveInBatches(products);

            long duration = System.currentTimeMillis() - startTime;
            logger.info("Carga completada en {} ms. Listos en MongoDB", duration);

        } catch (Exception e) {
            logger.error("Error durante la carga: {}", e.getMessage(), e);
            throw new IndexingException("Error cargando productos: " + e.getMessage(), e);
        }
    }

    public java.util.Map<String, Object> getAllProducts(int page, int pageSize) throws SearchException {
        try {
            long startTime = System.currentTimeMillis();
            logger.info("Obteniendo productos, página: {}, tamaño: {}", page, pageSize);

            Pageable pageable = PageRequest.of(page, pageSize);
            Page<Product> pageResult = productRepository.findAll(pageable);

            cacheService.saveProducts(pageResult.getContent());

            long duration = System.currentTimeMillis() - startTime;

            java.util.Map<String, Object> response = new java.util.HashMap<>();
            response.put("query", "all");
            response.put("totalResults", pageResult.getTotalElements());
            response.put("page", page);
            response.put("pageSize", pageSize);
            response.put("totalPages", pageResult.getTotalPages());
            response.put("results", pageResult.getContent());
            response.put("searchTimeMs", duration);

            return response;

        } catch (Exception e) {
            logger.error("Error obteniendo productos: {}", e.getMessage(), e);
            throw new SearchException("Error obteniendo productos: " + e.getMessage(), e);
        }
    }

    public java.util.Map<String, Object> search(String query, int page, int pageSize) throws SearchException {
        try {
            if (query == null || query.trim().isEmpty()) {
                throw new SearchException("La búsqueda no puede estar vacía");
            }

            long startTime = System.currentTimeMillis();
            String queryLower = query.toLowerCase().trim();
            List<Product> allResults = new ArrayList<>();
            boolean fromCache = false;
            List<Integer> cachedIds = cacheService.getSearchResultIds(query);

            if (cachedIds != null && !cachedIds.isEmpty()) {
                logger.info("Búsqueda '{}' encontrada en REDIS CACHE", query);
                fromCache = true;
                allResults = cacheService.getProducts(cachedIds);

            } else {
                logger.info("Búsqueda '{}' NO en cache, buscando en MongoDB", query);
                allResults = productRepository.searchByMultipleFields(queryLower);
                if (!allResults.isEmpty()) {
                    cacheService.saveSearchResults(query, allResults);
                }
            }

            List<Product> paginatedResults = paginate(allResults, page, pageSize);
            long duration = System.currentTimeMillis() - startTime;

            java.util.Map<String, Object> response = new java.util.HashMap<>();
            response.put("query", query);
            response.put("totalResults", allResults.size());
            response.put("page", page);
            response.put("pageSize", pageSize);
            response.put("totalPages", (allResults.size() + pageSize - 1) / pageSize);
            response.put("results", paginatedResults);
            response.put("searchTimeMs", duration);
            response.put("fromCache", fromCache);

            String source = fromCache ? "REDIS" : "MONGODB";
            logger.info("Búsqueda '{}' completada desde {} en {} ms. Resultados: {}",
                    query, source, duration, allResults.size());

            return response;

        } catch (Exception e) {
            logger.error("Error durante búsqueda: {}", e.getMessage(), e);
            throw new SearchException("Error en búsqueda: " + e.getMessage(), e);
        }
    }

    public List<String> getSuggestions(String query, int limit) throws SearchException {
        try {
            if (query == null || query.trim().isEmpty()) {
                return new ArrayList<>();
            }

            logger.info("Obteniendo sugerencias para: '{}'", query);
            String queryLower = query.toLowerCase();

            List<Product> results = productRepository.searchByMultipleFields(queryLower);

            return results.stream()
                    .map(Product::getTitle)
                    .filter(Objects::nonNull)
                    .limit(limit)
                    .distinct()
                    .sorted()
                    .collect(Collectors.toList());

        } catch (Exception e) {
            logger.error("Error obteniendo sugerencias: {}", e.getMessage(), e);
            throw new SearchException("Error en sugerencias: " + e.getMessage(), e);
        }
    }

    public CacheService.CacheStats getCacheStats() {
        return cacheService.getStats();
    }

    public void clearDatabase() throws SearchException {
        try {
            // Limpiar Redis
            cacheService.clearAll();
            // Limpiar MongoDB
            productRepository.deleteAll();
        } catch (Exception e) {
            logger.error("Error limpiando BD: {}", e.getMessage(), e);
            throw new SearchException("Error limpiando base de datos: " + e.getMessage(), e);
        }
    }

    private void saveInBatches(List<Product> products) {
        int totalBatches = (int) Math.ceil((double) products.size() / BATCH_SIZE);

        for (int i = 0; i < totalBatches; i++) {
            int start = i * BATCH_SIZE;
            int end = Math.min(start + BATCH_SIZE, products.size());
            List<Product> batch = products.subList(start, end);

            logger.info("Guardando batch {}/{} ({} productos)", i + 1, totalBatches, batch.size());

            try {
                productRepository.saveAll(batch);
            } catch (Exception e) {
                logger.error("Error en batch {}: {}", i + 1, e.getMessage(), e);
                throw new IndexingException("Error en batch " + (i + 1), e);
            }
        }
    }

    private List<Product> paginate(List<Product> products, int page, int pageSize) {
        int totalResults = products.size();
        int startIndex = page * pageSize;
        int endIndex = Math.min(startIndex + pageSize, totalResults);
        return products.subList(Math.min(startIndex, totalResults), endIndex);
    }
}