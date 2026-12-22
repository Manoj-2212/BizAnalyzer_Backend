package com.example.demo.analytics;

import com.example.demo.analytics.AnalyticsResponse.*;
import com.example.demo.config.BusinessTime;
import com.example.demo.model.Product;
import com.example.demo.model.Sale;
import com.example.demo.model.SaleItem;
import com.example.demo.repository.ProductRepository;
import com.example.demo.repository.SaleRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Calculates dashboard and report figures in the database, so the browser
 * does not have to download every sale. Results are cached until data changes.
 */
@Service
public class AnalyticsService {

    private static final Duration MAX_AGE = Duration.ofMinutes(5);
    private static final int LIST_SIZE = 8;

    private record Cached(Instant at, AnalyticsResponse value) {}

    private final Map<String, Cached> cache = new ConcurrentHashMap<>();
    private final AtomicLong version = new AtomicLong();
    private final SaleRepository sales;
    private final ProductRepository products;

    public AnalyticsService(SaleRepository sales, ProductRepository products) {
        this.sales = sales;
        this.products = products;
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onDataChanged(BusinessDataChanged event) {
        clearCache();
    }

    public void clearCache() {
        version.incrementAndGet();
        cache.clear();
    }

    @Transactional(readOnly = true)
    public AnalyticsResponse get(int year, Integer month) {
        String key = year + "-" + month + "-" + BusinessTime.today();
        Cached hit = cache.get(key);
        if (hit != null && hit.at().plus(MAX_AGE).isAfter(Instant.now())) {
            return hit.value();
        }
        long startedAt = version.get();
        AnalyticsResponse value = calculate(year, month);
        // Do not keep a result that was overtaken by a change.
        if (version.get() == startedAt) cache.put(key, new Cached(Instant.now(), value));
        return value;
    }

    private AnalyticsResponse calculate(int year, Integer month) {
        LocalDateTime start = LocalDate.of(year, month == null ? 1 : month, 1).atStartOfDay();
        LocalDateTime end = month == null ? start.plusYears(1) : start.plusMonths(1);

        // One row per month over all years covers every revenue comparison.
        Map<Integer, MonthPoint[]> byYear = new HashMap<>();
        for (Object[] row : sales.monthlyTotals()) {
            int rowMonth = ((Number) row[1]).intValue();
            byYear.computeIfAbsent(((Number) row[0]).intValue(), y -> new MonthPoint[12])
                [rowMonth - 1] = new MonthPoint(rowMonth, decimal(row[2]), decimal(row[3]),
                    ((Number) row[4]).longValue());
        }
        List<MonthPoint> monthly = months(byYear, year);
        List<MonthPoint> previous = months(byYear, year - 1);
        List<MonthPoint> selected = month == null ? monthly : List.of(monthly.get(month - 1));

        Set<Integer> years = new TreeSet<>(Collections.reverseOrder());
        years.addAll(byYear.keySet());
        years.add(BusinessTime.today().getYear());

        // Sales per product give units, categories, best sellers and slow movers.
        List<ProductUnits> sold = new ArrayList<>();
        Map<String, BigDecimal> categoryRevenue = new HashMap<>();
        Set<Long> soldIds = new HashSet<>();
        long units = 0;
        for (Object[] row : sales.productTotals(start, end)) {
            long quantity = ((Number) row[3]).longValue();
            soldIds.add((Long) row[0]);
            sold.add(new ProductUnits((Long) row[0], (String) row[1], quantity));
            categoryRevenue.merge(label((String) row[2]), decimal(row[4]), BigDecimal::add);
            units += quantity;
        }
        Comparator<ProductUnits> byUnits = Comparator.comparingLong(ProductUnits::units);

        Map<String, BigDecimal> stockByCategory = new HashMap<>();
        List<UnsoldProduct> unsold = new ArrayList<>();
        BigDecimal stockValue = BigDecimal.ZERO;
        int lowStock = 0;
        int outOfStock = 0;
        List<Product> activeProducts = products.findAllByActiveTrue();
        for (Product p : activeProducts) {
            int stock = p.getStockQuantity();
            int threshold = p.getLowStockThreshold() == null ? 10 : p.getLowStockThreshold();
            stockByCategory.merge(label(p.getCategory()), BigDecimal.valueOf(stock), BigDecimal::add);
            stockValue = stockValue.add(p.getCostPrice().multiply(BigDecimal.valueOf(stock)));
            if (stock <= threshold) lowStock++;
            if (stock <= 0) outOfStock++;
            if (!soldIds.contains(p.getId())) {
                unsold.add(new UnsoldProduct(p.getId(), p.getName(), p.getCategory(), stock));
            }
        }
        // Unsold items holding the most stock matter most.
        unsold.sort(Comparator.comparingInt(UnsoldProduct::stock).reversed());

        Map<String, BigDecimal> payments = new HashMap<>();
        for (Object[] row : sales.paymentTotals(start, end)) {
            payments.merge(row[0] == null ? "OTHER" : row[0].toString(), decimal(row[1]), BigDecimal::add);
        }

        LocalDateTime dayStart = BusinessTime.today().atStartOfDay();
        Object[] today = sales.totalsBetween(dayStart, dayStart.plusDays(1)).get(0);

        return new AnalyticsResponse(
            year, month, List.copyOf(years),
            new Totals(revenue(selected),
                selected.stream().map(MonthPoint::profit).reduce(BigDecimal.ZERO, BigDecimal::add),
                selected.stream().mapToLong(MonthPoint::orders).sum(),
                units, sales.countCustomers(start, end)),
            new Today(decimal(today[0]), ((Number) today[1]).longValue()),
            month == null ? revenue(previous) : previous.get(month - 1).revenue(),
            revenue(monthly), revenue(previous), monthly,
            named(categoryRevenue), named(payments), named(stockByCategory),
            sold.stream().sorted(byUnits.reversed()).limit(LIST_SIZE).toList(),
            sold.stream().sorted(byUnits).limit(LIST_SIZE).toList(),
            unsold.stream().limit(LIST_SIZE).toList(), unsold.size(),
            new Inventory(activeProducts.size(), stockByCategory.size(), lowStock, outOfStock, stockValue),
            sales.findRecent(start, end, PageRequest.of(0, 7)).stream().map(this::recent).toList()
        );
    }

    /** A short summary without customer details, used by the AI assistant. */
    @Transactional(readOnly = true)
    public String summary() {
        AnalyticsResponse a = get(BusinessTime.today().getYear(), null);
        StringBuilder text = new StringBuilder();
        text.append("Date: ").append(BusinessTime.today())
            .append("\nToday: Rs ").append(a.today().revenue()).append(" from ")
            .append(a.today().orders()).append(" orders")
            .append("\nThis year (").append(a.year()).append("): revenue Rs ").append(a.totals().revenue())
            .append(", profit Rs ").append(a.totals().profit())
            .append(", orders ").append(a.totals().orders())
            .append("\nLast year revenue: Rs ").append(a.previousYearRevenue())
            .append("\nMonthly revenue this year: ");
        a.monthly().forEach(m -> text.append(m.month()).append("=").append(m.revenue()).append("; "));
        text.append("\nRevenue by category: ");
        a.categoryRevenue().stream().limit(10)
            .forEach(c -> text.append(c.name()).append("=").append(c.value()).append("; "));
        text.append("\nBest sellers (units): ");
        a.topProducts().forEach(p -> text.append(p.name()).append("=").append(p.units()).append("; "));
        text.append("\nUnsold this year with most stock: ");
        a.unsoldProducts().forEach(p -> text.append(p.name()).append("=").append(p.stock()).append("; "));
        text.append("\nInventory: ").append(a.inventory().products()).append(" products, ")
            .append(a.inventory().lowStock()).append(" at or below the low stock level, ")
            .append(a.inventory().outOfStock()).append(" out of stock, value at cost Rs ")
            .append(a.inventory().value());
        return text.toString();
    }

    private RecentSale recent(Sale s) {
        long units = s.getItems() == null ? 0
            : s.getItems().stream().mapToLong(SaleItem::getQuantity).sum();
        return new RecentSale(s.getId(), s.getInvoiceNumber(), s.getCustomerName(), s.getSaleDate(),
            units, s.getPaymentMethod() == null ? null : s.getPaymentMethod().name(),
            s.getTotalAmount(), s.getProfit());
    }

    private static List<MonthPoint> months(Map<Integer, MonthPoint[]> byYear, int year) {
        MonthPoint[] rows = byYear.getOrDefault(year, new MonthPoint[12]);
        List<MonthPoint> result = new ArrayList<>(12);
        for (int i = 0; i < 12; i++) {
            result.add(rows[i] != null ? rows[i]
                : new MonthPoint(i + 1, BigDecimal.ZERO, BigDecimal.ZERO, 0));
        }
        return result;
    }

    private static BigDecimal revenue(List<MonthPoint> points) {
        return points.stream().map(MonthPoint::revenue).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static List<NamedValue> named(Map<String, BigDecimal> values) {
        return values.entrySet().stream()
            .map(e -> new NamedValue(e.getKey(), e.getValue()))
            .sorted(Comparator.comparing(NamedValue::value).reversed())
            .toList();
    }

    private static String label(String value) {
        return value == null || value.isBlank() ? "Other" : value;
    }

    private static BigDecimal decimal(Object value) {
        return value == null ? BigDecimal.ZERO : new BigDecimal(value.toString());
    }
}
