package com.example.demo.analytics;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record AnalyticsResponse(
    int year,
    Integer month,
    List<Integer> years,
    Totals totals,
    Today today,
    BigDecimal previousRevenue,
    BigDecimal yearRevenue,
    BigDecimal previousYearRevenue,
    List<MonthPoint> monthly,
    List<NamedValue> categoryRevenue,
    List<NamedValue> paymentRevenue,
    List<NamedValue> stockByCategory,
    List<ProductUnits> topProducts,
    List<ProductUnits> slowMovers,
    List<UnsoldProduct> unsoldProducts,
    int unsoldCount,
    Inventory inventory,
    List<RecentSale> recentSales
) {
    public record Totals(BigDecimal revenue, BigDecimal profit, long orders,
                         long units, long customers) {}
    public record Today(BigDecimal revenue, long orders) {}
    public record MonthPoint(int month, BigDecimal revenue, BigDecimal profit, long orders) {}
    public record NamedValue(String name, BigDecimal value) {}
    public record ProductUnits(Long id, String name, long units) {}
    public record UnsoldProduct(Long id, String name, String category, int stock) {}
    public record Inventory(int products, int categories, int lowStock, int outOfStock,
                            BigDecimal value) {}
    public record RecentSale(Long id, String invoiceNumber, String customerName,
                             LocalDateTime saleDate, long units, String paymentMethod,
                             BigDecimal totalAmount, BigDecimal profit) {}
}
