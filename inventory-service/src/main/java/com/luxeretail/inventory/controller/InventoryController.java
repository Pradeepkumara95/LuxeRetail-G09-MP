package com.luxeretail.inventory.controller;

import com.luxeretail.inventory.dto.ProductRequest;
import com.luxeretail.inventory.model.InventoryItem;
import com.luxeretail.inventory.service.InventoryService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for product CRUD, stock querying, atomic reservation, and restocking.
 */
@RestController
@RequestMapping("/api/inventory")
@CrossOrigin(origins = "*")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping
    public List<InventoryItem> getAllInventory() {
        return inventoryService.findAll();
    }

    @GetMapping("/{productId}")
    public InventoryItem getProduct(@PathVariable String productId) {
        return inventoryService.findById(productId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InventoryItem createProduct(@Valid @RequestBody ProductRequest request) {
        return inventoryService.createProduct(request);
    }

    @PutMapping("/{productId}")
    public InventoryItem updateProduct(
            @PathVariable String productId,
            @Valid @RequestBody ProductRequest request) {
        return inventoryService.updateProduct(productId, request);
    }

    @DeleteMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProduct(@PathVariable String productId) {
        inventoryService.deleteProduct(productId);
    }

    @PostMapping("/{productId}/reserve")
    public InventoryItem reserveStock(
            @PathVariable String productId,
            @RequestParam(defaultValue = "1") int quantity) {
        return inventoryService.reserveStock(productId, quantity);
    }

    @PostMapping("/{productId}/restock")
    public InventoryItem restock(
            @PathVariable String productId,
            @RequestParam(defaultValue = "10") int quantity) {
        return inventoryService.restock(productId, quantity);
    }
}
