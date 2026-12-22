package com.example.demo.repository;

import com.example.demo.model.Sale;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SaleRepository extends JpaRepository<Sale, Long>, JpaSpecificationExecutor<Sale> {

    @Query("SELECT YEAR(s.saleDate), MONTH(s.saleDate), SUM(s.totalAmount), SUM(s.profit), COUNT(s) "
        + "FROM Sale s WHERE s.isDeleted = false GROUP BY YEAR(s.saleDate), MONTH(s.saleDate)")
    List<Object[]> monthlyTotals();

    @Query("SELECT p.id, p.name, p.category, SUM(i.quantity), SUM(i.lineTotal) "
        + "FROM SaleItem i JOIN i.sale s JOIN i.product p "
        + "WHERE s.isDeleted = false AND s.saleDate >= :start AND s.saleDate < :end "
        + "GROUP BY p.id, p.name, p.category")
    List<Object[]> productTotals(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT p.id, SUM(i.quantity) FROM SaleItem i JOIN i.sale s JOIN i.product p "
        + "WHERE s.isDeleted = false GROUP BY p.id")
    List<Object[]> unitsSoldByProduct();

    @Query("SELECT s.paymentMethod, SUM(s.totalAmount) FROM Sale s "
        + "WHERE s.isDeleted = false AND s.saleDate >= :start AND s.saleDate < :end GROUP BY s.paymentMethod")
    List<Object[]> paymentTotals(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT SUM(s.totalAmount), COUNT(s) FROM Sale s "
        + "WHERE s.isDeleted = false AND s.saleDate >= :start AND s.saleDate < :end")
    List<Object[]> totalsBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT COUNT(DISTINCT s.customerName) FROM Sale s "
        + "WHERE s.isDeleted = false AND s.saleDate >= :start AND s.saleDate < :end AND s.customerName <> ''")
    long countCustomers(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT s FROM Sale s WHERE s.isDeleted = false AND s.saleDate >= :start AND s.saleDate < :end "
        + "ORDER BY s.saleDate DESC, s.id DESC")
    List<Sale> findRecent(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end, Pageable pageable);
}
