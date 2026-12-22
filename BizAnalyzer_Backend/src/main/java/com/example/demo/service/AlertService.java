package com.example.demo.service;

import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.model.Alert;
import com.example.demo.model.Product;
import com.example.demo.repository.AlertRepository;
import com.example.demo.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AlertService {

    private static final int REPEAT_AFTER_DAYS = 7;

    @Autowired
    private AlertRepository alertRepository;

    @Autowired
    private ProductRepository productRepository;

    public List<Alert> getAllAlerts() {
        generateAlerts();
        return alertRepository
            .findAllByOrderByCreatedAtDesc();
    }

    public List<Alert> getUnreadAlerts() {
        return alertRepository
            .findByIsReadFalseOrderByCreatedAtDesc();
    }

    public long getUnreadCount() {
        return alertRepository.countByIsReadFalse();
    }

    public Alert markAsRead(Long id) {
        Alert alert = alertRepository.findById(id)
            .orElseThrow(() ->
                new ResourceNotFoundException(
                    "Alert", "id", id));
        alert.setIsRead(true);
        return alertRepository.save(alert);
    }

    public void markAllAsRead() {
        List<Alert> unread = alertRepository
            .findByIsReadFalseOrderByCreatedAtDesc();
        for (Alert alert : unread) {
            alert.setIsRead(true);
        }
        alertRepository.saveAll(unread);
    }

    public void deleteAlert(Long id) {
        alertRepository.deleteById(id);
    }

    /**
     * Raises one alert per product. A product is not alerted again while its
     * alert is unread, or within REPEAT_AFTER_DAYS of the last one, so marking
     * an alert as read does not immediately recreate it.
     */
    private void generateAlerts() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(REPEAT_AFTER_DAYS);
        Set<String> alreadyAlerted = alertRepository.findAll().stream()
            .filter(a -> !Boolean.TRUE.equals(a.getIsRead())
                || (a.getCreatedAt() != null && a.getCreatedAt().isAfter(cutoff)))
            .map(a -> a.getType() + "|" + a.getProductName())
            .collect(Collectors.toSet());

        List<Alert> newAlerts = new ArrayList<>();
        for (Product product : productRepository.findLowStockProducts()) {
            int stock = product.getStockQuantity();
            Alert.AlertType type = stock == 0
                ? Alert.AlertType.DEAD_STOCK : Alert.AlertType.LOW_STOCK;
            if (!alreadyAlerted.add(type + "|" + product.getName())) continue;

            Alert alert = new Alert();
            alert.setType(type);
            alert.setProductName(product.getName());
            alert.setIsRead(false);
            if (stock == 0) {
                alert.setSeverity(Alert.AlertSeverity.CRITICAL);
                alert.setMessage("Out of stock: " + product.getName()
                    + " has 0 units left.");
            } else {
                alert.setSeverity(stock <= 5
                    ? Alert.AlertSeverity.HIGH : Alert.AlertSeverity.MEDIUM);
                alert.setMessage("Low stock warning: " + product.getName()
                    + " has only " + stock + " units left.");
            }
            newAlerts.add(alert);
        }
        alertRepository.saveAll(newAlerts);
    }
}
