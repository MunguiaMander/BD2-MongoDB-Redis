package com.datacorp.indexing.util;

import com.datacorp.indexing.entity.Product;
import com.datacorp.indexing.exception.CsvParsingException;
import com.opencsv.CSVReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
@Component
public class CsvReader {

    private static final Logger logger = LoggerFactory.getLogger(CsvReader.class);

    public List<Product> readCsv(String csvFilePath) throws CsvParsingException {
        List<Product> products = new ArrayList<>();
        int lineCount = 0;
        long startTime = System.currentTimeMillis();
        try (CSVReader reader = new CSVReader(new FileReader(csvFilePath))) {
            String[] line;
            String[] headers = reader.readNext();
            if (headers == null) {
                throw new IOException("El archivo CSV está vacío");
            }
            logger.info("Leyendo CSV desde: {}", csvFilePath);
            while ((line = reader.readNext()) != null) {
                try {
                    Product product = parseProduct(line, headers);
                    products.add(product);
                    lineCount++;
                    if (lineCount % 100000 == 0) {
                        logger.info("Productos leídos: {}", lineCount);
                    }
                } catch (Exception e) {
                    logger.warn("Error parseando línea {}: {}", lineCount + 2, e.getMessage());
                }
            }

            long duration = System.currentTimeMillis() - startTime;
            logger.info("CSV leído exitosamente. Total productos: {}. Tiempo: {} ms", lineCount, duration);

        } catch (IOException e) {
            logger.error("Error al leer el CSV: {}", e.getMessage());
            throw new CsvParsingException("Error al leer CSV: " + e.getMessage(), e);
        } catch (Exception e) {
            logger.error("Error al parsear el CSV: {}", e.getMessage());
            throw new CsvParsingException("Error al parsear CSV: " + e.getMessage(), e);
        }

        return products;
    }

    private Product parseProduct(String[] line, String[] headers) {
        Product product = new Product();
        for (int i = 0; i < headers.length && i < line.length; i++) {
            String header = headers[i].trim().toLowerCase();
            String value = line[i].trim();
            switch (header) {
                case "id":
                    product.setProductId(parseInt(value, 0));
                    break;
                case "title":
                    product.setTitle(value);
                    break;
                case "brand":
                    product.setBrand(value);
                    break;
                case "category":
                    product.setCategory(value);
                    break;
                case "product_type":
                    product.setProductType(value);
                    break;
                case "description":
                    product.setDescription(value);
                    break;
                case "price":
                    product.setPrice(parseDouble(value, 0.0));
                    break;
                case "currency":
                    product.setCurrency(value);
                    break;
                case "stock":
                    product.setStock(parseInt(value, 0));
                    break;
                case "sku":
                    product.setSku(value);
                    break;
                case "rating":
                    product.setRating(parseDouble(value, 0.0));
                    break;
                case "created_at":
                    product.setCreatedAt(value);
                    break;
            }
        }

        return product;
    }

    private int parseInt(String value, int defaultValue) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private double parseDouble(String value, double defaultValue) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}