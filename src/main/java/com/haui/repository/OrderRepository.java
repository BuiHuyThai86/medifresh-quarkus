package com.haui.repository;

import com.haui.model.Order;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@ApplicationScoped
public class OrderRepository implements PanacheRepositoryBase<Order, Long> {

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
        return find("SELECT SUM(o.totalPrice) FROM Order o WHERE o.status = 'COMPLETED'")
                .project(Double.class)
                .firstResult();
    }

    public List<Order> findRecentOrders(int limit) {
        return findAll(Sort.by("id").descending()).page(0, limit).list();
    }

    public List<Order> findAllCompletedDesc() {
        return list("UPPER(status) IN ('COMPLETED', 'DELIVERED', 'HOÀN THÀNH') ORDER BY id DESC");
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
