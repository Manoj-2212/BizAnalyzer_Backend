package com.example.demo.controller;

import com.example.demo.dto.SaleRequest;
import com.example.demo.model.Sale;
import com.example.demo.service.SaleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/sales")
public class SaleController {

    private static final int MAX_PAGE_SIZE = 1000;
    private static final Map<String, String> SORT_FIELDS = Map.of(
        "id", "id",
        "date", "saleDate",
        "amount", "totalAmount",
        "profit", "profit",
        "customer", "customerName");

    @Autowired
    private SaleService saleService;

    @PostMapping
    public ResponseEntity<Sale> createSale(@RequestBody SaleRequest request, Authentication auth) {
        return new ResponseEntity<>(saleService.createSale(request, auth.getName()), HttpStatus.CREATED);
    }

    @GetMapping
    public Page<Sale> getSales(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Sale.PaymentMethod payment) {
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        // The id keeps the order stable between pages when values are equal.
        Sort sort = Sort.by(direction, SORT_FIELDS.getOrDefault(sortBy, "id")).and(Sort.by(direction, "id"));
        PageRequest pageable = PageRequest.of(
            Math.max(0, page), Math.min(Math.max(1, size), MAX_PAGE_SIZE), sort);
        return saleService.findSales(search, year, payment, pageable);
    }

    @GetMapping("/{id}")
    public Sale getSaleById(@PathVariable Long id) {
        return saleService.getSaleById(id);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> deleteSale(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean restoreStock) {
        saleService.deleteSale(id, restoreStock);
        return ResponseEntity.ok("Sale deleted successfully!");
    }
}
