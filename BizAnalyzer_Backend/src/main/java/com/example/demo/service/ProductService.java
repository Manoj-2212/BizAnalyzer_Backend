package com.example.demo.service;

import com.example.demo.analytics.BusinessDataChanged;
import com.example.demo.config.BusinessTime;
import com.example.demo.dto.ProductRequest;
import com.example.demo.exception.BusinessException;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.model.Product;
import com.example.demo.repository.ProductRepository;
import com.example.demo.repository.SaleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ProductService {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private SaleRepository saleRepository;

    @Autowired
    private ApplicationEventPublisher events;

    public Page<Product> getAllProducts(Pageable pageable, String category) {
        if (category != null && !category.isEmpty()) {
            return productRepository.findByCategoryAndActiveTrue(category, pageable);
        }
        return productRepository.findByActiveTrue(pageable);
    }

    public Product getProductById(Long id) {
        return productRepository.findById(id)
            .orElseThrow(() ->
                new ResourceNotFoundException(
                    "Product", "id", id));
    }

    public Product createProduct(ProductRequest request) {
        if (request.getSku() != null &&
                productRepository.existsBySku(request.getSku())) {
            throw new BusinessException(
                "Product with SKU already exists: "
                + request.getSku());
        }

        Product product = new Product();
        product.setName(request.getName());
        product.setCategory(request.getCategory());
        product.setSubcategory(request.getSubcategory());
        product.setBrand(request.getBrand());
        product.setSupplier(request.getSupplier());
        product.setExpiryDate(request.getExpiryDate());
        product.setDescription(request.getDescription());
        product.setCostPrice(request.getCostPrice());
        product.setSellingPrice(request.getSellingPrice());
        product.setStockQuantity(
            request.getStockQuantity() != null
            ? request.getStockQuantity() : 0);
        product.setLowStockThreshold(
            request.getLowStockThreshold() != null
            ? request.getLowStockThreshold() : 10);
        product.setUnit(request.getUnit());
        product.setImageUrl(request.getImageUrl() == null || request.getImageUrl().isBlank()
            ? null : request.getImageUrl());
        product.setSku(request.getSku());
        product.setActive(true);
        product.setCreatedAt(BusinessTime.now());
        product.setUpdatedAt(BusinessTime.now());

        return saved(product);
    }

    public Product updateProduct(Long id, ProductRequest request) {
        Product product = getProductById(id);
        if (request.getSku() != null &&
                productRepository.existsBySkuAndIdNot(request.getSku(), id)) {
            throw new BusinessException(
                "Product with SKU already exists: " + request.getSku());
        }

        product.setName(request.getName());
        product.setCategory(request.getCategory());
        product.setSubcategory(request.getSubcategory());
        product.setBrand(request.getBrand());
        product.setSupplier(request.getSupplier());
        product.setExpiryDate(request.getExpiryDate());
        product.setDescription(request.getDescription());
        product.setCostPrice(request.getCostPrice());
        product.setSellingPrice(request.getSellingPrice());
        product.setStockQuantity(request.getStockQuantity());
        product.setLowStockThreshold(request.getLowStockThreshold());
        product.setUnit(request.getUnit());
        product.setImageUrl(request.getImageUrl() == null || request.getImageUrl().isBlank()
            ? null : request.getImageUrl());
        product.setSku(request.getSku());
        product.setUpdatedAt(BusinessTime.now());

        return saved(product);
    }

    public void deleteProduct(Long id) {
        Product product = getProductById(id);
        product.setActive(false);
        product.setUpdatedAt(BusinessTime.now());
        saved(product);
    }

    public Product updateStock(Long id, Integer quantity) {
        Product product = getProductById(id);
        if (product.getStockQuantity() + quantity < 0) {
            throw new BusinessException(
                "Insufficient stock for product: "
                + product.getName());
        }
        product.setStockQuantity(
            product.getStockQuantity() + quantity);
        product.setUpdatedAt(BusinessTime.now());
        return saved(product);
    }

    private Product saved(Product product) {
        Product result = productRepository.save(product);
        events.publishEvent(new BusinessDataChanged());
        return result;
    }

    /** Units sold over all time, by product id. */
    public Map<Long, Long> getUnitsSold() {
        return saleRepository.unitsSoldByProduct().stream().collect(Collectors.toMap(
            row -> (Long) row[0], row -> ((Number) row[1]).longValue()));
    }

    public List<Product> getLowStockProducts() {
        return productRepository.findLowStockProducts();
    }

    public List<Product> getDeadStockProducts() {
        return productRepository.findDeadStockProducts();
    }

    public List<Product> searchProducts(String name) {
        return productRepository
            .findByNameContainingIgnoreCaseAndActiveTrue(name);
    }

    public List<String> getAllCategories() {
        return productRepository.findAllCategories();
    }
}