package com.datacorp.indexing.controller;

import com.datacorp.indexing.entity.Product;
import com.datacorp.indexing.exception.SearchException;
import com.datacorp.indexing.service.CacheService;
import com.datacorp.indexing.service.IndexingService;
import com.datacorp.indexing.service.MetricsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Indexing Service", description = "Búsqueda e indexación de productos")
public class SearchController {

    private static final Logger logger = LoggerFactory.getLogger(SearchController.class);

    @Autowired
    private IndexingService indexingService;

    @Autowired
    private CacheService cacheService;

    @Autowired
    private MetricsService metricsService;

    @PostMapping("/index/load/chunk")
    @Operation(summary = "Cargar chunk de productos")
    public ResponseEntity<?> loadChunk(@RequestBody Map<String, Object> payload) {
        try {
            logger.info("Recibido chunk de productos");

            List<?> csvDataRaw = (List<?>) payload.get("csvData");
            if (csvDataRaw == null || csvDataRaw.isEmpty()) {
                return ResponseEntity.badRequest().body(
                        createError("No hay datos para procesar", 400)
                );
            }

            List<List<String>> csvData = parseRawCsvData(csvDataRaw);
            List<Product> products = convertToProducts(csvData);

            if (!products.isEmpty()) {
                indexingService.indexProducts(products);
            }

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("productsIndexed", products.size());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error en chunk: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    createError("Error: " + e.getMessage(), 500)
            );
        }
    }

    @GetMapping("/products/all")
    @Operation(summary = "Obtener todos los productos indexados")
    public ResponseEntity<?> getAllProducts(
            @Parameter(description = "Número de página", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Cantidad de resultados por página", example = "20")
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        try {
            if (page < 0 || pageSize <= 0 || pageSize > 100) {
                return ResponseEntity.badRequest().body(
                        createError("Parámetros inválidos", 400)
                );
            }

            Map<String, Object> results = indexingService.getAllProducts(page, pageSize);
            results.put("success", true);

            return ResponseEntity.ok(results);

        } catch (Exception e) {
            logger.error("Error obteniendo productos: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    createError("Error: " + e.getMessage(), 500)
            );
        }
    }

    @GetMapping("/search")
    @Operation(summary = "Buscar productos")
    public ResponseEntity<?> search(
            @Parameter(description = "Texto a buscar", required = true, example = "cama")
            @RequestParam String q,
            @Parameter(description = "Número de página", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Cantidad de resultados por página", example = "20")
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        try {
            if (q == null || q.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(
                        createError("El parámetro 'q' es requerido", 400)
                );
            }

            if (page < 0 || pageSize <= 0 || pageSize > 100) {
                return ResponseEntity.badRequest().body(
                        createError("Parámetros inválidos", 400)
                );
            }

            Map<String, Object> results = indexingService.search(q, page, pageSize);
            results.put("success", true);

            return ResponseEntity.ok(results);

        } catch (SearchException e) {
            logger.error("Error en búsqueda: {}", e.getMessage());
            return ResponseEntity.badRequest().body(
                    createError("Error en búsqueda: " + e.getMessage(), 400)
            );
        } catch (Exception e) {
            logger.error("Error inesperado: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    createError("Error inesperado: " + e.getMessage(), 500)
            );
        }
    }

    @GetMapping("/suggest")
    @Operation(summary = "Obtener sugerencias de búsqueda")
    public ResponseEntity<?> getSuggestions(
            @Parameter(description = "Texto parcial", required = true, example = "cam")
            @RequestParam String q,
            @Parameter(description = "Máximo número de sugerencias", example = "10")
            @RequestParam(defaultValue = "10") int limit
    ) {
        try {
            if (q == null || q.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(
                        createError("El parámetro 'q' es requerido", 400)
                );
            }

            if (limit <= 0 || limit > 50) {
                return ResponseEntity.badRequest().body(
                        createError("limit debe ser entre 1 y 50", 400)
                );
            }

            List<String> suggestions = indexingService.getSuggestions(q, limit);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("query", q);
            response.put("suggestions", suggestions);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error en sugerencias: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    createError("Error: " + e.getMessage(), 500)
            );
        }
    }

    @GetMapping("/cache/stats")
    @Operation(summary = "Obtener estadísticas del cache")
    public ResponseEntity<?> getCacheStats() {
        try {
            CacheService.CacheStats stats = indexingService.getCacheStats();

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("productsCached", stats.productCount);
            response.put("searchesCached", stats.searchCount);
            response.put("totalKeys", stats.totalKeys);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error obteniendo stats: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    createError("Error: " + e.getMessage(), 500)
            );
        }
    }

    @DeleteMapping("/cache/clear")
    @Operation(summary = "Limpiar cache de Redis")
    public ResponseEntity<?> clearCache() {
        try {
            cacheService.clearAll();

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Cache limpiado");

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error limpiando cache: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    createError("Error: " + e.getMessage(), 500)
            );
        }
    }

    @DeleteMapping("/database/clear")
    @Operation(summary = "Limpiar todo: MongoDB + Redis")
    public ResponseEntity<?> clearDatabase() {
        try {
            indexingService.clearDatabase();
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Base de datos limpiada completamente");
            response.put("timestamp", System.currentTimeMillis());
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error limpiando base de datos: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    createError("Error: " + e.getMessage(), 500)
            );
        }
    }

    @GetMapping("/metrics")
    @Operation(summary = "Obtener metricas en vivo")
    public ResponseEntity<?> getMetrics() {
        try {
            Map<String, Object> metrics = metricsService.getSystemMetrics();
            metrics.put("success", true);
            return ResponseEntity.ok(metrics);
        } catch (Exception e) {
            logger.error("Error obteniendo metricas: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    createError("Error: " + e.getMessage(), 500)
            );
        }
    }


    private List<List<String>> parseRawCsvData(List<?> csvDataRaw) {
        List<List<String>> csvData = new ArrayList<>();
        for (Object rowObj : csvDataRaw) {
            List<?> rowRaw = (List<?>) rowObj;
            List<String> row = new ArrayList<>();
            for (Object cell : rowRaw) {
                row.add(cell == null ? "" : cell.toString().trim());
            }
            csvData.add(row);
        }
        return csvData;
    }

    private List<Product> convertToProducts(List<List<String>> csvData) {
        List<Product> products = new ArrayList<>();

        if (csvData.isEmpty()) {
            return products;
        }

        List<String> headers = csvData.get(0);
        Map<String, Integer> headerMap = createHeaderMap(headers);

        for (int i = 1; i < csvData.size(); i++) {
            try {
                List<String> row = csvData.get(i);

                if (row.isEmpty() || row.stream().allMatch(String::isBlank)) {
                    continue;
                }

                Product product = new Product();
                product.setProductId(getInt(row, headerMap, "id", 0));
                product.setTitle(getString(row, headerMap, "title", ""));
                product.setBrand(getString(row, headerMap, "brand", ""));
                product.setCategory(getString(row, headerMap, "category", ""));
                product.setProductType(getString(row, headerMap, "product_type", ""));
                product.setDescription(getString(row, headerMap, "description", ""));
                product.setPrice(getDouble(row, headerMap, "price", 0.0));
                product.setCurrency(getString(row, headerMap, "currency", ""));
                product.setStock(getInt(row, headerMap, "stock", 0));
                product.setSku(getString(row, headerMap, "sku", ""));
                product.setRating(getDouble(row, headerMap, "rating", 0.0));
                product.setCreatedAt(getString(row, headerMap, "created_at", ""));

                products.add(product);

            } catch (Exception e) {
                logger.warn("Error parseando fila {}: {}", i, e.getMessage());
            }
        }

        return products;
    }

    private Map<String, Integer> createHeaderMap(List<String> headers) {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < headers.size(); i++) {
            map.put(headers.get(i).toLowerCase().trim(), i);
        }
        return map;
    }

    private String getString(List<String> row, Map<String, Integer> headerMap, String header, String defaultValue) {
        Integer index = headerMap.get(header);
        if (index == null || index >= row.size()) {
            return defaultValue;
        }
        String value = row.get(index).trim();
        return value.isEmpty() ? defaultValue : value;
    }

    private int getInt(List<String> row, Map<String, Integer> headerMap, String header, int defaultValue) {
        try {
            return Integer.parseInt(getString(row, headerMap, header, ""));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private double getDouble(List<String> row, Map<String, Integer> headerMap, String header, double defaultValue) {
        try {
            String value = getString(row, headerMap, header, "").replaceAll("[^0-9.-]", "").trim();
            return value.isEmpty() ? defaultValue : Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private Map<String, Object> createError(String message, int code) {
        Map<String, Object> error = new HashMap<>();
        error.put("success", false);
        error.put("error", message);
        error.put("code", code);
        error.put("timestamp", System.currentTimeMillis());
        return error;
    }
}