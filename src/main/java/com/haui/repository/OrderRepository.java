package com.haui.repository;

import com.haui.model.Order;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class OrderRepository implements PanacheRepositoryBase<Order, Long> {

    private static final String TRANSFER_CONDITION =
            "UPPER(COALESCE(o.paymentMethod, 'COD')) IN ('BANK_TRANSFER', 'QR', 'VNPAY', 'TRANSFER')";
    private static final String CASH_CONDITION =
            "UPPER(COALESCE(o.paymentMethod, 'COD')) NOT IN ('BANK_TRANSFER', 'QR', 'VNPAY', 'TRANSFER')";
    private static final String CASH_REVENUE_CONDITION =
            "UPPER(o.status) = 'COMPLETED' AND " + CASH_CONDITION;
    private static final String TRANSFER_REVENUE_CONDITION =
            "UPPER(o.status) <> 'CANCELLED' AND " + TRANSFER_CONDITION
            + " AND (UPPER(o.status) = 'COMPLETED' OR UPPER(COALESCE(o.paymentStatus, 'UNPAID')) = 'PAID' OR o.isPaid = true)";
    private static final String TOTAL_REVENUE_CONDITION =
            "((" + CASH_REVENUE_CONDITION + ") OR (" + TRANSFER_REVENUE_CONDITION + "))";

    public List<Order> findAllOrderedDesc() {
        return listAll(Sort.by("id").descending());
    }

    public List<Order> findByStatusOrderedDesc(String status) {
        return list("status = ?1", Sort.by("id").descending(), status);
    }

    public long countByStatus(String status) {
        return count("status", status);
    }

    public Double sumCompletedRevenue() {
        return find("SELECT COALESCE(SUM(o.totalPrice), 0.0) FROM Order o WHERE " + TOTAL_REVENUE_CONDITION)
                .project(Double.class)
                .firstResult();
    }

    public double sumCompletedRevenue(LocalDateTime start, LocalDateTime end) {
        return executeRevenueSum(TOTAL_REVENUE_CONDITION, start, end);
    }

    public double sumCompletedCashRevenue(LocalDateTime start, LocalDateTime end) {
        return executeRevenueSum(CASH_REVENUE_CONDITION, start, end);
    }

    public double sumCompletedTransferRevenue(LocalDateTime start, LocalDateTime end) {
        return executeRevenueSum(TRANSFER_REVENUE_CONDITION, start, end);
    }

    public long countCompletedCashOrders(LocalDateTime start, LocalDateTime end) {
        return executeRevenueCount(CASH_REVENUE_CONDITION, start, end);
    }

    public long countCompletedTransferOrders(LocalDateTime start, LocalDateTime end) {
        return executeRevenueCount(TRANSFER_REVENUE_CONDITION, start, end);
    }

    private double executeRevenueSum(String baseCondition, LocalDateTime start, LocalDateTime end) {
        Map<String, Object> params = new HashMap<>();
        String where = buildDateWhereClause(baseCondition, start, end, params);
        var query = getEntityManager()
                .createQuery("SELECT COALESCE(SUM(o.totalPrice), 0.0) FROM Order o WHERE " + where, Double.class);
        params.forEach(query::setParameter);
        Double result = query.getSingleResult();
        return result != null ? result : 0.0;
    }

    private long executeRevenueCount(String baseCondition, LocalDateTime start, LocalDateTime end) {
        Map<String, Object> params = new HashMap<>();
        String where = buildDateWhereClause(baseCondition, start, end, params);
        var query = getEntityManager()
                .createQuery("SELECT COUNT(o) FROM Order o WHERE " + where, Long.class);
        params.forEach(query::setParameter);
        Long result = query.getSingleResult();
        return result != null ? result : 0L;
    }

    private String buildDateWhereClause(String baseCondition, LocalDateTime start, LocalDateTime end, Map<String, Object> params) {
        StringBuilder sb = new StringBuilder(baseCondition);
        if (start != null) {
            sb.append(" AND COALESCE(o.paidAt, o.updatedAt, o.updatedDate, o.createdDate) >= :start");
            params.put("start", start);
        }
        if (end != null) {
            sb.append(" AND COALESCE(o.paidAt, o.updatedAt, o.updatedDate, o.createdDate) <= :end");
            params.put("end", end);
        }
        return sb.toString();
    }

    public List<Order> findRecentOrders(int limit) {
        return findAll(Sort.by("id").descending()).page(0, limit).list();
    }

    public List<Order> findAllCompletedDesc() {
        return list("FROM Order o WHERE " + TOTAL_REVENUE_CONDITION + " ORDER BY o.id DESC");
    }

    public List<Order> findByUserIdOrderedDesc(Integer userId) {
        return getEntityManager()
                .createQuery(
                        "SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.orderProducts op LEFT JOIN FETCH op.product WHERE o.userId = :userId ORDER BY o.id DESC",
                        Order.class
                )
                .setParameter("userId", userId)
                .getResultList();
    }
}
