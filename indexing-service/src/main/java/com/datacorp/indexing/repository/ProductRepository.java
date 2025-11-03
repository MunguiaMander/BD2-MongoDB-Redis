package com.datacorp.indexing.repository;

import com.datacorp.indexing.entity.Product;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductRepository extends MongoRepository<Product, String> {

    Product findByProductId(int productId);

    List<Product> findByProductIdIn(List<Integer> productIds);

    @Query("{ $or: [ " +
            "{ 'title': { $regex: ?0, $options: 'i' } }, " +
            "{ 'category': { $regex: ?0, $options: 'i' } }, " +
            "{ 'brand': { $regex: ?0, $options: 'i' } }, " +
            "{ 'productType': { $regex: ?0, $options: 'i' } } " +
            "] }")
    List<Product> searchByMultipleFields(String query);
}