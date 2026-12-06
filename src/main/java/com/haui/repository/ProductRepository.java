package com.haui.repository;

import com.haui.model.Product;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class ProductRepository implements PanacheRepositoryBase<Product, Integer> {

    private static final String CUSTOMER_VISIBLE_CONDITION =
            "(isActive IS NULL OR isActive = true) AND (expireDate IS NULL OR FUNCTION('DATE', expireDate) > CURRENT_DATE)";

    public List<Product> searchByKeyword(String keyword) {
        String pattern = "%" + keyword.toLowerCase() + "%";
        return list("LOWER(name) LIKE ?1 OR LOWER(shortDesc) LIKE ?1", pattern);
    }

    public List<Product> findAllAvailableForCustomer() {
        return list(CUSTOMER_VISIBLE_CONDITION);
    }

    public List<Product> searchAvailableByKeyword(String keyword) {
        String pattern = "%" + keyword.toLowerCase() + "%";
        return list("(" + CUSTOMER_VISIBLE_CONDITION + ") AND (LOWER(name) LIKE ?1 OR LOWER(shortDesc) LIKE ?1)", pattern);
    }

    public List<Product> findAvailableByCategoryId(Integer categoryId) {
        return list("(" + CUSTOMER_VISIBLE_CONDITION + ") AND category.id = ?1", categoryId);
    }

    public List<Product> findRelatedAvailableProducts(Integer excludeProductId) {
        if (excludeProductId == null) {
            return findAllAvailableForCustomer();
        }
        return list("(" + CUSTOMER_VISIBLE_CONDITION + ") AND id <> ?1", excludeProductId);
    }

    public List<Product> findByCategoryId(Integer categoryId) {
        return list("category.id", categoryId);
    }

    public long countByCategoryId(Integer categoryId) {
        return count("category.id", categoryId);
    }

    public long countExpiringBefore(Date date) {
        return count("expireDate <= ?1", date);
    }

    public List<Product> findAlertProducts(Date expireThreshold) {
        return list("(expireDate <= ?1) OR (quantity <= 10)", expireThreshold);
    }

    public Map<Integer, Long> countGroupedByCategory() {
        List<Object[]> rows = getEntityManager()
                .createQuery("SELECT p.category.id, COUNT(p) FROM Product p WHERE p.category IS NOT NULL GROUP BY p.category.id", Object[].class)
                .getResultList();
        Map<Integer, Long> counts = new HashMap<>();
        for (Object[] row : rows) {
            if (row[0] != null && row[1] != null) {
                counts.put(((Number) row[0]).intValue(), ((Number) row[1]).longValue());
            }
        }
        return counts;
    }

    public List<Product> findWithoutCategory() {
        return list("category IS NULL");
    }

    public int decrementStockAtomically(Integer productId, int qty) {
        if (productId == null || qty <= 0) {
            return 0;
        }
        return getEntityManager()
                .createQuery("UPDATE Product p SET p.quantity = p.quantity - :qty WHERE p.id = :id AND p.quantity >= :qty")
                .setParameter("qty", qty)
                .setParameter("id", productId)
                .executeUpdate();
    }

    public int incrementStockAtomically(Integer productId, int qty) {
        if (productId == null || qty <= 0) {
            return 0;
        }
        return getEntityManager()
                .createQuery("UPDATE Product p SET p.quantity = COALESCE(p.quantity, 0) + :qty WHERE p.id = :id")
                .setParameter("qty", qty)
                .setParameter("id", productId)
                .executeUpdate();
    }
}
