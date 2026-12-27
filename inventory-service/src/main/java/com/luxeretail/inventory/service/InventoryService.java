package com.luxeretail.inventory.service;

import com.luxeretail.inventory.dto.ProductRequest;
import com.luxeretail.inventory.model.InventoryItem;
import com.luxeretail.inventory.repository.InventoryRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Business logic for flash-sale inventory CRUD, atomic reservation, and restocking.
 */
@Service
public class InventoryService {

    private final InventoryRepository repository;

    public InventoryService(InventoryRepository repository) {
        this.repository = repository;
    }

    public List<InventoryItem> findAll() {
        return repository.findAllByOrderByCategoryAscNameAsc();
    }

    public InventoryItem findById(String productId) {
        return repository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Product not found: " + productId));
    }

    @Transactional
    public InventoryItem createProduct(ProductRequest request) {
        if (repository.existsById(request.productId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Product already exists: " + request.productId());
        }
        InventoryItem item = new InventoryItem(
                request.productId().trim(),
                request.name().trim(),
                request.price(),
                request.availableStock(),
                request.description(),
                request.category(),
                request.packageSize(),
                request.imageUrl());
        return repository.save(item);
    }

    @Transactional
    public InventoryItem updateProduct(String productId, ProductRequest request) {
        InventoryItem item = repository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Product not found: " + productId));
        item.setName(request.name().trim());
        item.setPrice(request.price());
        item.setAvailableStock(request.availableStock());
        item.setDescription(request.description());
        item.setCategory(request.category());
        item.setPackageSize(request.packageSize());
        item.setImageUrl(request.imageUrl());
        return repository.save(item);
    }

    @Transactional
    public void deleteProduct(String productId) {
        InventoryItem item = findById(productId);
        repository.delete(item);
    }

    @Transactional
    public InventoryItem reserveStock(String productId, int quantity) {
        if (quantity <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be positive");
        }
        InventoryItem item = repository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Product not found: " + productId));
        if (item.getAvailableStock() < quantity) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Insufficient stock for " + productId + ". Remaining: " + item.getAvailableStock());
        }
        item.setAvailableStock(item.getAvailableStock() - quantity);
        return repository.save(item);
    }

    @Transactional
    public InventoryItem restock(String productId, int quantity) {
        if (quantity <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be positive");
        }
        InventoryItem item = repository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Product not found: " + productId));
        item.setAvailableStock(item.getAvailableStock() + quantity);
        return repository.save(item);
    }
}
