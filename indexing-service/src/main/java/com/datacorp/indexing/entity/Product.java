package com.datacorp.indexing.entity;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "products")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Product {

    @Id
    private String id;

    private int productId;
    private String title;
    private String brand;
    private String category;
    private String productType;
    private String description;
    private double price;
    private String currency;
    private int stock;
    private String sku;
    private double rating;
    private String createdAt;
}