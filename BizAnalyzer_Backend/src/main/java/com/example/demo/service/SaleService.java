package com.example.demo.service;

import com.example.demo.analytics.BusinessDataChanged;
import com.example.demo.config.BusinessTime;
import com.example.demo.dto.SaleRequest;
import com.example.demo.exception.BusinessException;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.model.Product;
import com.example.demo.model.Sale;
import com.example.demo.model.SaleItem;
import com.example.demo.model.User;
import com.example.demo.repository.ProductRepository;
import com.example.demo.repository.SaleRepository;
import com.example.demo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import jakarta.persistence.criteria.Predicate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.List;

@Service
public class SaleService {

    @Autowired
    private SaleRepository saleRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ApplicationEventPublisher events;

    @Transactional
    public Sale createSale(
            SaleRequest request,
            String username) {

        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new BusinessException("Add at least one item to the sale.");
        }
        for (SaleRequest.SaleItemRequest item : request.getItems()) {
            if (item.getProductId() == null || item.getQuantity() == null
                    || item.getQuantity() < 1) {
                throw new BusinessException("Each item needs a product and a quantity of at least 1.");
            }
        }

        User user = userRepository
            .findByUsername(username)
            .orElseThrow(() ->
                new ResourceNotFoundException(
                    "User", "username", username
                )
            );

        Sale sale = new Sale();
        sale.setInvoiceNumber("TEMP");
        sale.setCreatedBy(user);
        sale.setCustomerName(
            request.getCustomerName());
        sale.setCustomerPhone(
            request.getCustomerPhone());
        sale.setCustomerEmail(
            request.getCustomerEmail());
        sale.setNotes(request.getNotes());
        
        if (request.getSaleDate() != null) {
            sale.setSaleDate(request.getSaleDate());
        } else {
            sale.setSaleDate(BusinessTime.now());
        }

        BigDecimal requestedDiscountPercent = request.getDiscountPercent() != null
            ? request.getDiscountPercent() : BigDecimal.ZERO;
        if (requestedDiscountPercent.compareTo(BigDecimal.ZERO) < 0 ||
                requestedDiscountPercent.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BusinessException("Discount percentage must be between 0 and 100.");
        }
        sale.setDiscountPercent(requestedDiscountPercent);

        if (request.getTaxPercent() != null &&
                (request.getTaxPercent().signum() < 0 ||
                request.getTaxPercent().compareTo(BigDecimal.valueOf(100)) > 0)) {
            throw new BusinessException("GST must be between 0 and 100 percent.");
        }
        if (request.getTaxPercent() != null) {
            sale.setTaxPercent(
                request.getTaxPercent());
        } else {
            sale.setTaxPercent(BigDecimal.ZERO);
        }

        if (request.getPaymentMethod() != null) {
            try {
                sale.setPaymentMethod(
                    Sale.PaymentMethod.valueOf(
                        request.getPaymentMethod()
                    )
                );
            } catch (Exception e) {
                sale.setPaymentMethod(
                    Sale.PaymentMethod.CASH);
            }
        }

        List<SaleItem> saleItems =
            new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal totalProfit = BigDecimal.ZERO;

        for (SaleRequest.SaleItemRequest itemReq
                : request.getItems()) {

            Product product = productRepository
                .findById(itemReq.getProductId())
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "Product", "id",
                        itemReq.getProductId()
                    )
                );

            if (Boolean.FALSE.equals(product.getActive())) {
                throw new BusinessException(product.getName() + " is no longer sold.");
            }

            if (product.getStockQuantity()
                    < itemReq.getQuantity()) {
                throw new BusinessException(
                    "Insufficient stock for: "
                    + product.getName()
                    + ". Available: "
                    + product.getStockQuantity()
                );
            }

            SaleItem saleItem = new SaleItem();
            saleItem.setSale(sale);
            saleItem.setProduct(product);
            saleItem.setQuantity(
                itemReq.getQuantity());
            saleItem.setUnitPrice(
                product.getSellingPrice());
            saleItem.setCostPrice(
                product.getCostPrice());

            BigDecimal lineTotal =
                product.getSellingPrice()
                    .multiply(BigDecimal.valueOf(
                        itemReq.getQuantity()
                    ));
            BigDecimal lineProfit =
                product.getSellingPrice()
                    .subtract(product.getCostPrice())
                    .multiply(BigDecimal.valueOf(
                        itemReq.getQuantity()
                    ));

            saleItem.setLineTotal(lineTotal);
            saleItem.setLineProfit(lineProfit);

            subtotal = subtotal.add(lineTotal);
            totalProfit =
                totalProfit.add(lineProfit);

            product.setStockQuantity(
                product.getStockQuantity()
                - itemReq.getQuantity()
            );
            productRepository.save(product);
            saleItems.add(saleItem);
        }

        sale.setItems(saleItems);
        sale.setSubtotal(subtotal);

        BigDecimal discountAmount;
        if (request.getDiscountAmount() != null && request.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
            discountAmount = request.getDiscountAmount().min(subtotal).setScale(2, RoundingMode.HALF_UP);
            sale.setDiscountPercent(BigDecimal.ZERO);
        } else {
            discountAmount = subtotal.multiply(sale.getDiscountPercent())
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        }

        BigDecimal afterDiscount =
            subtotal.subtract(discountAmount);

        BigDecimal taxAmount = afterDiscount
            .multiply(sale.getTaxPercent())
            .divide(
                BigDecimal.valueOf(100),
                2,
                RoundingMode.HALF_UP
            );

        BigDecimal totalAmount =
            afterDiscount.add(taxAmount);

        sale.setDiscountAmount(discountAmount);
        sale.setTaxAmount(taxAmount);
        sale.setTotalAmount(totalAmount);
        // The discount comes out of profit. A sale below cost is recorded as a loss.
        sale.setProfit(totalProfit.subtract(discountAmount));
        sale.setStatus(Sale.SaleStatus.COMPLETED);
        sale.setInvoiceNumber("INV-" + System.currentTimeMillis());

        Sale saved = saleRepository.save(sale);
        events.publishEvent(new BusinessDataChanged());
        return saved;
    }

    @Transactional(readOnly = true)
    public Page<Sale> findSales(String search, Integer year,
            Sale.PaymentMethod payment, Pageable pageable) {
        Specification<Sale> filter = (sale, query, cb) -> {
            List<Predicate> rules = new ArrayList<>();
            rules.add(cb.isFalse(sale.get("isDeleted")));
            if (search != null && !search.isBlank()) {
                String text = "%" + search.trim().toLowerCase() + "%";
                rules.add(cb.or(
                    cb.like(cb.lower(sale.get("invoiceNumber")), text),
                    cb.like(cb.lower(sale.get("customerName")), text),
                    cb.like(sale.get("customerPhone"), text)));
            }
            if (year != null) {
                LocalDateTime start = LocalDateTime.of(year, 1, 1, 0, 0);
                rules.add(cb.greaterThanOrEqualTo(sale.<LocalDateTime>get("saleDate"), start));
                rules.add(cb.lessThan(sale.<LocalDateTime>get("saleDate"), start.plusYears(1)));
            }
            if (payment != null) {
                rules.add(cb.equal(sale.get("paymentMethod"), payment));
            }
            return cb.and(rules.toArray(new Predicate[0]));
        };
        return saleRepository.findAll(filter, pageable);
    }

    public Sale getSaleById(Long id) {
        return saleRepository.findById(id)
            .filter(sale -> !Boolean.TRUE.equals(sale.getIsDeleted()))
            .orElseThrow(() -> new ResourceNotFoundException("Sale", "id", id));
    }

    @Transactional
    public void deleteSale(Long id, boolean restoreStock) {
        Sale sale = getSaleById(id);
        if (restoreStock) {
            for (SaleItem item : sale.getItems()) {
                Product product = item.getProduct();
                if (product == null) continue;
                product.setStockQuantity(product.getStockQuantity() + item.getQuantity());
                productRepository.save(product);
            }
        }
        sale.setIsDeleted(true);
        saleRepository.save(sale);
        events.publishEvent(new BusinessDataChanged());
    }
}
